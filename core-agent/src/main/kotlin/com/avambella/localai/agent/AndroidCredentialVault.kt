package com.avambella.localai.agent

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.UUID
import java.nio.ByteBuffer
import java.nio.CharBuffer
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore-backed storage for provider credentials.
 *
 * Only an opaque reference is exposed to the agent layer. Ciphertext is stored in
 * private app preferences; the AES key is non-exportable and remains in Android Keystore.
 */
class AndroidCredentialVault(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "odin_provider_credentials",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun put(secret: CharArray): String {
        require(secret.isNotEmpty()) { "Credential cannot be empty" }
        val reference = "credential-${UUID.randomUUID()}"
        val encoded = Charsets.UTF_8.newEncoder().encode(CharBuffer.wrap(secret))
        val plaintext = ByteArray(encoded.remaining())
        encoded.get(plaintext)
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(plaintext)
            val payload = cipher.iv + encrypted
            check(preferences.edit().putString(reference, Base64.encodeToString(payload, Base64.NO_WRAP)).commit()) {
                "Unable to persist encrypted credential"
            }
            return reference
        } finally {
            plaintext.fill(0)
            secret.fill('\u0000')
        }
    }

    @Synchronized
    fun get(reference: String): CharArray? {
        if (!REFERENCE_PATTERN.matches(reference)) return null
        val encoded = preferences.getString(reference, null) ?: return null
        return try {
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            require(payload.size > IV_LENGTH + TAG_LENGTH_BYTES) { "Invalid encrypted credential" }
            val iv = payload.copyOfRange(0, IV_LENGTH)
            val ciphertext = payload.copyOfRange(IV_LENGTH, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
            val plaintext = cipher.doFinal(ciphertext)
            try {
                val decoded = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(plaintext))
                CharArray(decoded.remaining()).also { decoded.get(it) }
            } finally {
                plaintext.fill(0)
            }
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun delete(reference: String): Boolean {
        if (!REFERENCE_PATTERN.matches(reference)) return false
        return preferences.edit().remove(reference).commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "ojo_de_odin_provider_credentials_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
        const val TAG_LENGTH_BITS = 128
        const val TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8
        val REFERENCE_PATTERN = Regex("^credential-[0-9a-fA-F-]{36}$")
    }
}
