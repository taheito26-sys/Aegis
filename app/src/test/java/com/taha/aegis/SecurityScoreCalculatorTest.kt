package com.taha.aegis

import com.taha.aegis.data.CheckStatus
import com.taha.aegis.data.SecurityCheck
import com.taha.aegis.data.SecurityScoreCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityScoreCalculatorTest {

    private fun check(
        id: String,
        status: CheckStatus,
        weight: Int
    ) = SecurityCheck(
        id = id,
        title = id,
        description = "",
        detail = "",
        status = status,
        weight = weight
    )

    @Test
    fun `all checks passing is a perfect score`() {
        val checks = listOf(
            check("screen_lock", CheckStatus.PASS, 20),
            check("root", CheckStatus.PASS, 15)
        )
        assertEquals(100, SecurityScoreCalculator.score(checks))
        assertEquals("A+", SecurityScoreCalculator.grade(100))
    }

    @Test
    fun `missing screen lock caps the score`() {
        val checks = listOf(
            check("screen_lock", CheckStatus.FAIL, 20),
            check("patch", CheckStatus.PASS, 80)
        )
        val score = SecurityScoreCalculator.score(checks)
        assertTrue(score <= 55)
    }

    @Test
    fun `rooted device caps the score`() {
        val checks = listOf(
            check("root", CheckStatus.FAIL, 15),
            check("patch", CheckStatus.PASS, 85)
        )
        val score = SecurityScoreCalculator.score(checks)
        assertTrue(score <= 60)
    }

    @Test
    fun `warnings earn half credit`() {
        val checks = listOf(
            check("a", CheckStatus.PASS, 20),
            check("b", CheckStatus.WARN, 20)
        )
        assertEquals(75, SecurityScoreCalculator.score(checks))
    }

    @Test
    fun `info checks are excluded from scoring`() {
        val checks = listOf(
            check("vpn", CheckStatus.INFO, 100),
            check("screen_lock", CheckStatus.PASS, 10)
        )
        assertEquals(100, SecurityScoreCalculator.score(checks))
    }

    @Test
    fun `empty list is perfect`() {
        assertEquals(100, SecurityScoreCalculator.score(emptyList()))
    }

    @Test
    fun `issue count includes warnings and failures`() {
        val checks = listOf(
            check("a", CheckStatus.PASS, 1),
            check("b", CheckStatus.WARN, 1),
            check("c", CheckStatus.FAIL, 1),
            check("d", CheckStatus.INFO, 1)
        )
        assertEquals(2, SecurityScoreCalculator.issueCount(checks))
        assertEquals(1, SecurityScoreCalculator.passedCount(checks))
    }

    @Test
    fun `grades map to score ranges`() {
        assertEquals("A", SecurityScoreCalculator.grade(85))
        assertEquals("B", SecurityScoreCalculator.grade(75))
        assertEquals("C", SecurityScoreCalculator.grade(65))
        assertEquals("D", SecurityScoreCalculator.grade(50))
        assertEquals("E", SecurityScoreCalculator.grade(49))
    }
}
