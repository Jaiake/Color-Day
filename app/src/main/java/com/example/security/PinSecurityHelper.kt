package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic helpers for Parental PIN protection (salted PBKDF2-HMAC-SHA256)
 * and high-entropy single-use caregiver invitation codes.
 */
object PinSecurityHelper {
    private const val ITERATIONS = 65_536
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private val secureRandom = SecureRandom()

    data class HashedPin(val hashBase64: String, val saltBase64: String)

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it.isDigit() }

    fun hashPin(pin: String): HashedPin {
        require(isValidPinFormat(pin)) { "Parental PIN must be 4 to 6 digits." }
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val hash = deriveKey(pin, salt)
        return HashedPin(
            hashBase64 = Base64.getEncoder().encodeToString(hash),
            saltBase64 = Base64.getEncoder().encodeToString(salt),
        )
    }

    fun verifyPin(candidatePin: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (!isValidPinFormat(candidatePin)) return false
        return try {
            val salt = Base64.getDecoder().decode(storedSaltBase64)
            val expectedHash = Base64.getDecoder().decode(storedHashBase64)
            val actualHash = deriveKey(candidatePin, salt)
            MessageDigest.isEqual(actualHash, expectedHash)
        } catch (_: Exception) {
            false
        }
    }

    private fun deriveKey(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

object InviteCodeGenerator {
    // Unambiguous uppercase alphanumeric alphabet (excludes O/0, I/1, L)
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    private const val CODE_LENGTH = 8
    private val secureRandom = SecureRandom()

    fun generateCode(): String = buildString(CODE_LENGTH) {
        repeat(CODE_LENGTH) {
            append(ALPHABET[secureRandom.nextInt(ALPHABET.length)])
        }
    }

    fun normalizeCode(raw: String): String =
        raw.trim().uppercase().replace("-", "").replace(" ", "")

    fun isValidCodeFormat(normalized: String): Boolean =
        normalized.length in 6..16 && normalized.all { it.isLetterOrDigit() }

    fun newClientRequestId(prefix: String = "evt"): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"
}
