package com.taha.aegis

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DashboardRenderTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun waitForScan() {
        val mainLooper = shadowOf(Looper.getMainLooper())
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithText("SECURITY SCORE")
                .fetchSemanticsNodes().isNotEmpty()
        }
        repeat(600) {
            mainLooper.idle()
            composeRule.mainClock.advanceTimeByFrame()
            val scanning = composeRule.onAllNodesWithText("Scanning")
                .fetchSemanticsNodes().isNotEmpty()
            if (!scanning) return@repeat
            Thread.sleep(50)
        }
        composeRule.waitForIdle()
    }

    private fun capture(name: String) {
        val output = File("build/outputs/screenshots")
        output.mkdirs()
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        File(output, "$name-semantics.txt").writeText(composeRule.onRoot().printToString())
        val view = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(output, "$name.png").outputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    }

    @Test
    fun dashboardLaunchesAndShowsScore() {
        waitForScan()
        capture("dashboard")
    }

    @Test
    fun scanScreenRenders() {
        waitForScan()
        composeRule.onNodeWithText("Scan").performClick()
        capture("scan")
    }

    @Test
    fun lockScreenRenders() {
        waitForScan()
        composeRule.onNodeWithText("Lock").performClick()
        capture("lock")
    }

    @Test
    fun protectionScreenRenders() {
        waitForScan()
        composeRule.onNodeWithText("More").performClick()
        composeRule.onNodeWithText("Protection & automation").performClick()
        capture("protection")
    }

    @Test
    fun firewallScreenRenders() {
        waitForScan()
        composeRule.onNodeWithText("More").performClick()
        composeRule.onNodeWithText("Protection & automation").performClick()
        composeRule.onNodeWithText("Choose blocked apps").performClick()
        capture("firewall")
    }
}
