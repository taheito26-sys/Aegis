package com.taha.aegis

import com.taha.aegis.data.AppFlag
import com.taha.aegis.data.RiskLevel
import com.taha.aegis.data.RiskScorer
import org.junit.Assert.assertEquals
import org.junit.Test

class RiskScorerTest {

    @Test
    fun `no permissions or flags is low risk`() {
        assertEquals(0, RiskScorer.score(emptyList(), emptyList()))
        assertEquals(RiskLevel.LOW, RiskScorer.level(0))
    }

    @Test
    fun `sms and overlay access reach medium`() {
        val score = RiskScorer.score(
            listOf(
                "android.permission.READ_SMS",
                "android.permission.SYSTEM_ALERT_WINDOW"
            ),
            emptyList()
        )
        assertEquals(37, score)
        assertEquals(RiskLevel.MEDIUM, RiskScorer.level(score))
    }

    @Test
    fun `accessibility plus debug plus outdated is medium`() {
        val score = RiskScorer.score(
            emptyList(),
            listOf(AppFlag.ACCESSIBILITY, AppFlag.DEBUGGABLE, AppFlag.OUTDATED_TARGET)
        )
        assertEquals(50, score)
        assertEquals(RiskLevel.MEDIUM, RiskScorer.level(score))
    }

    @Test
    fun `device admin pushes into high risk`() {
        val score = RiskScorer.score(
            listOf("android.permission.BIND_DEVICE_ADMIN"),
            listOf(AppFlag.ACCESSIBILITY, AppFlag.DEBUGGABLE, AppFlag.OUTDATED_TARGET)
        )
        assertEquals(70, score)
        assertEquals(RiskLevel.HIGH, RiskScorer.level(score))
    }

    @Test
    fun `duplicate permissions are counted once`() {
        val score = RiskScorer.score(
            listOf("android.permission.CAMERA", "android.permission.CAMERA"),
            emptyList()
        )
        assertEquals(6, score)
    }

    @Test
    fun `score is capped at one hundred`() {
        val score = RiskScorer.score(
            listOf(
                "android.permission.READ_SMS",
                "android.permission.SEND_SMS",
                "android.permission.RECEIVE_SMS",
                "android.permission.BIND_ACCESSIBILITY_SERVICE",
                "android.permission.READ_CALL_LOG"
            ),
            listOf(AppFlag.DEVICE_ADMIN, AppFlag.DEBUGGABLE)
        )
        assertEquals(100, score)
        assertEquals(RiskLevel.HIGH, RiskScorer.level(score))
    }

    @Test
    fun `risk level boundaries`() {
        assertEquals(RiskLevel.LOW, RiskScorer.level(24))
        assertEquals(RiskLevel.MEDIUM, RiskScorer.level(25))
        assertEquals(RiskLevel.MEDIUM, RiskScorer.level(54))
        assertEquals(RiskLevel.HIGH, RiskScorer.level(55))
    }
}
