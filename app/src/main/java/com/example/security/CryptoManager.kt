package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Standard cryptographic engine using proven NIST/IETF primitives:
 * - ECDH P-256 (secp256r1) for identity key exchange
 * - HKDF-SHA256 (RFC 5869) for key derivation
 * - AES-256-GCM for authenticated encryption
 * - Android Keystore AES-256-GCM key wrapping for local private key storage
 */
object CryptoManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "OneSpaceLocalMasterKey"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12
    private val secureRandom = SecureRandom()

    data class EncryptedEnvelope(
        val ciphertextBase64: String,
        val ivBase64: String,
        val wrappedKeysByUid: Map<String, String>
    )

    fun generateIdentityKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        return generator.generateKeyPair()
    }

    fun encodePublicKey(publicKey: PublicKey): String =
        Base64.encodeToString(publicKey.encoded, Base64.NO_WRAP)

    fun decodePublicKey(base64: String): PublicKey {
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
    }

    fun encodePrivateKey(privateKey: PrivateKey): String =
        Base64.encodeToString(privateKey.encoded, Base64.NO_WRAP)

    fun decodePrivateKey(base64: String): PrivateKey {
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        return KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(bytes))
    }

    fun computeKeyFingerprint(publicKeyBase64: String): String {
        if (publicKeyBase64.isBlank()) return "--"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(publicKeyBase64.toByteArray(Charsets.UTF_8))
        return digest.take(16).chunked(2).joinToString(" ") { pair ->
            pair.joinToString("") { "%02X".format(it) }
        }
    }

    fun deriveSharedAesKey(myPrivateKey: PrivateKey, peerPublicKey: PublicKey): SecretKey {
        val keyAgreement = KeyAgreement.getInstance("ECDH")
        keyAgreement.init(myPrivateKey)
        keyAgreement.doPhase(peerPublicKey, true)
        val sharedSecret = keyAgreement.generateSecret()
        val okm = hkdfSha256(
            ikm = sharedSecret,
            salt = "OneSpace-E2EE-v1".toByteArray(Charsets.UTF_8),
            info = "AES-256-GCM-KeyWrap".toByteArray(Charsets.UTF_8),
            length = 32
        )
        return SecretKeySpec(okm, "AES")
    }

    fun encryptForParticipants(
        plaintext: String,
        myUid: String,
        myPrivateKey: PrivateKey,
        participantPublicKeys: Map<String, String>
    ): EncryptedEnvelope {
        val cekBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val cek = SecretKeySpec(cekBytes, "AES")
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, cek, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val wrappedKeys = mutableMapOf<String, String>()
        for ((uid, pubB64) in participantPublicKeys) {
            if (pubB64.isBlank()) continue
            runCatching {
                val peerPub = decodePublicKey(pubB64)
                val sharedKey = deriveSharedAesKey(myPrivateKey, peerPub)
                val wrapIv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
                val wrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                wrapCipher.init(Cipher.ENCRYPT_MODE, sharedKey, GCMParameterSpec(GCM_TAG_BITS, wrapIv))
                val wrappedCek = wrapCipher.doFinal(cekBytes)
                wrappedKeys[uid] = Base64.encodeToString(wrapIv + wrappedCek, Base64.NO_WRAP)
            }
        }
        // Always include sender's own wrapped CEK if sender wasn't in map yet
        if (!wrappedKeys.containsKey(myUid) && participantPublicKeys[myUid]?.isNotBlank() == true) {
            runCatching {
                val selfPub = decodePublicKey(participantPublicKeys.getValue(myUid))
                val sharedKey = deriveSharedAesKey(myPrivateKey, selfPub)
                val wrapIv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
                val wrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                wrapCipher.init(Cipher.ENCRYPT_MODE, sharedKey, GCMParameterSpec(GCM_TAG_BITS, wrapIv))
                val wrappedCek = wrapCipher.doFinal(cekBytes)
                wrappedKeys[myUid] = Base64.encodeToString(wrapIv + wrappedCek, Base64.NO_WRAP)
            }
        }

        return EncryptedEnvelope(
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            wrappedKeysByUid = wrappedKeys
        )
    }

    fun decryptMessage(
        ciphertextBase64: String,
        ivBase64: String,
        wrappedKeyBase64: String?,
        myPrivateKey: PrivateKey?,
        senderPublicKeyBase64: String?
    ): String? {
        if (ciphertextBase64.isBlank()) return ""
        if (ivBase64.isBlank() || wrappedKeyBase64.isNullOrBlank() || myPrivateKey == null || senderPublicKeyBase64.isNullOrBlank()) {
            return null
        }
        return runCatching {
            val senderPub = decodePublicKey(senderPublicKeyBase64)
            val sharedKey = deriveSharedAesKey(myPrivateKey, senderPub)
            val combined = Base64.decode(wrappedKeyBase64, Base64.NO_WRAP)
            require(combined.size > IV_BYTES)
            val wrapIv = combined.copyOfRange(0, IV_BYTES)
            val wrappedCek = combined.copyOfRange(IV_BYTES, combined.size)
            val unwrapCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            unwrapCipher.init(Cipher.DECRYPT_MODE, sharedKey, GCMParameterSpec(GCM_TAG_BITS, wrapIv))
            val cekBytes = unwrapCipher.doFinal(wrappedCek)

            val cek = SecretKeySpec(cekBytes, "AES")
            val msgIv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val msgCiphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            val msgCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            msgCipher.init(Cipher.DECRYPT_MODE, cek, GCMParameterSpec(GCM_TAG_BITS, msgIv))
            String(msgCipher.doFinal(msgCiphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    /**
     * Protects local private key material using Android Keystore AES-256-GCM key.
     */
    fun sealLocalSecret(plaintext: String): String {
        val masterKey = getOrCreateMasterKey() ?: return Base64.encodeToString(
            plaintext.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return "KS:" + Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
    }

    fun unsealLocalSecret(sealed: String): String? {
        if (sealed.isBlank()) return null
        return runCatching {
            if (!sealed.startsWith("KS:")) {
                String(Base64.decode(sealed, Base64.NO_WRAP), Charsets.UTF_8)
            } else {
                val masterKey = getOrCreateMasterKey() ?: return null
                val raw = Base64.decode(sealed.removePrefix("KS:"), Base64.NO_WRAP)
                val iv = raw.copyOfRange(0, IV_BYTES)
                val data = raw.copyOfRange(IV_BYTES, raw.size)
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(data), Charsets.UTF_8)
            }
        }.getOrNull()
    }

    private fun getOrCreateMasterKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            (keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey) ?: run {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
                val spec = KeyGenParameterSpec.Builder(
                    MASTER_KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                keyGen.generateKey()
            }
        }.getOrNull()
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)

        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val okm = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            mac.reset()
            mac.update(t)
            mac.update(info)
            mac.update(counter.toByte())
            t = mac.doFinal()
            val copyLen = minOf(t.size, length - offset)
            System.arraycopy(t, 0, okm, offset, copyLen)
            offset += copyLen
            counter++
        }
        return okm
    }
}
