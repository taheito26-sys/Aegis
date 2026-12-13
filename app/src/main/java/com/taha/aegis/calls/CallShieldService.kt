package com.taha.aegis.calls

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.content.ContextCompat
import com.taha.aegis.data.Prefs

/**
 * Screens incoming calls and rejects them when they match the user's rules.
 * Requires the CALL_SCREENING role (granted in the Call shield screen).
 */
class CallShieldService : CallScreeningService() {

    override fun onScreenCall(details: Call.Details) {
        if (details.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(details, CallResponse.Builder().build())
            return
        }
        val number = details.handle?.schemeSpecificPart
        val prefs = Prefs(this)
        val rules = CallRules.from(prefs)
        val verdict = rules.evaluate(number, isContact(number))
        val response = CallResponse.Builder()
        if (verdict.block) {
            response
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(false)
            prefs.addBlockedCall(number, verdict.reason.orEmpty())
        }
        respondToCall(details, response.build())
    }

    private fun isContact(number: String?): Boolean {
        if (number.isNullOrBlank()) return false
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
    }
}
