package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.security.SecurePrefsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class VaultStorageRepository(
    private val context: Context,
    private val securePrefs: SecurePrefsRepository
) {
    private val vaultDir: File = File(context.filesDir, "vault").apply {
        if (!exists()) mkdirs()
        ensureNoMedia(this)
    }

    private val thumbDir: File = File(context.filesDir, "vault_thumbs").apply {
        if (!exists()) mkdirs()
        ensureNoMedia(this)
    }

    private fun ensureNoMedia(dir: File) {
        val noMedia = File(dir, ".nomedia")
        if (!noMedia.exists()) {
            runCatching { noMedia.createNewFile() }
        }
    }

    fun getStoredFile(item: VaultItem): File = File(vaultDir, item.storedFileName)

    fun getThumbFile(item: VaultItem): File? = item.thumbFileName?.let { File(thumbDir, it) }

    fun loadVaultItems(): List<VaultItem> {
        return securePrefs.getVaultItems()
            .filter { getStoredFile(it).exists() }
            .sortedByDescending { it.addedAtMillis }
    }

    suspend fun importDocuments(uris: List<Uri>, mediaType: VaultMediaType): List<VaultItem> =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val existing = securePrefs.getVaultItems().toMutableList()
            val newlyAdded = mutableListOf<VaultItem>()

            for (uri in uris) {
                val id = UUID.randomUUID().toString()
                val obfuscatedName = "v_${id.replace("-", "")}"
                val destFile = File(vaultDir, obfuscatedName)

                val originalName = queryDisplayName(uri) ?: when (mediaType) {
                    VaultMediaType.PHOTO -> "IMG_${System.currentTimeMillis()}"
                    VaultMediaType.VIDEO -> "VID_${System.currentTimeMillis()}"
                }
                val mimeType = resolver.getType(uri) ?: when (mediaType) {
                    VaultMediaType.PHOTO -> "image/jpeg"
                    VaultMediaType.VIDEO -> "video/mp4"
                }

                val copied = runCatching {
                    resolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(destFile).use { output ->
                            input.copyTo(output)
                        }
                    } ?: return@runCatching false
                    true
                }.getOrDefault(false)

                if (!copied || !destFile.exists() || destFile.length() == 0L) {
                    destFile.delete()
                    continue
                }

                var thumbName: String? = null
                var durationMs = 0L
                if (mediaType == VaultMediaType.VIDEO) {
                    val videoMeta = extractVideoThumbnailAndDuration(destFile, id)
                    thumbName = videoMeta.first
                    durationMs = videoMeta.second
                }

                val item = VaultItem(
                    id = id,
                    storedFileName = obfuscatedName,
                    thumbFileName = thumbName,
                    displayName = originalName,
                    mimeType = mimeType,
                    mediaType = mediaType,
                    sizeBytes = destFile.length(),
                    durationMs = durationMs,
                    addedAtMillis = System.currentTimeMillis()
                )
                newlyAdded.add(item)
            }

            if (newlyAdded.isNotEmpty()) {
                val updated = (newlyAdded + existing).sortedByDescending { it.addedAtMillis }
                securePrefs.saveVaultItems(updated)
            }
            loadVaultItems()
        }

    private fun extractVideoThumbnailAndDuration(videoFile: File, id: String): Pair<String?, Long> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoFile.absolutePath)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val duration = durationStr?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            if (frame != null) {
                val thumbName = "t_${id.replace("-", "")}"
                val thumbFile = File(thumbDir, thumbName)
                FileOutputStream(thumbFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                frame.recycle()
                thumbName to duration
            } else {
                null to duration
            }
        } catch (_: Exception) {
            null to 0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    suspend fun deleteItem(item: VaultItem): List<VaultItem> = withContext(Dispatchers.IO) {
        getStoredFile(item).delete()
        getThumbFile(item)?.delete()
        val remaining = securePrefs.getVaultItems().filterNot { it.id == item.id }
        securePrefs.saveVaultItems(remaining)
        loadVaultItems()
    }

    suspend fun exportToGalleryMediaStore(item: VaultItem): Result<String> =
        withContext(Dispatchers.IO) {
            val source = getStoredFile(item)
            if (!source.exists()) {
                return@withContext Result.failure(IllegalStateException("Vault file not found"))
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return@withContext Result.failure(UnsupportedOperationException("Use SAF export on API < 29"))
            }

            val resolver = context.contentResolver
            val safeName = sanitizeExportName(item)
            val collection = if (item.mediaType == VaultMediaType.PHOTO) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relativeDir = if (item.mediaType == VaultMediaType.PHOTO) {
                "${Environment.DIRECTORY_PICTURES}/SecretClock"
            } else {
                "${Environment.DIRECTORY_MOVIES}/SecretClock"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val destUri = resolver.insert(collection, values)
                ?: return@withContext Result.failure(IllegalStateException("Failed to create MediaStore entry"))

            return@withContext try {
                resolver.openOutputStream(destUri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Unable to open output stream")

                val publishValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(destUri, publishValues, null, null)
                Result.success(safeName)
            } catch (e: Exception) {
                resolver.delete(destUri, null, null)
                Result.failure(e)
            }
        }

    suspend fun exportToSafUri(item: VaultItem, destUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            val source = getStoredFile(item)
            if (!source.exists()) {
                return@withContext Result.failure(IllegalStateException("Vault file not found"))
            }
            return@withContext try {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Unable to open destination URI")
                Result.success(sanitizeExportName(item))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun sanitizeExportName(item: VaultItem): String {
        val base = item.displayName.substringBeforeLast('.').ifBlank {
            if (item.mediaType == VaultMediaType.PHOTO) "photo_${item.id.take(6)}" else "video_${item.id.take(6)}"
        }
        val ext = when {
            item.displayName.contains('.') -> item.displayName.substringAfterLast('.')
            item.mimeType.contains("png") -> "png"
            item.mimeType.contains("webp") -> "webp"
            item.mimeType.contains("mp4") -> "mp4"
            item.mediaType == VaultMediaType.VIDEO -> "mp4"
            else -> "jpg"
        }
        return "$base.$ext"
    }

    fun getAllMiniApps(): List<MiniApp> {
        val builtIn = listOf(
            MiniApp(
                id = "builtin_google",
                name = "Google",
                url = "https://www.google.com",
                accentHex = 0xFF4285F4,
                isBuiltIn = true
            ),
            MiniApp(
                id = "builtin_youtube",
                name = "YouTube",
                url = "https://m.youtube.com",
                accentHex = 0xFFFF0000,
                isBuiltIn = true
            ),
            MiniApp(
                id = "builtin_instagram",
                name = "Instagram",
                url = "https://www.instagram.com",
                accentHex = 0xFFE1306C,
                isBuiltIn = true
            ),
            MiniApp(
                id = "builtin_telegram",
                name = "Telegram Web",
                url = "https://web.telegram.org",
                accentHex = 0xFF2AABEE,
                isBuiltIn = true
            )
        )
        return builtIn + securePrefs.getCustomMiniApps()
    }

    fun addCustomMiniApp(name: String, rawUrl: String): List<MiniApp> {
        val trimmedName = name.trim()
        val normalizedUrl = rawUrl.trim().let {
            if (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) {
                it
            } else {
                "https://$it"
            }
        }
        val palette = listOf(0xFFE8B86D, 0xFF5EC2B7, 0xFF7C8CFF, 0xFFF28B82, 0xFF81C995)
        val existing = securePrefs.getCustomMiniApps()
        val newApp = MiniApp(
            id = "custom_${UUID.randomUUID()}",
            name = trimmedName,
            url = normalizedUrl,
            accentHex = palette[existing.size % palette.size],
            isBuiltIn = false
        )
        securePrefs.saveCustomMiniApps(existing + newApp)
        return getAllMiniApps()
    }

    fun removeCustomMiniApp(appId: String): List<MiniApp> {
        val updated = securePrefs.getCustomMiniApps().filterNot { it.id == appId }
        securePrefs.saveCustomMiniApps(updated)
        return getAllMiniApps()
    }
}
