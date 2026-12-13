package com.taha.aegis

import com.taha.aegis.data.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `correct pin verifies`() {
        val record = PinHasher.create("4821", iterations = 1_000)
        assertTrue(PinHasher.verify("4821", record))
    }

    @Test
    fun `wrong pin fails`() {
        val record = PinHasher.create("4821", iterations = 1_000)
        assertFalse(PinHasher.verify("1234", record))
    }

    @Test
    fun `same pin gets a fresh salt each time`() {
        val first = PinHasher.create("4821", iterations = 1_000)
        val second = PinHasher.create("4821", iterations = 1_000)
        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
    }

    @Test
    fun `tampered hash does not verify`() {
        val record = PinHasher.create("4821", iterations = 1_000)
        val tampered = record.copy(hashBase64 = record.hashBase64.dropLast(4) + "AAAA")
        assertFalse(PinHasher.verify("4821", tampered))
    }

    @Test
    fun `record keeps iteration count`() {
        val record = PinHasher.create("4821", iterations = 2_000)
        assertEquals(2_000, record.iterations)
        assertTrue(PinHasher.verify("4821", record))
    }
}
