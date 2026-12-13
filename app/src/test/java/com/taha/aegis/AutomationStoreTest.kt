package com.taha.aegis

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.taha.aegis.automation.AutomationStore
import com.taha.aegis.automation.formatCountdown
import com.taha.aegis.automation.formatInterval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AutomationStoreTest {

    private fun store(): AutomationStore {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AutomationStore(context)
        store.save(emptyList())
        store.running = false
        return store
    }

    @Test
    fun addAndLoadRoundTrip() {
        val store = store()
        store.add("com.binance.dev", "Binance", 10)
        val apps = store.load()
        assertEquals(1, apps.size)
        assertEquals("Binance", apps[0].label)
        assertEquals(10, apps[0].intervalMinutes)
        assertTrue(apps[0].enabled)
    }

    @Test
    fun duplicateAddIsIgnored() {
        val store = store()
        store.add("com.binance.dev", "Binance")
        store.add("com.binance.dev", "Binance again")
        assertEquals(1, store.load().size)
    }

    @Test
    fun setIntervalReanchorsNextRun() {
        val store = store()
        store.add("com.binance.dev", "Binance", 10)
        store.setInterval("com.binance.dev", 30)
        val app = store.load().single()
        assertEquals(30, app.intervalMinutes)
        val expected = System.currentTimeMillis() + 30 * 60_000L
        assertTrue(kotlin.math.abs(app.nextAtEpoch - expected) < 5_000L)
    }

    @Test
    fun disableClearsNextRun() {
        val store = store()
        store.add("com.binance.dev", "Binance", 10)
        store.setEnabled("com.binance.dev", false)
        val app = store.load().single()
        assertFalse(app.enabled)
        assertEquals(0L, app.nextAtEpoch)
    }

    @Test
    fun removeDropsEntry() {
        val store = store()
        store.add("com.binance.dev", "Binance")
        store.remove("com.binance.dev")
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun revisionBumpsOnEveryWrite() {
        val store = store()
        val before = store.revision
        store.add("com.binance.dev", "Binance")
        assertTrue(store.revision > before)
    }

    @Test
    fun intervalFormatting() {
        assertEquals("5 min", formatInterval(5))
        assertEquals("1 h", formatInterval(60))
        assertEquals("6 h", formatInterval(360))
        assertEquals("24 h", formatInterval(1440))
        assertEquals("1 h 30 min", formatInterval(90))
    }

    @Test
    fun unlockScreenDefaultsOffAndPersists() {
        val store = store()
        store.unlockScreen = false
        assertFalse(store.snapshot().unlockScreen)
        store.unlockScreen = true
        assertTrue(store.snapshot().unlockScreen)
        assertTrue(AutomationStore(ApplicationProvider.getApplicationContext()).snapshot().unlockScreen)
    }

    @Test
    fun countdownFormatting() {
        val now = 1_000_000L
        assertEquals("not scheduled", formatCountdown(0L, now))
        assertEquals("due now", formatCountdown(now - 1, now))
        assertEquals("in 45s", formatCountdown(now + 45_000, now))
        assertEquals("in 10 min", formatCountdown(now + 10 * 60_000, now))
        assertEquals("in 1 h 5 min", formatCountdown(now + 65 * 60_000, now))
    }
}
