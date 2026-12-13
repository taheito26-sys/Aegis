package com.taha.aegis.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ScanRecord(
    val timestamp: Long,
    val score: Int,
    val grade: String,
    val issues: Int,
    val passed: Int,
    val checks: Int,
    val apps: Int
)

/**
 * Scan history is a small JSON list in private SharedPreferences. It never leaves the device
 * unless the user exports an encrypted backup.
 */
class ScanHistoryStore(context: Context) {

    private val prefs = Prefs(context)

    fun load(): List<ScanRecord> {
        val raw = prefs.scanHistoryJson ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        ScanRecord(
                            timestamp = item.optLong("timestamp"),
                            score = item.optInt("score"),
                            grade = item.optString("grade", "—"),
                            issues = item.optInt("issues"),
                            passed = item.optInt("passed"),
                            checks = item.optInt("checks"),
                            apps = item.optInt("apps")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun append(record: ScanRecord): List<ScanRecord> {
        val updated = (load() + record).takeLast(MAX_RECORDS)
        save(updated)
        return updated
    }

    fun clear() {
        prefs.scanHistoryJson = null
    }

    fun exportJson(): String = prefs.scanHistoryJson ?: "[]"

    fun restoreJson(json: String) {
        val valid = runCatching { JSONArray(json).length() }.getOrNull() ?: return
        if (valid >= 0) prefs.scanHistoryJson = json
    }

    private fun save(records: List<ScanRecord>) {
        val array = JSONArray()
        records.forEach { record ->
            array.put(
                JSONObject()
                    .put("timestamp", record.timestamp)
                    .put("score", record.score)
                    .put("grade", record.grade)
                    .put("issues", record.issues)
                    .put("passed", record.passed)
                    .put("checks", record.checks)
                    .put("apps", record.apps)
            )
        }
        prefs.scanHistoryJson = array.toString()
    }

    private companion object {
        const val MAX_RECORDS = 90
    }
}
