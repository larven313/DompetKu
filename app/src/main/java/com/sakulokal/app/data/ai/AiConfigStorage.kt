package com.sakulokal.app.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class AiConfigState(
    val hasGeminiApiKey: Boolean = false,
    val maskedKeyHint: String = "",
    val dailyAutoSummaryEnabled: Boolean = true
)

/**
 * Menyimpan Gemini API Key secara terenkripsi menggunakan Android Keystore AES-256-GCM
 * agar tidak pernah disimpan sebagai plaintext maupun di-log.
 */
@Singleton
class AiConfigStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _configState = MutableStateFlow(readState())
    val configState: StateFlow<AiConfigState> = _configState.asStateFlow()

    fun getGeminiApiKey(): String? {
        val cipherB64 = prefs.getString(KEY_API_CIPHER, null) ?: return null
        val ivB64 = prefs.getString(KEY_API_IV, null) ?: return null
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateMasterKey(),
                GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP))
            )
            val plain = cipher.doFinal(Base64.decode(cipherB64, Base64.NO_WRAP))
            String(plain, StandardCharsets.UTF_8).trim().ifBlank { null }
        }.getOrNull()
    }

    fun saveGeminiApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearGeminiApiKey()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val encrypted = cipher.doFinal(trimmed.toByteArray(StandardCharsets.UTF_8))
        prefs.edit()
            .putString(KEY_API_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(KEY_API_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
        _configState.value = readState()
    }

    fun clearGeminiApiKey() {
        prefs.edit()
            .remove(KEY_API_CIPHER)
            .remove(KEY_API_IV)
            .apply()
        _configState.value = readState()
    }

    fun isDailyAutoSummaryEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_DAILY_ENABLED, true)

    fun setDailyAutoSummaryEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_DAILY_ENABLED, enabled).apply()
        _configState.value = readState()
    }

    private fun readState(): AiConfigState {
        val key = getGeminiApiKey()
        val hint = if (key.isNullOrBlank()) {
            ""
        } else if (key.length > 8) {
            "${key.take(4)}••••••••${key.takeLast(4)}"
        } else {
            "••••••••"
        }
        return AiConfigState(
            hasGeminiApiKey = !key.isNullOrBlank(),
            maskedKeyHint = hint,
            dailyAutoSummaryEnabled = isDailyAutoSummaryEnabled()
        )
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "dompetku_ai_vault"
        private const val KEY_API_CIPHER = "gemini_api_cipher"
        private const val KEY_API_IV = "gemini_api_iv"
        private const val KEY_AUTO_DAILY_ENABLED = "ai_daily_auto_enabled"
        private const val KEYSTORE_ALIAS = "DompetKuAiMasterKey"
    }
}
