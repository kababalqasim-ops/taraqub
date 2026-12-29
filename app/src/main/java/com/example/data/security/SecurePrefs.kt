package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.WinnerDisplayMode
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive local bridge tokens using an Android Keystore AES-256-GCM key (hardware backing depends on device).
 * Gracefully recovers if the keystore entry is invalidated after OS/lockscreen resets.
 */
class SecurePrefs(context: Context, uid: String) {
    private val accountTag = tagFor(uid)
    private val keyAlias = "${KEY_ALIAS}_$accountTag"
    private val filesDir = logoDirectory(context, uid)

    private val prefs = context.applicationContext.getSharedPreferences("${PREFS_NAME}_$accountTag", Context.MODE_PRIVATE)

    fun saveBridgeApiKey(apiKey: String, endpoint: String): Result<Unit> = runCatching {
        require(isValidBridgeKey(apiKey)) { "Invalid bridge credential" }
        if (apiKey.isBlank()) {
            check(prefs.edit().remove(KEY_BRIDGE_TOKEN).remove(KEY_BRIDGE_ENDPOINT).commit())
        } else {
            require(endpoint.isNotBlank()) { "A specific custom relay is required" }
            encryptAndPersist(apiKey, endpoint)
        }
    }

    private fun encryptAndPersist(plaintext: String, endpoint: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        cipher.updateAAD(endpoint.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        check(prefs.edit().putString(KEY_BRIDGE_TOKEN, encoded).putString(KEY_BRIDGE_ENDPOINT, endpoint).commit())
    }

    fun getBridgeApiKey(endpoint: String? = null): String {
        val boundEndpoint = prefs.getString(KEY_BRIDGE_ENDPOINT, null) ?: return ""
        if (endpoint != null && endpoint != boundEndpoint) return ""
        val raw = prefs.getString(KEY_BRIDGE_TOKEN, null) ?: return ""
        if (raw.length > 1024) return ""
        val parts = raw.split(":")
        if (parts.size != 2) return ""
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            require(iv.size == 12 && ciphertext.size in 17..256)
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val key = (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey ?: error("Missing key")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.updateAAD(boundEndpoint.toByteArray(Charsets.UTF_8))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8).takeIf { isValidBridgeKey(it) }.orEmpty()
        }.getOrElse {
            prefs.edit().remove(KEY_BRIDGE_TOKEN).apply()
            ""
        }
    }

    fun isScreenPrivacyEnabled(): Boolean =
        prefs.getBoolean(KEY_SCREEN_PRIVACY, false)

    fun setScreenPrivacyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCREEN_PRIVACY, enabled).apply()
    }

    fun getWinnerLimit(): Int = prefs.getInt("winner_limit", 200).coerceIn(1, 200)
    fun setWinnerLimit(limit: Int) { prefs.edit().putInt("winner_limit", limit).apply() }

    fun getWinnerDisplayMode(): WinnerDisplayMode =
        WinnerDisplayMode.fromRaw(prefs.getString(KEY_WINNER_DISPLAY_MODE, null))

    fun setWinnerDisplayMode(mode: WinnerDisplayMode) {
        prefs.edit().putString(KEY_WINNER_DISPLAY_MODE, mode.name).apply()
    }

    fun getStreamBrandName(): String =
        prefs.getString(KEY_STREAM_BRAND_NAME, "").orEmpty()

    fun setStreamBrandName(name: String) {
        val clean = name.trim().take(36)
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_STREAM_BRAND_NAME).apply()
        } else {
            prefs.edit().putString(KEY_STREAM_BRAND_NAME, clean).apply()
        }
    }

    private fun ownedLogo(path: String): File? = AccountImageFiles.owned(filesDir, path, "stream_logo")

    fun getStreamLogoPath(): String = prefs.getString(KEY_STREAM_LOGO_PATH, "").orEmpty()
        .let { ownedLogo(it)?.absolutePath.orEmpty() }

    fun setStreamLogoPath(path: String) {
        val newFile = if (path.isBlank()) null else requireNotNull(ownedLogo(path))
        val oldPath = getStreamLogoPath()
        val editor = prefs.edit()
        if (newFile == null) editor.remove(KEY_STREAM_LOGO_PATH)
        else editor.putString(KEY_STREAM_LOGO_PATH, newFile.absolutePath)
        check(editor.commit())
        if (oldPath.isNotBlank() && oldPath != newFile?.absolutePath) ownedLogo(oldPath)?.delete()
    }

    private fun ownedBackground(path: String): File? = AccountImageFiles.owned(filesDir, path, "stage_bg")
    fun getAudienceBackground(): String = prefs.getString("audience_background", "").orEmpty()
        .let { ownedBackground(it)?.takeIf(File::exists)?.absolutePath.orEmpty() }
    fun setAudienceBackground(path: String) {
        val newPath = if (path.isBlank()) "" else requireNotNull(ownedBackground(path)).absolutePath
        val old = getAudienceBackground()
        check(prefs.edit().putString("audience_background", newPath).commit())
        if (old != newPath && old.isNotBlank()) ownedBackground(old)?.delete()
    }
    fun getAudienceDim(): Float = prefs.getFloat("audience_dim", .62f).coerceIn(.5f, .85f)
    fun setAudienceDim(value: Float) { prefs.edit().putFloat("audience_dim", value.coerceIn(.5f, .85f)).apply() }

    fun clearAll() {
        // Only delete files under this account-specific directory, never follow symlinks.
        filesDir.listFiles()?.forEach { file ->
            (ownedLogo(file.absolutePath) ?: ownedBackground(file.absolutePath)
                ?: AccountImageFiles.ownedImportTemp(filesDir, file.absolutePath))?.let { check(!it.exists() || it.delete()) }
        }
        check(prefs.edit().clear().commit())
        deleteKeyStoreEntry()
    }

    private fun deleteKeyStoreEntry() {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(keyAlias)) keyStore.deleteEntry(keyAlias)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private fun tagFor(uid: String): String = java.security.MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

        fun logoDirectory(context: Context, uid: String): File =
            AccountImageFiles.directory(context.applicationContext.filesDir, "logos_${tagFor(uid)}")

        fun isValidBridgeKey(key: String): Boolean = key.isEmpty() ||
            (key.length in 1..240 && key.all { it.code in 33..126 })

        private const val PREFS_NAME = "taraqqub_secure_prefs"
        private const val KEY_BRIDGE_ENDPOINT = "bridge_endpoint"
        private const val KEY_BRIDGE_TOKEN = "bridge_api_key_enc"
        private const val KEY_SCREEN_PRIVACY = "screen_privacy_flag_secure"
        private const val KEY_WINNER_DISPLAY_MODE = "winner_display_mode"
        private const val KEY_STREAM_BRAND_NAME = "stream_brand_name"
        private const val KEY_STREAM_LOGO_PATH = "stream_logo_path"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "taraqqub_aes_gcm_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
