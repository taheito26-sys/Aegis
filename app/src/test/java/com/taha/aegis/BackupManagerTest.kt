package com.taha.aegis

import com.taha.aegis.data.BackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    @Test
    fun roundTripReturnsOriginalJson() {
        val payload = """{"version":1,"settings":{"appLockEnabled":true}}"""
        val encrypted = BackupManager.encrypt("correct horse", payload.toByteArray())
        assertTrue(encrypted.size > 34)
        assertEquals(payload, BackupManager.decrypt("correct horse", encrypted))
    }

    @Test
    fun wrongPassphraseFails() {
        val encrypted = BackupManager.encrypt("correct horse", "secret".toByteArray())
        val failure = runCatching { BackupManager.decrypt("wrong horse", encrypted) }
        assertTrue(failure.isFailure)
    }

    @Test
    fun ciphertextDiffersEachTime() {
        val first = BackupManager.encrypt("same phrase", "data".toByteArray())
        val second = BackupManager.encrypt("same phrase", "data".toByteArray())
        assertNotEquals(first.toList(), second.toList())
    }

    @Test
    fun shortPassphraseIsRejected() {
        val failure = runCatching { BackupManager.encrypt("123", "data".toByteArray()) }
        assertTrue(failure.isFailure)
    }

    @Test
    fun nonAegisFileIsRejected() {
        val failure = runCatching {
            BackupManager.decrypt("long enough", ByteArray(64) { 7 })
        }
        assertTrue(failure.isFailure)
    }
}
