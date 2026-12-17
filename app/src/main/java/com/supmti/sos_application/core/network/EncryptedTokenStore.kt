package com.supmti.sos_application.core.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores ciphertext in private preferences; the AES key is generated and retained by Android Keystore. */
class EncryptedTokenStore(context: Context) : TokenStore {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    override fun read(): SessionTokens? {
        val envelope = preferences.getString(TOKEN_VALUE, null) ?: return null
        return try {
            val parts = envelope.split(ENVELOPE_SEPARATOR)
            require(parts.size == 2)
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val values = cipher.doFinal(ciphertext).toString(Charsets.UTF_8).split(DATA_SEPARATOR)
            require(values.size == 4)
            SessionTokens(
                accessToken = values[0],
                accessTokenExpiresIn = values[1].toLong(),
                refreshToken = values[2],
                refreshTokenExpiresIn = values[3].toLong(),
            )
        } catch (_: Exception) {
            clear()
            null
        }
    }

    @Synchronized
    override fun write(tokens: SessionTokens) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val clearText = listOf(
            tokens.accessToken,
            tokens.accessTokenExpiresIn.toString(),
            tokens.refreshToken,
            tokens.refreshTokenExpiresIn.toString(),
        ).joinToString(DATA_SEPARATOR).toByteArray(Charsets.UTF_8)
        val ciphertext = cipher.doFinal(clearText)
        val envelope = listOf(
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
            Base64.encodeToString(ciphertext, Base64.NO_WRAP),
        ).joinToString(ENVELOPE_SEPARATOR)
        check(preferences.edit().putString(TOKEN_VALUE, envelope).commit()) {
            "Le stockage sécurisé de session n'a pas pu être écrit."
        }
    }

    @Synchronized
    override fun clear() {
        check(preferences.edit().clear().commit()) {
            "Le stockage sécurisé de session n'a pas pu être effacé."
        }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES = "sos_secure_session_v1"
        const val TOKEN_VALUE = "encrypted_tokens"
        const val KEY_ALIAS = "sos_session_aes_gcm_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val ENVELOPE_SEPARATOR = "."
        const val DATA_SEPARATOR = "|"
    }
}
