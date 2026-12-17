package com.example.data

enum class VaultMediaType {
    PHOTO,
    VIDEO
}

data class VaultItem(
    val id: String,
    val storedFileName: String,
    val thumbFileName: String?,
    val displayName: String,
    val mimeType: String,
    val mediaType: VaultMediaType,
    val sizeBytes: Long,
    val durationMs: Long,
    val addedAtMillis: Long
)

data class MiniApp(
    val id: String,
    val name: String,
    val url: String,
    val accentHex: Long,
    val isBuiltIn: Boolean
)
