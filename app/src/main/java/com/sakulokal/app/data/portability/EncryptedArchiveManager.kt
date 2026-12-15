package com.sakulokal.app.data.portability

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Backup & Restore arsip lokal terenkripsi AES-256-GCM (.dkbackup) 100% offline.
 */
object EncryptedArchiveManager {
    private const val MAGIC_HEADER = "DOMPETKU_ENC_V1"
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val PBKDF2_ITERATIONS = 100_000

    fun encryptJsonToStream(jsonPayload: String, password: String, outputStream: OutputStream) {
        require(password.length >= 4) { "Kata sandi backup minimal 4 karakter" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(rng::nextBytes)
        val iv = ByteArray(IV_LEN).also(rng::nextBytes)
        val key = deriveAesKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherText = cipher.doFinal(jsonPayload.toByteArray(StandardCharsets.UTF_8))

        val envelope = JSONObject().apply {
            put("magic", MAGIC_HEADER)
            put("salt", android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP))
            put("iv", android.util.Base64.encodeToString(iv, android.util.Base64.NO_WRAP))
            put("data", android.util.Base64.encodeToString(cipherText, android.util.Base64.NO_WRAP))
        }
        outputStream.bufferedWriter(StandardCharsets.UTF_8).use { writer ->
            writer.write(envelope.toString())
        }
    }

    fun decryptJsonFromStream(inputStream: InputStream, password: String): Result<String> = runCatching {
        val raw = inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        val envelope = JSONObject(raw)
        require(envelope.optString("magic") == MAGIC_HEADER) {
            "File arsip bukan format backup DompetKu yang valid"
        }
        val salt = android.util.Base64.decode(envelope.getString("salt"), android.util.Base64.NO_WRAP)
        val iv = android.util.Base64.decode(envelope.getString("iv"), android.util.Base64.NO_WRAP)
        val cipherBytes = android.util.Base64.decode(envelope.getString("data"), android.util.Base64.NO_WRAP)

        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plain = cipher.doFinal(cipherBytes)
        String(plain, StandardCharsets.UTF_8)
    }

    private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
