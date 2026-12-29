package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.AppAppearance
import com.example.data.model.WinnerDisplayMode
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive local bridge tokens using an Android Keystore hardware-backed AES-256-GCM key.
 * Gracefully recovers if the keystore entry is invalidated after OS/lockscreen resets.
 */
class SecurePrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveBridgeApiKey(apiKey: String) {
        if (apiKey.isBlank()) {
            prefs.edit().remove(KEY_BRIDGE_TOKEN).apply()
            return
        }
        val cleanKey = apiKey.trim().take(240)
        runCatching {
            encryptAndPersist(cleanKey)
        }.onFailure {
            // Recover cleanly if KeyStore key was invalidated
            deleteKeyStoreEntry()
            runCatching { encryptAndPersist(cleanKey) }
        }
    }

    private fun encryptAndPersist(plaintext: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(KEY_BRIDGE_TOKEN, encoded).apply()
    }

    fun getBridgeApiKey(): String {
        val raw = prefs.getString(KEY_BRIDGE_TOKEN, null) ?: return ""
        val parts = raw.split(":")
        if (parts.size != 2) return ""
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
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

    fun getStreamLogoPath(): String =
        prefs.getString(KEY_STREAM_LOGO_PATH, "").orEmpty()

    fun setStreamLogoPath(path: String) {
        val oldPath = getStreamLogoPath()
        if (oldPath.isNotBlank() && oldPath != path) {
            runCatching { File(oldPath).delete() }
        }
        if (path.isBlank()) {
            prefs.edit().remove(KEY_STREAM_LOGO_PATH).apply()
        } else {
            prefs.edit().putString(KEY_STREAM_LOGO_PATH, path).apply()
        }
    }

    fun getLocalMatchingOptions(): com.example.domain.ArabicMatchingOptions {
        val rawIgnored = prefs.getString(KEY_MATCH_IGNORED_WORDS, "").orEmpty()
        return com.example.domain.ArabicMatchingOptions(
            ignoreHamza = prefs.getBoolean(KEY_MATCH_IGNORE_HAMZA, true),
            unifyTaaAndYa = prefs.getBoolean(KEY_MATCH_UNIFY_TAA_YA, true),
            ignoreDiacritics = prefs.getBoolean(KEY_MATCH_IGNORE_DIACRITICS, true),
            ignoreTatweel = prefs.getBoolean(KEY_MATCH_IGNORE_TATWEEL, true),
            collapseElongation = prefs.getBoolean(KEY_MATCH_COLLAPSE_ELONGATION, false),
            ignorePunctuation = prefs.getBoolean(KEY_MATCH_IGNORE_PUNCTUATION, true),
            equivalentCommas = true,
            equivalentDigits = true,
            stripAtSymbol = prefs.getBoolean(KEY_MATCH_STRIP_AT, false),
            collapseWhitespace = prefs.getBoolean(KEY_MATCH_COLLAPSE_WHITESPACE, true),
            ignoredWords = com.example.domain.ArabicNormalizer.parseIgnoredWords(rawIgnored)
        )
    }

    fun saveLocalMatchingOptions(options: com.example.domain.ArabicMatchingOptions) {
        val cleanedIgnored = options.ignoredWords
            .map { com.example.domain.ArabicNormalizer.sanitizeDisplayText(it, 32) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(com.example.domain.ArabicNormalizer.MAX_IGNORED_WORDS)
            .joinToString(", ")
        prefs.edit()
            .putBoolean(KEY_MATCH_IGNORE_HAMZA, options.ignoreHamza)
            .putBoolean(KEY_MATCH_UNIFY_TAA_YA, options.unifyTaaAndYa)
            .putBoolean(KEY_MATCH_IGNORE_DIACRITICS, options.ignoreDiacritics)
            .putBoolean(KEY_MATCH_IGNORE_TATWEEL, options.ignoreTatweel)
            .putBoolean(KEY_MATCH_COLLAPSE_ELONGATION, options.collapseElongation)
            .putBoolean(KEY_MATCH_IGNORE_PUNCTUATION, options.ignorePunctuation)
            .putBoolean(KEY_MATCH_STRIP_AT, options.stripAtSymbol)
            .putBoolean(KEY_MATCH_COLLAPSE_WHITESPACE, options.collapseWhitespace)
            .putString(KEY_MATCH_IGNORED_WORDS, cleanedIgnored)
            .apply()
    }

    fun getRoundWinnerLimit(): Int =
        prefs.getInt(KEY_ROUND_WINNER_LIMIT, DEFAULT_ROUND_WINNER_LIMIT).coerceIn(1, 200)

    fun setRoundWinnerLimit(limit: Int) {
        prefs.edit().putInt(KEY_ROUND_WINNER_LIMIT, limit.coerceIn(1, 200)).apply()
    }

    fun getConsentAcceptedVersion(): Int =
        prefs.getInt(KEY_CONSENT_VERSION, 0)

    fun setConsentAcceptedVersion(version: Int = CURRENT_CONSENT_VERSION) {
        prefs.edit().putInt(KEY_CONSENT_VERSION, version).apply()
    }

    fun getAppearance(): AppAppearance =
        AppAppearance.fromRaw(prefs.getString(KEY_APP_APPEARANCE, null))

    fun setAppearance(appearance: AppAppearance) {
        prefs.edit().putString(KEY_APP_APPEARANCE, appearance.name).apply()
    }

    fun getAudienceBackgroundPath(): String =
        prefs.getString(KEY_AUDIENCE_BG_PATH, "").orEmpty()

    fun setAudienceBackgroundPath(path: String) {
        val oldPath = getAudienceBackgroundPath()
        if (oldPath.isNotBlank() && oldPath != path) {
            runCatching { File(oldPath).delete() }
        }
        if (path.isBlank()) {
            prefs.edit().remove(KEY_AUDIENCE_BG_PATH).apply()
        } else {
            prefs.edit().putString(KEY_AUDIENCE_BG_PATH, path).apply()
        }
    }

    fun getAudienceDim(): Float =
        prefs.getFloat(KEY_AUDIENCE_DIM, DEFAULT_AUDIENCE_DIM).coerceIn(0.25f, 0.90f)

    fun setAudienceDim(dim: Float) {
        prefs.edit().putFloat(KEY_AUDIENCE_DIM, dim.coerceIn(0.25f, 0.90f)).apply()
    }

    fun clearAll() {
        val logoPath = getStreamLogoPath()
        if (logoPath.isNotBlank()) {
            runCatching { File(logoPath).delete() }
        }
        val bgPath = getAudienceBackgroundPath()
        if (bgPath.isNotBlank()) {
            runCatching { File(bgPath).delete() }
        }
        prefs.edit().clear().apply()
        deleteKeyStoreEntry()
    }

    private fun deleteKeyStoreEntry() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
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
        private const val PREFS_NAME = "taraqqub_secure_prefs"
        private const val KEY_BRIDGE_TOKEN = "bridge_api_key_enc"
        private const val KEY_SCREEN_PRIVACY = "screen_privacy_flag_secure"
        private const val KEY_WINNER_DISPLAY_MODE = "winner_display_mode"
        private const val KEY_STREAM_BRAND_NAME = "stream_brand_name"
        private const val KEY_STREAM_LOGO_PATH = "stream_logo_path"
        private const val KEY_MATCH_IGNORE_HAMZA = "match_ignore_hamza"
        private const val KEY_MATCH_UNIFY_TAA_YA = "match_unify_taa_ya"
        private const val KEY_MATCH_IGNORE_DIACRITICS = "match_ignore_diacritics"
        private const val KEY_MATCH_IGNORE_TATWEEL = "match_ignore_tatweel"
        private const val KEY_MATCH_COLLAPSE_ELONGATION = "match_collapse_elongation"
        private const val KEY_MATCH_IGNORE_PUNCTUATION = "match_ignore_punctuation"
        private const val KEY_MATCH_STRIP_AT = "match_strip_at"
        private const val KEY_MATCH_COLLAPSE_WHITESPACE = "match_collapse_whitespace"
        private const val KEY_MATCH_IGNORED_WORDS = "match_ignored_words"
        private const val KEY_ROUND_WINNER_LIMIT = "round_winner_limit"
        private const val DEFAULT_ROUND_WINNER_LIMIT = 200
        private const val KEY_CONSENT_VERSION = "legal_consent_version"
        const val CURRENT_CONSENT_VERSION = 2
        private const val KEY_APP_APPEARANCE = "app_appearance_mode"
        private const val KEY_AUDIENCE_BG_PATH = "audience_background_path"
        private const val KEY_AUDIENCE_DIM = "audience_background_dim"
        private const val DEFAULT_AUDIENCE_DIM = 0.62f
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "taraqqub_aes_gcm_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
