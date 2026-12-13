package com.taha.aegis.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.taha.aegis.data.AppScanner
import com.taha.aegis.data.NetworkInfoProvider
import com.taha.aegis.data.NetworkStatus
import com.taha.aegis.data.Notifications
import com.taha.aegis.data.Prefs
import com.taha.aegis.data.ScanHistoryStore
import com.taha.aegis.data.ScanRecord
import com.taha.aegis.data.SecurityRepository
import com.taha.aegis.data.SecurityScoreCalculator
import java.util.concurrent.TimeUnit

class ScanWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = Prefs(context)
        val apps = runCatching { AppScanner(context).scan() }.getOrDefault(emptyList())
        val network = runCatching { NetworkInfoProvider(context).snapshot() }.getOrDefault(NetworkStatus())
        val checks = SecurityRepository(context).runChecks(apps, network)
        val score = SecurityScoreCalculator.score(checks)
        val grade = SecurityScoreCalculator.grade(score)
        val issues = SecurityScoreCalculator.issueCount(checks)
        val passed = SecurityScoreCalculator.passedCount(checks)
        val previous = prefs.lastScore

        prefs.lastScore = score
        prefs.lastGrade = grade
        prefs.lastIssues = issues
        prefs.lastScanAt = System.currentTimeMillis()
        ScanHistoryStore(context).append(
            ScanRecord(
                timestamp = prefs.lastScanAt,
                score = score,
                grade = grade,
                issues = issues,
                passed = passed,
                checks = checks.size,
                apps = apps.count { !it.isSystem }
            )
        )

        if (issues > 0 && (previous == 0 || score < previous)) {
            Notifications.post(
                context = context,
                channel = Notifications.CHANNEL_ALERTS,
                id = 1001,
                title = "Aegis daily scan: $score/100 ($grade)",
                text = "$issues item(s) need attention.",
                bigText = "Security score $score/100 (grade $grade). " +
                    "$issues of ${checks.size} checks need attention. " +
                    "Open Aegis to see what changed."
            )
        }
        return Result.success()
    }
}

object ScanScheduler {

    private const val WORK_NAME = "aegis_daily_scan"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<ScanWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
