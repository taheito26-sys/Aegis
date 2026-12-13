package com.taha.aegis.remote

/** Commands arrive as: AEGIS <ACTION> <4-digit PIN>. */
data class SmsCommand(val action: Action, val pin: String) {
    enum class Action { LOCK, RING, LOCATE, STATUS }
}

object SmsCommandParser {

    fun parse(body: String): SmsCommand? {
        val tokens = body.trim().split(Regex("""\s+"""))
        if (tokens.size < 3 || !tokens[0].equals("AEGIS", ignoreCase = true)) return null
        val action = when (tokens[1].uppercase()) {
            "LOCK" -> SmsCommand.Action.LOCK
            "RING" -> SmsCommand.Action.RING
            "LOCATE" -> SmsCommand.Action.LOCATE
            "STATUS" -> SmsCommand.Action.STATUS
            else -> return null
        }
        val pin = tokens[2]
        if (!pin.matches(Regex("""\d{4}"""))) return null
        return SmsCommand(action, pin)
    }
}
