package com.example.tuneatlas.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.secretDataStore by preferencesDataStore(name = "tuneatlas_keystore_secrets")

/**
 * Stores user-supplied API keys (AI Providers, AcoustID) encrypted with AES-256-GCM
 * backed by the Android Keystore hardware-protected key.
 *
 * Security contract:
 * - Saved keys are NEVER returned to UI layers in plaintext.
 * - Only non-reversible masked hints (e.g. "Saved (••••1234)") and presence booleans
 *   are exposed to ViewModels/UI.
 * - [decryptSecretForInternalRequest] is restricted to network repository clients.
 */
class KeystoreSecretManager(private val context: Context) {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "tuneatlas_api_master_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }

    private fun cipherKey(secretId: String) = stringPreferencesKey("enc_secret_$secretId")
    private fun hintKey(secretId: String) = stringPreferencesKey("hint_secret_$secretId")

    suspend fun saveSecret(secretId: String, plainTextSecret: String): Result<String> {
        val trimmed = plainTextSecret.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("API key cannot be blank."))
        }
        return runCatching {
            val encryptedPayload = encryptWithKeystore(trimmed)
            val nonReversibleHint = buildMaskedHint(trimmed)
            context.secretDataStore.edit { prefs ->
                prefs[cipherKey(secretId)] = encryptedPayload
                prefs[hintKey(secretId)] = nonReversibleHint
            }
            nonReversibleHint
        }
    }

    suspend fun clearSecret(secretId: String) {
        context.secretDataStore.edit { prefs ->
            prefs.remove(cipherKey(secretId))
            prefs.remove(hintKey(secretId))
        }
    }

    fun observeHasSecret(secretId: String): Flow<Boolean> =
        context.secretDataStore.data.map { prefs ->
            !prefs[cipherKey(secretId)].isNullOrBlank()
        }

    fun observeMaskedHint(secretId: String): Flow<String?> =
        context.secretDataStore.data.map { prefs ->
            prefs[hintKey(secretId)]
        }

    suspend fun hasSecret(secretId: String): Boolean =
        !context.secretDataStore.data.first()[cipherKey(secretId)].isNullOrBlank()

    /**
     * Internal-only method used exclusively by outbound HTTP clients at request time.
     * Never expose the returned String to UI state, logs, or exports.
     */
    internal suspend fun decryptSecretForInternalRequest(secretId: String): String? {
        val payload = context.secretDataStore.data.first()[cipherKey(secretId)] ?: return null
        return runCatching { decryptWithKeystore(payload) }.getOrNull()
    }

    private fun buildMaskedHint(secret: String): String {
        return if (secret.length >= 10) {
            "Encrypted ••••${secret.takeLast(4)}"
        } else {
            "Encrypted (Hidden)"
        }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptWithKeystore(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val encryptedBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val ivEncoded = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataEncoded = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
        return "$ivEncoded:$dataEncoded"
    }

    private fun decryptWithKeystore(payload: String): String {
        val parts = payload.split(":")
        require(parts.size == 2) { "Corrupt encrypted secret payload" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, StandardCharsets.UTF_8)
    }
}
