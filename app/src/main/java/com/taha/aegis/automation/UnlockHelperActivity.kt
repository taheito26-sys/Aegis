package com.taha.aegis.automation

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.util.Log

/**
 * Transparent activity that wakes the device, asks the system to dismiss the
 * keyguard, then opens the scheduled app.
 *
 * What Android allows a normal app to do:
 *  - No secure lock (swipe only): the keyguard is dismissed without user input.
 *  - Secure lock (PIN/pattern/password/biometric): the system shows the lock
 *    screen; the user has to authenticate. A third-party app cannot type the
 *    PIN or dismiss a secure keyguard, by design.
 *
 * The target app is opened in both cases, so a cancelled unlock falls back to
 * the normal "opens behind the keyguard" behaviour.
 */
class UnlockHelperActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val target = intent.getStringExtra(EXTRA_PACKAGE)
        if (target.isNullOrBlank()) {
            finish()
            return
        }
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard == null || !keyguard.isKeyguardLocked) {
            openTarget(target)
            return
        }
        Log.d(TAG, "keyguard locked secure=${keyguard.isDeviceSecure}, requesting dismiss")
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                Log.d(TAG, "keyguard dismissed")
                openTarget(target)
            }

            override fun onDismissCancelled() {
                Log.d(TAG, "dismiss cancelled, opening behind keyguard")
                openTarget(target)
            }

            override fun onDismissError() {
                Log.d(TAG, "dismiss error, opening behind keyguard")
                openTarget(target)
            }
        })
    }

    private fun openTarget(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(launch) }
                .onFailure { Log.w(TAG, "target launch failed", it) }
        }
        finish()
    }

    companion object {
        private const val TAG = "AegisKeepOnline"
        const val EXTRA_PACKAGE = "com.taha.aegis.automation.EXTRA_PACKAGE"
    }
}
