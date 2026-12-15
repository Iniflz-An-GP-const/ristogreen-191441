package d7man.ristogreen.digital.data

import android.util.Base64
import org.json.JSONObject
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource

/**
 * Hybrid envelope the backend decrypts with WebCrypto:
 *  - a random 256-bit AES key encrypts the device-info JSON (AES/GCM/NoPadding, 96-bit IV, 128-bit tag;
 *    `ct` = ciphertext‖tag, as WebCrypto expects),
 *  - the AES key is wrapped with the server's RSA public key (RSA-OAEP, SHA-256 + MGF1 SHA-256).
 * Result = Base64 of {"k","iv","ct"}. The RSA public key is NOT hardcoded — it arrives at runtime from
 * the page over the AndroidHost WebMessage bridge. Returns null on any failure.
 */
object ZorbixPayloadCipher {
    fun encrypt(payloadJson: String, publicKeyBase64: String): String? = runCatching {
        val keyBytes = Base64.decode(publicKeyBase64, Base64.DEFAULT)
        val publicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(keyBytes))

        val aesKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val gcm = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        }
        val ct = gcm.doFinal(payloadJson.toByteArray(Charsets.UTF_8))

        val oaep = OAEPParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT,
        )
        val rsa = Cipher.getInstance("RSA/ECB/OAEPPadding").apply {
            init(Cipher.ENCRYPT_MODE, publicKey, oaep)
        }
        val wrappedKey = rsa.doFinal(aesKey.encoded)

        fun b64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val envelope = JSONObject().apply {
            put("k", b64(wrappedKey))
            put("iv", b64(iv))
            put("ct", b64(ct))
        }.toString()
        Base64.encodeToString(envelope.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }.getOrNull()
}
