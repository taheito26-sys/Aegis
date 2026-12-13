package com.taha.aegis.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Exports settings and scan history as one AES-256-GCM blob. The key is derived from a user
 * passphrase with PBKDF2-HMAC-SHA256. The app-lock PIN hash is never included.
 */
object BackupManager {

    private val magic = byteArrayOf('A'.code.toByte(), 'E'.code.toByte(), 'G'.code.toByte(), 'I'.code.toByte(), 'S'.code.toByte(), '1'.code.toByte())
    private const val ITERATIONS = 150_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun export(context: Context, uri: Uri, passphrase: String) {
        val prefs = Prefs(context)
        val history = ScanHistoryStore(context)
        val payload = JSONObject()
            .put("version", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("settings", JSONObject(prefs.exportableSnapshot()))
            .put("history", JSONArray(history.exportJson()))
            .toString()

        val encrypted = encrypt(passphrase, payload.toByteArray(Charsets.UTF_8))
        context.contentResolver.openOutputStream(uri)?.use { it.write(encrypted) }
            ?: error("Could not open the selected file for writing")
    }

    /** Returns the number of scan records restored. */
    fun import(context: Context, uri: Uri, passphrase: String): Int {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read the selected file")
        val json = JSONObject(decrypt(passphrase, bytes))
        val settings = json.optJSONObject("settings") ?: JSONObject()
        val map = mutableMapOf<String, Any?>()
        settings.keys().forEach { key -> map[key] = settings.get(key) }
        Prefs(context).restoreSnapshot(map)
        val history = json.optJSONArray("history")
        if (history != null) {
            ScanHistoryStore(context).restoreJson(history.toString())
        }
        return history?.length() ?: 0
    }

    fun encrypt(passphrase: String, plaintext: ByteArray): ByteArray {
        require(passphrase.length >= 6) { "Passphrase must be at least 6 characters" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        return ByteArrayOutputStream().apply {
            write(magic)
            write(salt)
            write(iv)
            write(ciphertext)
        }.toByteArray()
    }

    fun decrypt(passphrase: String, data: ByteArray): String {
        require(data.size > magic.size + SALT_BYTES + IV_BYTES) { "Not an Aegis backup file" }
        require(data.copyOfRange(0, magic.size).contentEquals(magic)) { "Not an Aegis backup file" }
        var offset = magic.size
        val salt = data.copyOfRange(offset, offset + SALT_BYTES).also { offset += SALT_BYTES }
        val iv = data.copyOfRange(offset, offset + IV_BYTES).also { offset += IV_BYTES }
        val ciphertext = data.copyOfRange(offset, data.size)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
