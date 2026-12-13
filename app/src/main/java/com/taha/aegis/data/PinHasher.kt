package com.taha.aegis.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hashes the app-lock PIN with PBKDF2-HMAC-SHA256. Only the salt and derived
 * key are stored; the PIN itself never touches disk.
 */
object PinHasher {

    private const val ITERATIONS = 150_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    data class Record(
        val saltBase64: String,
        val hashBase64: String,
        val iterations: Int
    )

    fun create(pin: String, iterations: Int = ITERATIONS): Record {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt, iterations)
        return Record(
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            hashBase64 = Base64.getEncoder().encodeToString(hash),
            iterations = iterations
        )
    }

    fun verify(pin: String, record: Record): Boolean {
        return runCatching {
            val salt = Base64.getDecoder().decode(record.saltBase64)
            val expected = Base64.getDecoder().decode(record.hashBase64)
            val actual = derive(pin, salt, record.iterations)
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }
}
