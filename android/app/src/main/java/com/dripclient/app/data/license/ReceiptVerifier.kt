package com.dripclient.app.data.license

import android.util.Log
import kotlinx.serialization.json.Json
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Verifies the ES256 receipt with the embedded public key (docs/ARCHITECTURE.md 6).
 * The receipt is `base64url(payloadJson) + "." + base64url(DER signature)`; the signature covers the
 * ASCII bytes of the first segment. Purely a tamper deterrent: the server stays authoritative.
 */
class ReceiptVerifier(private val publicKeyPem: String) {
    private val json = Json { ignoreUnknownKeys = true }

    private val publicKey: PublicKey? by lazy { parsePublicKey(publicKeyPem) }

    fun verify(receipt: String, expectedKeyPrefix: String? = null): ReceiptPayloadDto? {
        val key = publicKey ?: return null
        val parts = receipt.split('.')
        if (parts.size != 2) return null
        val body = parts[0]
        val signatureBytes = try {
            Base64.getUrlDecoder().decode(parts[1].trim())
        } catch (_: IllegalArgumentException) {
            return null
        }
        val signatureValid = try {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(key)
                update(body.toByteArray(Charsets.US_ASCII))
                verify(signatureBytes)
            }
        } catch (error: Exception) {
            Log.w(TAG, "receipt signature check failed", error)
            false
        }
        if (!signatureValid) return null

        val payload = try {
            val jsonText = String(Base64.getUrlDecoder().decode(body), Charsets.UTF_8)
            json.decodeFromString(ReceiptPayloadDto.serializer(), jsonText)
        } catch (error: Exception) {
            Log.w(TAG, "receipt payload unreadable", error)
            return null
        }
        if (payload.keyPrefix.isBlank()) return null
        if (expectedKeyPrefix != null && !payload.keyPrefix.equals(expectedKeyPrefix, ignoreCase = true)) {
            return null
        }
        return payload
    }

    private fun parsePublicKey(pem: String): PublicKey? = try {
        val cleaned = pem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("\\s".toRegex(), "")
        val encoded = Base64.getDecoder().decode(cleaned)
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(encoded))
    } catch (error: Exception) {
        Log.e(TAG, "receipt public key unreadable", error)
        null
    }

    private companion object {
        const val TAG = "DripLicense"
    }
}
