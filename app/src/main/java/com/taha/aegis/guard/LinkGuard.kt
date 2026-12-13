package com.taha.aegis.guard

import java.net.URI

/**
 * Local heuristics for links that arrive in notifications. No URL is ever sent anywhere:
 * the checks are string rules that run on the phone.
 */
object LinkGuard {

    data class Verdict(
        val url: String,
        val score: Int,
        val reasons: List<String>
    ) {
        val suspicious: Boolean get() = score >= 30
    }

    private val shorteners = setOf(
        "bit.ly", "t.co", "tinyurl.com", "goo.gl", "is.gd", "cutt.ly",
        "ow.ly", "shorturl.at", "rb.gy", "rebrand.ly", "tiny.cc"
    )

    private val riskyTlds = setOf(
        "zip", "mov", "top", "xyz", "click", "link", "work", "gq", "tk",
        "ml", "cf", "ga", "rest", "cam", "buzz", "monster", "sbs", "cfd"
    )

    private val baitWords = listOf(
        "login", "signin", "verify", "account", "password", "wallet", "seed",
        "bank", "paypal", "apple-id", "microsoft", "otp", "gift", "prize",
        "unlock", "suspend", "delivery", "customs", "refund"
    )

    fun check(rawUrl: String): Verdict {
        val url = rawUrl.trim().trimEnd('.', ',', ')', ']', '"', '\'')
        val reasons = mutableListOf<String>()
        var score = 0

        val uri = runCatching { URI(url) }.getOrNull()
        if (uri == null || uri.host.isNullOrBlank()) {
            return Verdict(url, 0, emptyList())
        }
        val host = uri.host.lowercase()
        val scheme = uri.scheme?.lowercase().orEmpty()
        val pathAndQuery = (uri.rawPath.orEmpty() + "?" + uri.rawQuery.orEmpty()).lowercase()

        if (scheme == "http") {
            score += 15
            reasons += "Not encrypted (http)"
        }
        if (host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}"""))) {
            score += 25
            reasons += "Uses a raw IP address"
        }
        if (host.contains("xn--")) {
            score += 30
            reasons += "Punycode domain can imitate another script"
        }
        val tld = host.substringAfterLast('.', "")
        if (tld in riskyTlds) {
            score += 15
            reasons += "Risky top-level domain .$tld"
        }
        if (shorteners.any { host == it || host.endsWith(".$it") }) {
            score += 10
            reasons += "Shortened link hides the destination"
        }
        if (host.count { it == '.' } >= 3 || host.length > 40) {
            score += 10
            reasons += "Unusually deep or long domain"
        }
        if (baitWords.any { pathAndQuery.contains(it) }) {
            score += 15
            reasons += "Uses account or payment bait words"
        }
        if (url.substringBefore('?').contains('@')) {
            score += 25
            reasons += "Contains an @ redirect trick"
        }
        if (uri.port > 0 && uri.port !in listOf(80, 443)) {
            score += 10
            reasons += "Non-standard port ${uri.port}"
        }
        if (listOf(".apk", ".exe", ".scr", ".bat").any { pathAndQuery.contains(it) }) {
            score += 30
            reasons += "Links directly to an executable file"
        }

        return Verdict(url, score.coerceAtMost(100), reasons)
    }

    private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    fun findLinks(text: String): List<String> =
        urlRegex.findAll(text).map { it.value }.distinct().take(5).toList()
}
