package com.taha.aegis

import com.taha.aegis.calls.CallRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRulesTest {

    private fun rules(
        enabled: Boolean = true,
        hidden: Boolean = true,
        nonContacts: Boolean = false,
        blacklist: Set<String> = emptySet()
    ) = CallRules(enabled, hidden, nonContacts, blacklist)

    @Test
    fun `disabled shield allows everything`() {
        assertFalse(rules(enabled = false).evaluate("+97455512345", isContact = false).block)
    }

    @Test
    fun `hidden numbers are blocked when enabled`() {
        assertTrue(rules().evaluate(null, isContact = false).block)
        assertTrue(rules().evaluate("anonymous", isContact = false).block)
        assertFalse(rules(hidden = false).evaluate(null, isContact = false).block)
    }

    @Test
    fun `blacklist matches with and without country code`() {
        val verdict = rules(blacklist = setOf("55512345")).evaluate("+974 5551 2345", isContact = true)
        assertTrue(verdict.block)
        assertEquals("Blocked number", verdict.reason)
    }

    @Test
    fun `non contacts are only blocked when the option is on`() {
        assertFalse(rules().evaluate("+97455512345", isContact = false).block)
        assertTrue(rules(nonContacts = true).evaluate("+97455512345", isContact = false).block)
        assertFalse(rules(nonContacts = true).evaluate("+97455512345", isContact = true).block)
    }

    @Test
    fun `normalize keeps the last twelve digits`() {
        assertEquals("97455512345", CallRules.normalize("+974 5551 2345"))
        assertEquals("123456789012", CallRules.normalize("00123456789012"))
    }
}
