package com.taha.aegis.data

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Turns individual check results into a 0-100 device score. Warnings earn half
 * credit. A missing screen lock or a rooted device caps the score so the app
 * never reports "safe" in those situations.
 */
object SecurityScoreCalculator {

    fun score(checks: List<SecurityCheck>): Int {
        val scored = checks.filter { it.weight > 0 && it.status != CheckStatus.INFO }
        if (scored.isEmpty()) return 100

        val totalWeight = scored.sumOf { it.weight }
        val earned = scored.sumOf { check ->
            check.weight * when (check.status) {
                CheckStatus.PASS -> 1.0
                CheckStatus.WARN -> 0.5
                else -> 0.0
            }
        }
        var result = ((earned / totalWeight) * 100).roundToInt()

        if (scored.any { it.id == "screen_lock" && it.status == CheckStatus.FAIL }) {
            result = min(result, 55)
        }
        if (scored.any { it.id == "root" && it.status == CheckStatus.FAIL }) {
            result = min(result, 60)
        }
        return result.coerceIn(0, 100)
    }

    fun grade(score: Int): String = when {
        score >= 95 -> "A+"
        score >= 85 -> "A"
        score >= 75 -> "B"
        score >= 65 -> "C"
        score >= 50 -> "D"
        else -> "E"
    }

    fun issueCount(checks: List<SecurityCheck>): Int =
        checks.count { it.status == CheckStatus.FAIL || it.status == CheckStatus.WARN }

    fun passedCount(checks: List<SecurityCheck>): Int =
        checks.count { it.status == CheckStatus.PASS }
}
