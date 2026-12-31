package com.example.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Security utilities:
 * - Salted slow PBKDF2WithHmacSHA256 hashing (120,000 iterations) for passwords, PINs, and recovery keys.
 *   Note: Android's platform JCE provides PBKDF2 natively with zero extra native binaries.
 * - Constant-time verification to avoid timing side channels.
 * - Android Keystore AES-256-GCM sealing for device-bound secrets.
 * - Portable password-based AES-256-GCM encryption for external backups (independent of phone Keystore).
 */
object Security {
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val HASH_KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val KEYSTORE_ALIAS = "universal_pos_master_key_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"

    private val random = SecureRandom()

    data class HashedSecret(val hashBase64: String, val saltBase64: String)

    fun generateSalt(): ByteArray {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        return salt
    }

    fun hashSecret(secret: String, iterations: Int = PBKDF2_ITERATIONS): HashedSecret {
        val salt = generateSalt()
        val hash = deriveKeyBytes(secret, salt, iterations, HASH_KEY_BITS)
        return HashedSecret(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        )
    }

    fun verifySecret(secret: String, expectedHashBase64: String, saltBase64: String, iterations: Int = PBKDF2_ITERATIONS): Boolean {
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            val actual = deriveKeyBytes(secret, salt, iterations, expected.size * 8)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun deriveKeyBytes(password: String, salt: ByteArray, iterations: Int, keyBits: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, keyBits)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Generates a human-friendly one-time recovery key formatted as XXXX-XXXX-XXXX-XXXX. */
    fun generateRecoveryKey(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val groups = (0 until 4).map {
            (0 until 4).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
        }
        return groups.joinToString("-")
    }

    fun normalizeRecoveryKey(input: String): String {
        return input.trim().uppercase().replace(" ", "").replace("-", "")
    }

    /** Ensures an AES-256-GCM key exists inside Android Keystore and returns it. */
    private fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEYSTORE_ALIAS, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    /** Seals a short string using the device's Android Keystore AES key. */
    fun sealWithKeystore(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    /** Encrypts backup bytes using a separate backup password (portable to a new phone without old Keystore). */
    fun encryptBackupBytes(plainBytes: ByteArray, password: String): ByteArray {
        val salt = generateSalt()
        val keyBytes = deriveKeyBytes(password, salt, PBKDF2_ITERATIONS, 256)
        val key = SecretKeySpec(keyBytes, "AES")
        val iv = ByteArray(GCM_IV_BYTES)
        random.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherText = cipher.doFinal(plainBytes)

        // Format: [MAGIC 4B "UPOS"] [VER 1B = 1] [SALT 16B] [IV 12B] [CIPHERTEXT + TAG]
        val magic = byteArrayOf('U'.code.toByte(), 'P'.code.toByte(), 'O'.code.toByte(), 'S'.code.toByte())
        val version = byteArrayOf(1)
        return magic + version + salt + iv + cipherText
    }

    /** Decrypts and authenticates an encrypted Universal POS backup file. */
    fun decryptBackupBytes(encrypted: ByteArray, password: String): ByteArray {
        require(encrypted.size > 4 + 1 + SALT_BYTES + GCM_IV_BYTES + 16) {
            "Invalid backup file format"
        }
        val magic = String(encrypted.copyOfRange(0, 4), Charsets.US_ASCII)
        require(magic == "UPOS") { "Unrecognized backup file header" }
        val version = encrypted[4].toInt()
        require(version == 1) { "Unsupported backup format version: $version" }

        val saltStart = 5
        val ivStart = saltStart + SALT_BYTES
        val dataStart = ivStart + GCM_IV_BYTES

        val salt = encrypted.copyOfRange(saltStart, ivStart)
        val iv = encrypted.copyOfRange(ivStart, dataStart)
        val cipherText = encrypted.copyOfRange(dataStart, encrypted.size)

        val keyBytes = deriveKeyBytes(password, salt, PBKDF2_ITERATIONS, 256)
        val key = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
