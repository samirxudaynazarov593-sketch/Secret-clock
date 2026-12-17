package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.data.MiniApp
import com.example.data.VaultItem
import com.example.data.VaultMediaType
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

class SecurePrefsRepository(context: Context) {

    private val prefs: SharedPreferences = createEncryptedPrefs(context.applicationContext)

    private fun createEncryptedPrefs(appContext: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun isSetupComplete(): Boolean = prefs.getBoolean(KEY_SETUP_COMPLETE, false)

    fun setSetupComplete(complete: Boolean) {
        prefs.edit().putBoolean(KEY_SETUP_COMPLETE, complete).apply()
    }

    fun savePattern(patternDigits: List<Int>) {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = hashPattern(patternDigits, salt)
        prefs.edit()
            .putString(KEY_PATTERN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PATTERN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPattern(patternDigits: List<Int>): Boolean {
        val saltB64 = prefs.getString(KEY_PATTERN_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_PATTERN_HASH, null) ?: return false
        return try {
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(hashB64, Base64.NO_WRAP)
            val candidateHash = hashPattern(patternDigits, salt)
            MessageDigest.isEqual(expectedHash, candidateHash)
        } catch (_: Exception) {
            false
        }
    }

    private fun hashPattern(patternDigits: List<Int>, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val serialized = patternDigits.joinToString("-")
        return digest.digest(serialized.toByteArray(Charsets.UTF_8))
    }

    fun saveGestureTemplate(normalizedPoints: List<Point2D>) {
        val json = OneDollarRecognizer.encodePoints(normalizedPoints)
        prefs.edit().putString(KEY_GESTURE_TEMPLATE, json).apply()
    }

    fun getGestureTemplate(): List<Point2D> {
        val json = prefs.getString(KEY_GESTURE_TEMPLATE, null)
        return OneDollarRecognizer.decodePoints(json)
    }

    fun is24HourClock(): Boolean = prefs.getBoolean(KEY_CLOCK_24H, true)

    fun set24HourClock(use24Hour: Boolean) {
        prefs.edit().putBoolean(KEY_CLOCK_24H, use24Hour).apply()
    }

    fun getVaultItems(): List<VaultItem> {
        val raw = prefs.getString(KEY_VAULT_ITEMS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        VaultItem(
                            id = obj.getString("id"),
                            storedFileName = obj.getString("storedFileName"),
                            thumbFileName = obj.optString("thumbFileName").takeIf { it.isNotEmpty() },
                            displayName = obj.getString("displayName"),
                            mimeType = obj.getString("mimeType"),
                            mediaType = VaultMediaType.valueOf(obj.getString("mediaType")),
                            sizeBytes = obj.getLong("sizeBytes"),
                            durationMs = obj.optLong("durationMs", 0L),
                            addedAtMillis = obj.getLong("addedAtMillis")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveVaultItems(items: List<VaultItem>) {
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("storedFileName", item.storedFileName)
                put("thumbFileName", item.thumbFileName ?: "")
                put("displayName", item.displayName)
                put("mimeType", item.mimeType)
                put("mediaType", item.mediaType.name)
                put("sizeBytes", item.sizeBytes)
                put("durationMs", item.durationMs)
                put("addedAtMillis", item.addedAtMillis)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_VAULT_ITEMS, array.toString()).apply()
    }

    fun getCustomMiniApps(): List<MiniApp> {
        val raw = prefs.getString(KEY_CUSTOM_MINI_APPS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        MiniApp(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            url = obj.getString("url"),
                            accentHex = obj.optLong("accentHex", 0xFF5EC2B7),
                            isBuiltIn = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCustomMiniApps(apps: List<MiniApp>) {
        val array = JSONArray()
        for (app in apps.filter { !it.isBuiltIn }) {
            val obj = JSONObject().apply {
                put("id", app.id)
                put("name", app.name)
                put("url", app.url)
                put("accentHex", app.accentHex)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_CUSTOM_MINI_APPS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_FILE_NAME = "secret_clock_secure_prefs"
        private const val KEY_SETUP_COMPLETE = "setup_complete"
        private const val KEY_PATTERN_SALT = "pattern_salt"
        private const val KEY_PATTERN_HASH = "pattern_hash"
        private const val KEY_GESTURE_TEMPLATE = "gesture_template"
        private const val KEY_CLOCK_24H = "clock_24h"
        private const val KEY_VAULT_ITEMS = "vault_items_json"
        private const val KEY_CUSTOM_MINI_APPS = "custom_mini_apps_json"
    }
}
