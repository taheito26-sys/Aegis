package com.taha.aegis.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat

data class CallEntry(
    val number: String,
    val name: String?,
    val type: Int,
    val date: Long,
    val durationSec: Long
) {
    val isMissed: Boolean get() = type == CallLog.Calls.MISSED_TYPE
    val label: String get() = name?.takeIf { it.isNotBlank() } ?: number.ifBlank { "Unknown" }
}

class CallLogRepository(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    fun recent(limit: Int = 150): List<CallEntry> {
        if (!hasPermission()) return emptyList()
        val entries = mutableListOf<CallEntry>()
        runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.CACHED_NAME,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION
                ),
                null,
                null,
                CallLog.Calls.DATE + " DESC"
            )?.use { cursor ->
                while (cursor.moveToNext() && entries.size < limit) {
                    entries.add(
                        CallEntry(
                            number = cursor.getString(0).orEmpty(),
                            name = cursor.getString(1),
                            type = cursor.getInt(2),
                            date = cursor.getLong(3),
                            durationSec = cursor.getLong(4)
                        )
                    )
                }
            }
        }
        return entries
    }
}
