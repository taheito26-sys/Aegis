package com.taha.aegis

import com.taha.aegis.remote.SmsCommand
import com.taha.aegis.remote.SmsCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsCommandParserTest {

    @Test
    fun parsesEverySupportedAction() {
        assertEquals(SmsCommand.Action.LOCK, SmsCommandParser.parse("AEGIS LOCK 1234")?.action)
        assertEquals(SmsCommand.Action.RING, SmsCommandParser.parse("AEGIS RING 1234")?.action)
        assertEquals(SmsCommand.Action.LOCATE, SmsCommandParser.parse("AEGIS LOCATE 1234")?.action)
        assertEquals(SmsCommand.Action.STATUS, SmsCommandParser.parse("AEGIS STATUS 1234")?.action)
    }

    @Test
    fun isCaseInsensitiveAndToleratesWhitespace() {
        val command = SmsCommandParser.parse("  aegis   lock   1234  ")
        assertEquals(SmsCommand.Action.LOCK, command?.action)
        assertEquals("1234", command?.pin)
    }

    @Test
    fun rejectsUnknownAction() {
        assertNull(SmsCommandParser.parse("AEGIS WIPE 1234"))
    }

    @Test
    fun rejectsMissingOrMalformedPin() {
        assertNull(SmsCommandParser.parse("AEGIS LOCK"))
        assertNull(SmsCommandParser.parse("AEGIS LOCK 12"))
        assertNull(SmsCommandParser.parse("AEGIS LOCK abcd"))
    }

    @Test
    fun rejectsUnrelatedMessages() {
        assertNull(SmsCommandParser.parse("Hello, are you there?"))
        assertNull(SmsCommandParser.parse("LOCK 1234"))
    }
}
