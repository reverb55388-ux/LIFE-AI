package com.example.memory

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CipherPayload(
    val text: String,
    val isEncrypted: Boolean
)

interface MemoryCipher {
    val schemeName: String
    val isHardwareProtected: Boolean
    fun encrypt(plainText: String): CipherPayload
    fun decrypt(storedText: String, isEncrypted: Boolean): String
}

/**
 * Computes normalized SHA-256 hashes for privacy-preserving duplicate detection
 * without needing plaintext search indices in SQLite.
 */
object MemoryHasher {
    fun normalize(raw: String): String =
        raw.trim().lowercase().replace(Regex("""\s+"""), " ")

    fun sha256Hex(title: String, content: String): String {
        val canonical = "${normalize(title)}|${normalize(content)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Shared AES-256-GCM implementation parameterized by a SecretKey provider.
 * Envelope format: "enc:v1:<base64_iv>:<base64_ciphertext>"
 */
class AesGcmMemoryCipher(
    private val keyProvider: () -> SecretKey?,
    override val schemeName: String,
    override val isHardwareProtected: Boolean,
    private val base64Encoder: (ByteArray) -> String = {
        Base64.encodeToString(it, Base64.NO_WRAP)
    },
    private val base64Decoder: (String) -> ByteArray = {
        Base64.decode(it, Base64.NO_WRAP)
    }
) : MemoryCipher {

    override fun encrypt(plainText: String): CipherPayload {
        if (plainText.isEmpty()) return CipherPayload("", isEncrypted = false)
        val key = keyProvider() ?: return CipherPayload(plainText, isEncrypted = false)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val encoded = "$PREFIX${base64Encoder(iv)}:${base64Encoder(cipherBytes)}"
            CipherPayload(encoded, isEncrypted = true)
        } catch (_: Exception) {
            CipherPayload(plainText, isEncrypted = false)
        }
    }

    override fun decrypt(storedText: String, isEncrypted: Boolean): String {
        if (!isEncrypted && !storedText.startsWith(PREFIX)) return storedText
        if (!storedText.startsWith(PREFIX)) return storedText
        val key = keyProvider() ?: return "[Encrypted memory — Keystore unavailable]"
        return try {
            val parts = storedText.removePrefix(PREFIX).split(":", limit = 2)
            if (parts.size != 2) return "[Corrupted encrypted memory]"
            val iv = base64Decoder(parts[0])
            val ct = base64Decoder(parts[1])
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Exception) {
            "[Unable to decrypt memory record]"
        }
    }

    companion object {
        const val PREFIX = "enc:v1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128
    }
}

/**
 * Production Android Keystore-backed AES-256-GCM cipher.
 * Reports honestly if AndroidKeyStore is unavailable (e.g., JVM test sandbox).
 */
class AndroidKeystoreMemoryCipher : MemoryCipher {
    private val keyAlias = "life_ai_memory_aes_v1"

    private fun getOrCreateKey(): SecretKey? = try {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(keyAlias, null) as? SecretKey
        if (existing != null) {
            existing
        } else {
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        }
    } catch (_: Exception) {
        null
    }

    private val available: Boolean by lazy { getOrCreateKey() != null }

    private val delegate by lazy {
        AesGcmMemoryCipher(
            keyProvider = { getOrCreateKey() },
            schemeName = if (available) "Android Keystore (AES-256-GCM)" else "Device-local (Keystore unavailable)",
            isHardwareProtected = available
        )
    }

    override val schemeName: String get() = delegate.schemeName
    override val isHardwareProtected: Boolean get() = delegate.isHardwareProtected

    override fun encrypt(plainText: String): CipherPayload = delegate.encrypt(plainText)
    override fun decrypt(storedText: String, isEncrypted: Boolean): String = delegate.decrypt(storedText, isEncrypted)

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
