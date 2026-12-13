package com.taha.aegis.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taha.aegis.admin.AdminManager
import com.taha.aegis.applock.AppLockService
import com.taha.aegis.data.AppRiskInfo
import com.taha.aegis.data.AppScanner
import com.taha.aegis.data.BatteryInfo
import com.taha.aegis.data.BatteryProvider
import com.taha.aegis.data.NetworkInfoProvider
import com.taha.aegis.data.NetworkStatus
import com.taha.aegis.data.Permissions
import com.taha.aegis.data.PinManager
import com.taha.aegis.data.Prefs
import com.taha.aegis.data.RiskLevel
import com.taha.aegis.data.ScanHistoryStore
import com.taha.aegis.data.ScanRecord
import com.taha.aegis.data.SecurityCheck
import com.taha.aegis.data.SecurityRepository
import com.taha.aegis.data.SecurityScoreCalculator
import com.taha.aegis.data.StorageInfo
import com.taha.aegis.data.StorageProvider
import com.taha.aegis.net.FirewallVpnService
import com.taha.aegis.work.ScanScheduler
import com.taha.aegis.util.toReportDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AegisUiState(
    val loading: Boolean = true,
    val scanning: Boolean = false,
    val checks: List<SecurityCheck> = emptyList(),
    val score: Int = 0,
    val grade: String = "—",
    val apps: List<AppRiskInfo> = emptyList(),
    val network: NetworkStatus = NetworkStatus(),
    val storage: StorageInfo = StorageInfo(),
    val battery: BatteryInfo = BatteryInfo(),
    val lastScanAt: Long = 0L,
    val history: List<ScanRecord> = emptyList(),
    val error: String? = null
) {
    val issueCount: Int get() = SecurityScoreCalculator.issueCount(checks)
    val passedCount: Int get() = SecurityScoreCalculator.passedCount(checks)
    val highRiskApps: Int get() = apps.count { it.riskLevel == RiskLevel.HIGH && !it.isSystem }
    val userApps: Int get() = apps.count { !it.isSystem }
}

data class PublicIpState(
    val loading: Boolean = false,
    val ip: String? = null,
    val failed: Boolean = false
)

class AegisViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application
    private val scanner = AppScanner(context)
    private val networkProvider = NetworkInfoProvider(context)
    private val storageProvider = StorageProvider(context)
    private val batteryProvider = BatteryProvider(context)
    private val securityRepository = SecurityRepository(context)
    private val pinManager = PinManager(context)
    private val prefs = Prefs(context)
    private val historyStore = ScanHistoryStore(context)

    private val _state = MutableStateFlow(
        AegisUiState(lastScanAt = prefs.lastScanAt, history = historyStore.load())
    )
    val state: StateFlow<AegisUiState> = _state.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(prefs.appLockEnabled)
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _lockedApps = MutableStateFlow(prefs.lockedApps)
    val lockedApps: StateFlow<Set<String>> = _lockedApps.asStateFlow()

    private val _hasPin = MutableStateFlow(pinManager.hasPin())
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    private val _publicIp = MutableStateFlow(PublicIpState())
    val publicIp: StateFlow<PublicIpState> = _publicIp.asStateFlow()

    private val _systemVersion = MutableStateFlow(0)
    val systemVersion: StateFlow<Int> = _systemVersion.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.scanning) return
        viewModelScope.launch {
            _state.update { it.copy(scanning = true, loading = false, error = null) }
            try {
                val apps = withContext(Dispatchers.IO) {
                    runCatching { scanner.scan() }
                        .onFailure { Log.w(TAG, "App inventory failed", it) }
                        .getOrDefault(emptyList())
                }
                val network = withContext(Dispatchers.IO) {
                    runCatching { networkProvider.snapshot() }
                        .onFailure { Log.w(TAG, "Network snapshot failed", it) }
                        .getOrDefault(NetworkStatus())
                }
                val storage = withContext(Dispatchers.IO) {
                    runCatching { storageProvider.snapshot() }
                        .onFailure { Log.w(TAG, "Storage snapshot failed", it) }
                        .getOrDefault(StorageInfo())
                }
                val battery = withContext(Dispatchers.IO) {
                    runCatching { batteryProvider.snapshot() }
                        .onFailure { Log.w(TAG, "Battery snapshot failed", it) }
                        .getOrDefault(BatteryInfo())
                }
                val checks = withContext(Dispatchers.IO) {
                    securityRepository.runChecks(apps, network)
                }
                Log.i(TAG, "Scan finished: ${checks.size} checks, ${apps.size} apps, ${network.transport}")
                val score = SecurityScoreCalculator.score(checks)
                val grade = SecurityScoreCalculator.grade(score)
                val issues = SecurityScoreCalculator.issueCount(checks)
                val now = System.currentTimeMillis()
                val shouldRecord = now - prefs.lastScanAt > 10 * 60_000L || score != prefs.lastScore
                prefs.lastScanAt = System.currentTimeMillis()
                prefs.lastScore = score
                prefs.lastGrade = grade
                prefs.lastIssues = issues
                val history = if (shouldRecord) {
                    historyStore.append(
                        ScanRecord(
                            timestamp = prefs.lastScanAt,
                            score = score,
                            grade = grade,
                            issues = issues,
                            passed = SecurityScoreCalculator.passedCount(checks),
                            checks = checks.size,
                            apps = apps.count { !it.isSystem }
                        )
                    )
                } else {
                    _state.value.history
                }
                _state.update {
                    it.copy(
                        scanning = false,
                        checks = checks,
                        score = score,
                        grade = grade,
                        apps = apps,
                        network = network,
                        storage = storage,
                        battery = battery,
                        lastScanAt = prefs.lastScanAt,
                        history = history
                    )
                }
                syncLockState()
            } catch (error: Exception) {
                Log.e(TAG, "Security scan failed", error)
                _state.update {
                    it.copy(
                        scanning = false,
                        error = error.message ?: "Scan failed"
                    )
                }
            }
        }
    }

    fun refreshSystemState() {
        _hasPin.value = pinManager.hasPin()
        _appLockEnabled.value = prefs.appLockEnabled
        _lockedApps.value = prefs.lockedApps
        _systemVersion.update { it + 1 }
    }

    fun setAppLockEnabled(enabled: Boolean): Boolean {
        if (enabled) {
            if (!pinManager.hasPin()) return false
            if (!Permissions.hasUsageAccess(context) || !Permissions.canDrawOverlays(context)) return false
            prefs.appLockEnabled = true
            val started = runCatching { AppLockService.start(context) }.isSuccess
            if (!started) {
                prefs.appLockEnabled = false
                _appLockEnabled.value = false
                return false
            }
        } else {
            prefs.appLockEnabled = false
            AppLockService.stop(context)
        }
        _appLockEnabled.value = enabled
        return true
    }

    fun isAppLocked(packageName: String): Boolean = _lockedApps.value.contains(packageName)

    fun toggleAppLocked(packageName: String, locked: Boolean) {
        val updated = _lockedApps.value.toMutableSet().apply {
            if (locked) add(packageName) else remove(packageName)
        }
        prefs.lockedApps = updated
        _lockedApps.value = updated
    }

    fun setPin(pin: String) {
        pinManager.setPin(pin)
        prefs.appLockEnabled = false
        AppLockService.stop(context)
        _hasPin.value = true
        _appLockEnabled.value = false
    }

    fun verifyPin(pin: String): Boolean = pinManager.verifyPin(pin)

    fun clearPin() {
        pinManager.clearPin()
        AppLockService.stop(context)
        _hasPin.value = false
        _appLockEnabled.value = false
        _lockedApps.value = emptySet()
    }

    fun isAdminActive(): Boolean = AdminManager.isActive(context)

    fun lockNow(): Boolean = AdminManager.lockNow(context)

    fun setBiometricUnlock(enabled: Boolean) {
        prefs.biometricUnlock = enabled
        _systemVersion.update { it + 1 }
    }

    fun biometricUnlockEnabled(): Boolean = prefs.biometricUnlock

    fun setSmsCommandsEnabled(enabled: Boolean) {
        prefs.smsCommandsEnabled = enabled
        _systemVersion.update { it + 1 }
    }

    fun smsCommandsEnabled(): Boolean = prefs.smsCommandsEnabled

    fun setNotificationGuard(enabled: Boolean) {
        prefs.notificationGuard = enabled
        _systemVersion.update { it + 1 }
    }

    fun notificationGuardEnabled(): Boolean = prefs.notificationGuard

    fun setScheduledScans(enabled: Boolean) {
        prefs.scheduledScans = enabled
        if (enabled) ScanScheduler.schedule(context) else ScanScheduler.cancel(context)
        _systemVersion.update { it + 1 }
    }

    fun scheduledScansEnabled(): Boolean = prefs.scheduledScans

    fun setFirewallEnabled(enabled: Boolean) {
        prefs.firewallEnabled = enabled
        if (enabled) FirewallVpnService.start(context) else FirewallVpnService.stop(context)
        _systemVersion.update { it + 1 }
    }

    fun firewallEnabled(): Boolean = prefs.firewallEnabled

    fun firewallBlockedApps(): Set<String> = prefs.firewallBlockedApps

    fun toggleFirewallApp(packageName: String, blocked: Boolean) {
        val updated = prefs.firewallBlockedApps.toMutableSet().apply {
            if (blocked) add(packageName) else remove(packageName)
        }
        prefs.firewallBlockedApps = updated
        if (prefs.firewallEnabled) {
            FirewallVpnService.stop(context)
            if (updated.isNotEmpty()) FirewallVpnService.start(context) else prefs.firewallEnabled = false
        }
        _systemVersion.update { it + 1 }
    }

    fun checkPublicIp() {
        if (_publicIp.value.loading) return
        viewModelScope.launch {
            _publicIp.update { it.copy(loading = true, failed = false) }
            val ip = networkProvider.fetchPublicIp()
            _publicIp.update { PublicIpState(loading = false, ip = ip, failed = ip == null) }
        }
    }

    fun buildReport(): String {
        val snapshot = _state.value
        return buildString {
            appendLine("AEGIS SECURITY REPORT")
            appendLine("Generated ${System.currentTimeMillis().toReportDate()}")
            appendLine()
            appendLine("Security score: ${snapshot.score}/100 (${snapshot.grade})")
            appendLine("Issues to review: ${snapshot.issueCount}")
            appendLine("Apps scanned: ${snapshot.apps.size} · high exposure: ${snapshot.highRiskApps}")
            appendLine()
            appendLine("CHECKS")
            snapshot.checks.forEach { check ->
                appendLine("- [${check.status.name}] ${check.title}: ${check.detail}")
            }
            appendLine()
            appendLine("HIGH-EXPOSURE APPS")
            snapshot.apps.filter { it.riskLevel == RiskLevel.HIGH }.take(15).forEach { app ->
                appendLine("- ${app.label} (${app.packageName}) exposure ${app.riskScore}/100")
            }
            appendLine()
            appendLine("NETWORK")
            appendLine("- ${snapshot.network.transport.name} · VPN ${if (snapshot.network.vpnActive) "on" else "off"}")
            appendLine()
            append("Generated locally by Aegis. No data left this device.")
        }
    }

    private fun syncLockState() {
        _hasPin.value = pinManager.hasPin()
        _appLockEnabled.value = prefs.appLockEnabled
        _lockedApps.value = prefs.lockedApps
    }

    private companion object {
        const val TAG = "Aegis"
    }
}
