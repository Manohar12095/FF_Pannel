package com.dripclient.app.data.license

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-GCM wrapper around an Android Keystore key (docs/ARCHITECTURE.md 6).
 * Replaces the deprecated `androidx.security:security-crypto` library.
 * Every failure returns null: a broken keystore must look like "no stored secret", never a crash.
 */
class SecureStore(context: Context) {

    private val appContext = context.applicationContext

    fun encrypt(plainText: String): String? {
        if (plainText.isEmpty()) return ""
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(appContext))
            val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val body = Base64.encodeToString(cipherText, Base64.NO_WRAP)
            "$PREFIX$iv.$body"
        } catch (error: Exception) {
            Log.w(TAG, "encrypt failed", error)
            null
        }
    }

    fun decrypt(blob: String): String? {
        if (blob.isEmpty()) return ""
        if (!blob.startsWith(PREFIX)) return null
        return try {
            val parts = blob.removePrefix(PREFIX).split('.', limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val body = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(appContext), GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (error: Exception) {
            Log.w(TAG, "decrypt failed", error)
            null
        }
    }

    private fun secretKey(context: Context): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val TAG = "DripLicense"
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "drip_secure_store_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFIX = "v1:"
    }
}
