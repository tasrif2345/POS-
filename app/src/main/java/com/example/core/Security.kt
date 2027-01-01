package com.example.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.regex.Pattern
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class PasswordStrengthLevel {
    EMPTY,
    WEAK,
    FAIR,
    STRONG
}

data class PasswordStrength(
    val level: PasswordStrengthLevel,
    val score: Int, // 0..4
    val progress: Float // 0f..1f
)

/**
 * Production offline security utilities for Loos POS:
 * - Argon2id password/PIN/recovery-key hashing (BouncyCastle pure-Java implementation, RFC 9106 v1.3).
 * - Legacy PBKDF2WithHmacSHA256 verification so previously stored accounts continue to sign in
 *   and upgrade transparently to Argon2id on login.
 * - Constant-time hash comparison to prevent timing side channels.
 * - Android Keystore AES-256-GCM sealing/unsealing for device-bound secrets (SQLCipher key & local session).
 * - Portable password-based AES-256-GCM encryption for external backups.
 */
object Security {
    private const val ARGON2_PREFIX = "argon2id$"
    private const val ARGON2_MEMORY_KB = 16_384 // 16 MiB — strong & responsive on budget Android POS devices
    private const val ARGON2_ITERATIONS = 3
    private const val ARGON2_PARALLELISM = 1
    private const val ARGON2_HASH_BYTES = 32

    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private const val KEYSTORE_ALIAS = "loos_pos_master_key_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val SECURE_PREFS_NAME = "loos_pos_secure_store"
    private const val PREF_DB_KEY_SEALED = "sqlcipher_db_key_sealed"
    private const val PREF_ACTIVE_SESSION_SEALED = "active_session_sealed"

    private val EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )

    private val random = SecureRandom()

    data class HashedSecret(val hashBase64: String, val saltBase64: String)

    fun isValidEmail(email: String): Boolean {
        val clean = email.trim()
        return clean.isNotEmpty() && clean.length <= 254 && EMAIL_PATTERN.matcher(clean).matches()
    }

    fun normalizeEmail(email: String): String = email.trim().lowercase()

    /** Masks email for safe multi-user disambiguation without revealing full address on Login. */
    fun maskEmail(email: String): String {
        val clean = email.trim()
        val at = clean.indexOf('@')
        if (at <= 1) return "***"
        val local = clean.substring(0, at)
        val domain = clean.substring(at)
        val visible = local.take(2)
        return "${visible}***$domain"
    }

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength(PasswordStrengthLevel.EMPTY, 0, 0f)
        var score = 0
        if (password.length >= 6) score++
        if (password.length >= 10) score++
        val hasUpper = password.any { it.isUpperCase() }
        val hasLower = password.any { it.isLowerCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() }
        if (hasDigit && (hasLower || hasUpper)) score++
        if ((hasUpper && hasLower) || hasSymbol) score++

        val clamped = score.coerceIn(1, 4)
        val level = when {
            password.length < 6 -> PasswordStrengthLevel.WEAK
            clamped <= 1 -> PasswordStrengthLevel.WEAK
            clamped == 2 -> PasswordStrengthLevel.FAIR
            else -> PasswordStrengthLevel.STRONG
        }
        return PasswordStrength(level, clamped, clamped / 4f)
    }

    fun generateSalt(bytes: Int = SALT_BYTES): ByteArray {
        val salt = ByteArray(bytes)
        random.nextBytes(salt)
        return salt
    }

    /** Hashes a password, PIN, or recovery key using Argon2id (RFC 9106 v1.3). */
    fun hashSecret(
        secret: String,
        memoryKb: Int = ARGON2_MEMORY_KB,
        iterations: Int = ARGON2_ITERATIONS,
        parallelism: Int = ARGON2_PARALLELISM
    ): HashedSecret {
        val salt = generateSalt(SALT_BYTES)
        val hash = deriveArgon2id(secret, salt, memoryKb, iterations, parallelism, ARGON2_HASH_BYTES)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)
        hash.fill(0)
        val encoded = "${ARGON2_PREFIX}v=19\$m=$memoryKb,t=$iterations,p=$parallelism\$$saltB64\$$hashB64"
        return HashedSecret(hashBase64 = encoded, saltBase64 = saltB64)
    }

    fun isArgon2idHash(storedHash: String): Boolean = storedHash.startsWith(ARGON2_PREFIX)

    /** Verifies either Argon2id PHC hash or legacy PBKDF2WithHmacSHA256 hash using constant-time comparison. */
    fun verifySecret(
        secret: String,
        expectedHashBase64: String,
        saltBase64: String,
        legacyIterations: Int = PBKDF2_ITERATIONS
    ): Boolean {
        if (secret.isEmpty() || expectedHashBase64.isEmpty()) return false
        return try {
            if (expectedHashBase64.startsWith(ARGON2_PREFIX)) {
                verifyArgon2id(secret, expectedHashBase64)
            } else {
                val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
                val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
                val actual = derivePbkdf2(secret, salt, legacyIterations, expected.size * 8)
                val ok = MessageDigest.isEqual(actual, expected)
                actual.fill(0)
                ok
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun verifyArgon2id(secret: String, encoded: String): Boolean {
        // Format: argon2id$v=19$m=16384,t=3,p=1$<saltB64>$<hashB64>
        val parts = encoded.split('$')
        if (parts.size != 5 || parts[0] != "argon2id") return false
        val params = parts[2].split(',').associate { kv ->
            val pair = kv.split('=')
            require(pair.size == 2)
            pair[0] to pair[1].toInt()
        }
        val m = params["m"] ?: return false
        val t = params["t"] ?: return false
        val p = params["p"] ?: return false
        val salt = Base64.decode(parts[3], Base64.NO_WRAP)
        val expected = Base64.decode(parts[4], Base64.NO_WRAP)
        val actual = deriveArgon2id(secret, salt, m, t, p, expected.size)
        val match = MessageDigest.isEqual(actual, expected)
        actual.fill(0)
        return match
    }

    private fun deriveArgon2id(
        password: String,
        salt: ByteArray,
        memoryKb: Int,
        iterations: Int,
        parallelism: Int,
        outputBytes: Int
    ): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withSalt(salt)
            .withMemoryAsKB(memoryKb)
            .withIterations(iterations)
            .withParallelism(parallelism)
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(params)
        val pwBytes = password.toByteArray(Charsets.UTF_8)
        val out = ByteArray(outputBytes)
        return try {
            generator.generateBytes(pwBytes, out, 0, out.size)
            out
        } finally {
            pwBytes.fill(0)
        }
    }

    private fun derivePbkdf2(password: String, salt: ByteArray, iterations: Int, keyBits: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, keyBits)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Generates a cryptographically secure random session token. */
    fun generateSessionToken(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE)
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

    /** Seals a short string using the device's Android Keystore AES-256-GCM key. */
    fun sealWithKeystore(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    /** Unseals a string previously sealed with [sealWithKeystore]. */
    fun unsealWithKeystore(sealed: String): String? {
        return try {
            val parts = sealed.split(':')
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns a device-bound 256-bit passphrase for SQLCipher, generated once with SecureRandom
     * and stored sealed inside Android Keystore.
     */
    fun getOrCreateDatabasePassphrase(context: Context): ByteArray {
        val prefs = context.applicationContext.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        val existingSealed = prefs.getString(PREF_DB_KEY_SEALED, null)
        if (!existingSealed.isNullOrBlank()) {
            val unsealedB64 = unsealWithKeystore(existingSealed)
            if (!unsealedB64.isNullOrBlank()) {
                return Base64.decode(unsealedB64, Base64.NO_WRAP)
            }
        }
        val keyBytes = ByteArray(32)
        random.nextBytes(keyBytes)
        val keyB64 = Base64.encodeToString(keyBytes, Base64.NO_WRAP)
        val sealed = sealWithKeystore(keyB64)
        prefs.edit().putString(PREF_DB_KEY_SEALED, sealed).apply()
        return keyBytes
    }

    /** Saves an encrypted active session token descriptor using Android Keystore. */
    fun saveEncryptedSession(context: Context, sessionPayloadJson: String) {
        val prefs = context.applicationContext.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        val sealed = runCatching { sealWithKeystore(sessionPayloadJson) }.getOrNull() ?: return
        prefs.edit().putString(PREF_ACTIVE_SESSION_SEALED, sealed).apply()
    }

    fun readEncryptedSession(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        val sealed = prefs.getString(PREF_ACTIVE_SESSION_SEALED, null) ?: return null
        return unsealWithKeystore(sealed)
    }

    fun clearEncryptedSession(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(PREF_ACTIVE_SESSION_SEALED).apply()
    }

    /** Encrypts backup bytes using a separate backup password (portable to a new phone without old Keystore). */
    fun encryptBackupBytes(plainBytes: ByteArray, password: String): ByteArray {
        val salt = generateSalt()
        val keyBytes = derivePbkdf2(password, salt, PBKDF2_ITERATIONS, 256)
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

    /** Decrypts and authenticates an encrypted Loos POS / Universal POS backup file. */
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

        val keyBytes = derivePbkdf2(password, salt, PBKDF2_ITERATIONS, 256)
        val key = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))
}
