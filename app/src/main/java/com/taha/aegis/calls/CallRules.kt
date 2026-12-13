package com.taha.aegis.calls

import com.taha.aegis.data.Prefs

/** Result of applying the call-shield rules to one incoming call. */
data class CallVerdict(val block: Boolean, val reason: String? = null)

/**
 * Pure rule engine behind [CallShieldService]; kept free of Android types so it
 * can be unit-tested.
 */
class CallRules(
    private val enabled: Boolean,
    private val blockHidden: Boolean,
    private val blockNonContacts: Boolean,
    private val blacklist: Set<String>
) {

    fun evaluate(rawNumber: String?, isContact: Boolean): CallVerdict {
        if (!enabled) return CallVerdict(false)
        val digits = normalize(rawNumber)
        if (isHidden(rawNumber)) {
            return if (blockHidden) CallVerdict(true, "Hidden number") else CallVerdict(false)
        }
        if (blacklist.any { matches(it, digits) }) {
            return CallVerdict(true, "Blocked number")
        }
        if (!isContact && blockNonContacts) {
            return CallVerdict(true, "Not in contacts")
        }
        return CallVerdict(false)
    }

    companion object {
        fun from(prefs: Prefs) = CallRules(
            enabled = prefs.callShieldEnabled,
            blockHidden = prefs.blockHiddenCalls,
            blockNonContacts = prefs.blockNonContacts,
            blacklist = prefs.callBlacklist
        )

        /** Digits only, last 12 kept so country codes do not break matching. */
        fun normalize(raw: String?): String = raw.orEmpty().filter { it.isDigit() }.takeLast(12)

        fun isHidden(raw: String?): Boolean {
            val text = raw?.trim()?.lowercase().orEmpty()
            return text.isEmpty() || text == "-1" || text == "anonymous" ||
                text == "private" || text == "unknown" || text == "restricted" ||
                text == "unavailable"
        }

        /** True when [rule] and [digits] refer to the same number (suffix match >= 7 digits). */
        fun matches(rule: String, digits: String): Boolean {
            val normalized = normalize(rule)
            if (normalized.isEmpty()) return false
            if (digits.isEmpty()) return false
            if (normalized == digits) return true
            return (normalized.length >= 7 && digits.endsWith(normalized)) ||
                (digits.length >= 7 && normalized.endsWith(digits))
        }
    }
}
