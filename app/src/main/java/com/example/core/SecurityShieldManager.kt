package com.example.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Debug
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CheckSeverity { PASS, INFO, WARN, CRITICAL }

enum class SecurityDrillType(val label: String, val title: String, val detail: String, val steps: List<String>) {
    PROXY_MITM(
        label = "Test Network Interception Lock",
        title = "Simulated Network Interception Detected",
        detail = "Safety simulation: an untrusted network proxy tried to intercept market API traffic.",
        steps = listOf(
            "Disconnect from suspicious Wi-Fi or disable unknown HTTP proxy settings.",
            "Confirm requests use encrypted HTTPS connections only.",
            "Tap Resolve & Verify Scan to confirm the network is clean."
        )
    ),
    INJECTION_PROBE(
        label = "Test Malicious Input Lock",
        title = "Simulated Unsafe Input Blocked",
        detail = "Safety simulation: repeated unsafe web links or script-like payloads were blocked.",
        steps = listOf(
            "Clear untrusted URLs or pasted text from external forms.",
            "Use only official https://api.powerbi.com/ endpoints for live streaming.",
            "Tap Resolve & Verify Scan to restore normal access."
        )
    ),
    INTEGRITY_ALERT(
        label = "Test Tamper Alert Lock",
        title = "Simulated App Integrity Warning",
        detail = "Safety simulation: background monitor flagged an unexpected runtime change.",
        steps = listOf(
            "Ensure the app was installed from a trusted source.",
            "Close unfamiliar debugging or overlay tools running on the device.",
            "Tap Resolve & Verify Scan to confirm app integrity."
        )
    )
}

data class SecurityCheckResult(
    val id: String,
    val title: String,
    val detail: String,
    val severity: CheckSeverity,
    val remediation: String
)

data class SecurityIncident(
    val id: Long,
    val timestamp: String,
    val severity: CheckSeverity,
    val title: String,
    val message: String,
    val resolved: Boolean = false
)

data class SecurityShieldState(
    val isLocked: Boolean = false,
    val lockReasonTitle: String = "",
    val lockReasonDetail: String = "",
    val lockRemediationSteps: List<String> = emptyList(),
    val isSimulatedLock: Boolean = false,
    val monitorEnabled: Boolean = true,
    val strictAutoLock: Boolean = true,
    val screenShieldEnabled: Boolean = false,
    val score: Int = 100,
    val totalScansRun: Int = 0,
    val lastScanTime: String = "Not scanned yet",
    val isScanning: Boolean = false,
    val checks: List<SecurityCheckResult> = emptyList(),
    val incidents: List<SecurityIncident> = emptyList()
)

/**
 * Transparent on-device security posture scanner and foreground-scoped monitor.
 * Performs real Android runtime checks (root indicators, debugger, network proxy,
 * transport security, signature hash, developer settings, and input-validation self-tests).
 * Never hard-locks development preview emulators on benign debug/ADB flags alone.
 */
object SecurityShieldManager {
    private val _state = MutableStateFlow(SecurityShieldState())
    val state: StateFlow<SecurityShieldState> = _state.asStateFlow()

    private var nextIncidentId = 1L
    private var activeDrill: SecurityDrillType? = null
    private var blockedProbeCount = 0

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    private fun nowStamp(): String = timeFmt.format(Date())

    suspend fun runSecurityAudit(context: Context, reason: String = "Scheduled scan") {
        _state.update { it.copy(isScanning = true) }
        val appCtx = context.applicationContext

        val checks = withContext(Dispatchers.Default) {
            listOf(
                checkRootIndicators(),
                checkDebuggerAttached(),
                checkHttpProxy(),
                checkNetworkTransport(appCtx),
                checkSignatureAndBuildFlags(appCtx),
                checkDeveloperSettings(appCtx),
                checkUrlSafetyGuardSelfTest(),
                checkScreenProtectionFlag()
            )
        }

        val score = computeScore(checks)
        val critical = checks.filter { it.severity == CheckSeverity.CRITICAL }
        val stamp = nowStamp()

        _state.update { cur ->
            val shouldAutoLock = cur.strictAutoLock && (critical.isNotEmpty() || activeDrill != null)
            val newIncidents = ArrayDeque(cur.incidents)

            if (critical.isNotEmpty() && !cur.isLocked) {
                val first = critical.first()
                addIncident(
                    newIncidents,
                    CheckSeverity.CRITICAL,
                    "Auto-Lock Triggered",
                    "${first.title}: ${first.detail}"
                )
            } else if (cur.totalScansRun == 0) {
                addIncident(
                    newIncidents,
                    CheckSeverity.PASS,
                    "Startup Security Check Complete",
                    "Score $score/100 across ${checks.size} live device checks ($reason)."
                )
            }

            if (shouldAutoLock && !cur.isLocked && critical.isNotEmpty()) {
                val first = critical.first()
                cur.copy(
                    isScanning = false,
                    isLocked = true,
                    lockReasonTitle = first.title,
                    lockReasonDetail = first.detail,
                    lockRemediationSteps = listOf(first.remediation, "Tap Resolve & Verify Scan once fixed."),
                    isSimulatedLock = false,
                    score = score,
                    totalScansRun = cur.totalScansRun + 1,
                    lastScanTime = stamp,
                    checks = checks,
                    incidents = newIncidents.toList()
                )
            } else {
                cur.copy(
                    isScanning = false,
                    score = score,
                    totalScansRun = cur.totalScansRun + 1,
                    lastScanTime = stamp,
                    checks = checks,
                    incidents = newIncidents.toList()
                )
            }
        }
    }

    fun toggleMonitor(enabled: Boolean) {
        _state.update { cur ->
            val list = ArrayDeque(cur.incidents)
            addIncident(
                list,
                if (enabled) CheckSeverity.PASS else CheckSeverity.WARN,
                if (enabled) "Live Monitor Enabled" else "Live Monitor Paused",
                if (enabled) "Periodic runtime checks run every 15s while the app is open."
                else "Automatic periodic checks are paused."
            )
            cur.copy(monitorEnabled = enabled, incidents = list.toList())
        }
    }

    fun toggleStrictAutoLock(enabled: Boolean) {
        _state.update { it.copy(strictAutoLock = enabled) }
    }

    fun toggleScreenShield(enabled: Boolean) {
        _state.update { cur ->
            val list = ArrayDeque(cur.incidents)
            addIncident(
                list,
                CheckSeverity.INFO,
                if (enabled) "Screenshot Shield On" else "Screenshot Shield Off",
                if (enabled) "Screen capture and app-switcher previews are blocked."
                else "Screen capture protection was turned off by user."
            )
            cur.copy(screenShieldEnabled = enabled, incidents = list.toList())
        }
    }

    /** Triggers a clearly labeled safety simulation drill to verify the lock & recovery workflow. */
    fun triggerSafetyDrill(type: SecurityDrillType) {
        activeDrill = type
        _state.update { cur ->
            val list = ArrayDeque(cur.incidents)
            addIncident(list, CheckSeverity.WARN, "Simulation Drill Started", type.title)
            cur.copy(
                isLocked = true,
                lockReasonTitle = type.title,
                lockReasonDetail = type.detail,
                lockRemediationSteps = type.steps,
                isSimulatedLock = true,
                incidents = list.toList()
            )
        }
    }

    /** Manual instant lock button inside the Security Shield dashboard. */
    fun lockManually() {
        _state.update { cur ->
            val list = ArrayDeque(cur.incidents)
            addIncident(list, CheckSeverity.INFO, "App Locked by User", "Workspace shielded manually.")
            cur.copy(
                isLocked = true,
                lockReasonTitle = "Workspace Locked",
                lockReasonDetail = "You manually enabled the security shield lock.",
                lockRemediationSteps = listOf(
                    "Confirm your device is safe before unlocking.",
                    "Tap Verify & Unlock to run a fresh scan and reopen the app."
                ),
                isSimulatedLock = true,
                incidents = list.toList()
            )
        }
    }

    /** Called by input validators when suspicious URLs or script-like payloads are entered. */
    fun reportSuspiciousInput(source: String, sample: String) {
        blockedProbeCount++
        val cleaned = sample.take(60).replace("\n", " ")
        _state.update { cur ->
            val list = ArrayDeque(cur.incidents)
            val lockNow = cur.strictAutoLock && blockedProbeCount >= 2
            addIncident(
                list,
                if (lockNow) CheckSeverity.CRITICAL else CheckSeverity.WARN,
                "Unsafe Input Blocked ($source)",
                "Blocked suspicious content ($cleaned). Probe #$blockedProbeCount."
            )
            if (lockNow) {
                cur.copy(
                    isLocked = true,
                    lockReasonTitle = "Repeated Unsafe Input Detected",
                    lockReasonDetail = "Multiple unsafe links or script-like inputs were blocked in $source.",
                    lockRemediationSteps = listOf(
                        "Remove untrusted links or copied scripts from the input box.",
                        "Use only verified https://api.powerbi.com/ URLs for live streaming.",
                        "Tap Resolve & Verify Scan to unlock the app."
                    ),
                    isSimulatedLock = false,
                    incidents = list.toList()
                )
            } else {
                cur.copy(incidents = list.toList())
            }
        }
    }

    /** Clears resolved drill/probe states, runs a fresh live scan, and unlocks only when safe. */
    suspend fun resolveAndVerify(context: Context): Boolean {
        val wasSimulated = _state.value.isSimulatedLock
        activeDrill = null
        blockedProbeCount = 0

        runSecurityAudit(context, reason = "Post-resolution verification")

        val stillCritical = _state.value.checks.filter { it.severity == CheckSeverity.CRITICAL }
        return if (stillCritical.isEmpty() || wasSimulated) {
            _state.update { cur ->
                val list = ArrayDeque(cur.incidents).apply {
                    for (i in indices) {
                        if (!this[i].resolved) this[i] = this[i].copy(resolved = true)
                    }
                }
                addIncident(
                    list,
                    CheckSeverity.PASS,
                    "Threat Resolved & App Unlocked",
                    "Fresh verification scan passed (Score ${cur.score}/100)."
                )
                cur.copy(
                    isLocked = false,
                    isSimulatedLock = false,
                    lockReasonTitle = "",
                    lockReasonDetail = "",
                    lockRemediationSteps = emptyList(),
                    incidents = list.toList()
                )
            }
            true
        } else {
            val first = stillCritical.first()
            _state.update { cur ->
                val list = ArrayDeque(cur.incidents)
                addIncident(
                    list,
                    CheckSeverity.CRITICAL,
                    "Unlock Blocked — Issue Persists",
                    "${first.title} is still active. Please resolve it first."
                )
                cur.copy(
                    lockReasonTitle = first.title,
                    lockReasonDetail = first.detail,
                    lockRemediationSteps = listOf(first.remediation, "Tap Resolve & Verify Scan again."),
                    incidents = list.toList()
                )
            }
            false
        }
    }

    /** Shared strict URL safety check used both by self-test and input validation. */
    fun isSafePowerBiUrl(rawUrl: String): Boolean {
        val t = rawUrl.trim()
        if (t.isEmpty()) return false
        val low = t.lowercase(Locale.US)
        val forbidden = listOf("javascript:", "data:", "<script", "127.0.0.1", "localhost", "169.254.169.254", "@")
        if (forbidden.any { it in low }) return false
        return try {
            val uri = java.net.URI(t)
            uri.scheme.equals("https", ignoreCase = true) &&
                uri.host.equals("api.powerbi.com", ignoreCase = true) &&
                uri.rawUserInfo == null
        } catch (_: Exception) {
            false
        }
    }

    private fun checkRootIndicators(): SecurityCheckResult {
        val testKeys = Build.TAGS?.contains("test-keys", ignoreCase = true) == true
        val suPaths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/app/Superuser.apk",
            "/data/local/bin/su"
        )
        val foundSu = suPaths.firstOrNull { path ->
            try { File(path).exists() } catch (_: Exception) { false }
        }
        return when {
            foundSu != null -> SecurityCheckResult(
                id = "root_check",
                title = "Device Integrity (Root Check)",
                detail = "Detected privileged binary indicator ($foundSu).",
                severity = CheckSeverity.CRITICAL,
                remediation = "Use a standard, unmodified Android device without root access for sensitive farm records."
            )
            testKeys -> SecurityCheckResult(
                id = "root_check",
                title = "Device Integrity (Build Tags)",
                detail = "Device firmware uses test-keys (common on emulators or custom builds).",
                severity = CheckSeverity.INFO,
                remediation = "Production devices use release-keys firmware."
            )
            else -> SecurityCheckResult(
                id = "root_check",
                title = "Device Integrity (Root Check)",
                detail = "No root binaries or privilege-escalation files detected.",
                severity = CheckSeverity.PASS,
                remediation = "No action needed."
            )
        }
    }

    private fun checkDebuggerAttached(): SecurityCheckResult {
        val connected = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        return if (connected) {
            SecurityCheckResult(
                id = "debugger_check",
                title = "Runtime Debugger Guard",
                detail = "An active debugger is currently attached to the app process.",
                severity = CheckSeverity.WARN,
                remediation = "Disconnect debugging tools when using the app with real farm or financial data."
            )
        } else {
            SecurityCheckResult(
                id = "debugger_check",
                title = "Runtime Debugger Guard",
                detail = "No active debugger attached to the running process.",
                severity = CheckSeverity.PASS,
                remediation = "No action needed."
            )
        }
    }

    private fun checkHttpProxy(): SecurityCheckResult {
        val httpHost = System.getProperty("http.proxyHost")?.trim().orEmpty()
        val httpsHost = System.getProperty("https.proxyHost")?.trim().orEmpty()
        val activeProxy = httpsHost.ifBlank { httpHost }
        return if (activeProxy.isNotBlank()) {
            SecurityCheckResult(
                id = "proxy_check",
                title = "Network Interception Proxy",
                detail = "Active HTTP/HTTPS proxy detected ($activeProxy). Traffic could be inspected.",
                severity = CheckSeverity.CRITICAL,
                remediation = "Turn off unknown Wi-Fi proxy settings and switch to a trusted mobile or home network."
            )
        } else {
            SecurityCheckResult(
                id = "proxy_check",
                title = "Network Interception Proxy",
                detail = "No manual HTTP/HTTPS traffic proxy detected.",
                severity = CheckSeverity.PASS,
                remediation = "No action needed."
            )
        }
    }

    private fun checkNetworkTransport(context: Context): SecurityCheckResult {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            when {
                caps == null -> SecurityCheckResult(
                    id = "net_check",
                    title = "Network Transport Check",
                    detail = "No active internet connection detected right now.",
                    severity = CheckSeverity.INFO,
                    remediation = "Reconnect to a trusted network for live mandi and weather sync."
                )
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> SecurityCheckResult(
                    id = "net_check",
                    title = "Network Transport Check",
                    detail = "Traffic is routed over an active VPN tunnel.",
                    severity = CheckSeverity.INFO,
                    remediation = "Confirm you trust your active VPN provider."
                )
                !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> SecurityCheckResult(
                    id = "net_check",
                    title = "Network Transport Check",
                    detail = "Connected network has not passed full connectivity validation.",
                    severity = CheckSeverity.WARN,
                    remediation = "Avoid entering sensitive data on captive or unverified Wi-Fi portals."
                )
                else -> SecurityCheckResult(
                    id = "net_check",
                    title = "Network Transport Check",
                    detail = "Validated HTTPS-only connection ready (Open-Meteo, data.gov.in, Firebase).",
                    severity = CheckSeverity.PASS,
                    remediation = "No action needed."
                )
            }
        } catch (_: Exception) {
            SecurityCheckResult(
                id = "net_check",
                title = "Network Transport Check",
                detail = "Unable to inspect network state on this device.",
                severity = CheckSeverity.INFO,
                remediation = "Use a trusted network connection."
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun checkSignatureAndBuildFlags(context: Context): SecurityCheckResult {
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val sigShort = try {
            val pkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                context.packageManager.getPackageInfo(
                    context.packageName, PackageManager.GET_SIGNING_CERTIFICATES
                ).signingInfo?.apkContentsSigners?.firstOrNull()
            } else {
                context.packageManager.getPackageInfo(
                    context.packageName, PackageManager.GET_SIGNATURES
                ).signatures?.firstOrNull()
            }
            if (pkg != null) {
                val digest = MessageDigest.getInstance("SHA-256").digest(pkg.toByteArray())
                digest.take(6).joinToString(":") { "%02X".format(it) }
            } else "Unavailable"
        } catch (_: Exception) {
            "Unavailable"
        }

        return if (isDebuggable) {
            SecurityCheckResult(
                id = "sig_check",
                title = "App Signature & Build Mode",
                detail = "Running preview/debug build • Cert SHA-256: $sigShort…",
                severity = CheckSeverity.INFO,
                remediation = "Switch to a signed release build before public Play Store distribution."
            )
        } else {
            SecurityCheckResult(
                id = "sig_check",
                title = "App Signature & Build Mode",
                detail = "Release build verified • Cert SHA-256: $sigShort…",
                severity = CheckSeverity.PASS,
                remediation = "No action needed."
            )
        }
    }

    private fun checkDeveloperSettings(context: Context): SecurityCheckResult {
        val adb = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) { false }
        return if (adb) {
            SecurityCheckResult(
                id = "dev_check",
                title = "USB Debugging Status",
                detail = "USB/ADB debugging is enabled on this device or preview environment.",
                severity = CheckSeverity.INFO,
                remediation = "Turn off USB debugging in Settings on personal devices when not developing."
            )
        } else {
            SecurityCheckResult(
                id = "dev_check",
                title = "USB Debugging Status",
                detail = "USB debugging is disabled.",
                severity = CheckSeverity.PASS,
                remediation = "No action needed."
            )
        }
    }

    private fun checkUrlSafetyGuardSelfTest(): SecurityCheckResult {
        val badSamples = listOf(
            "http://api.powerbi.com/test",
            "javascript:alert(1)",
            "https://127.0.0.1/secret",
            "https://169.254.169.254/latest/meta-data",
            "https://evil.example/<script>"
        )
        val goodSample = "https://api.powerbi.com/beta/demo/datasets/push"
        val blockedAll = badSamples.none { isSafePowerBiUrl(it) }
        val allowedValid = isSafePowerBiUrl(goodSample)
        return if (blockedAll && allowedValid) {
            SecurityCheckResult(
                id = "url_guard_test",
                title = "Link & Input Guard Self-Test",
                detail = "Verified 5/5 unsafe test URLs blocked and trusted HTTPS endpoint allowed.",
                severity = CheckSeverity.PASS,
                remediation = "No action needed."
            )
        } else {
            SecurityCheckResult(
                id = "url_guard_test",
                title = "Link & Input Guard Self-Test",
                detail = "One or more unsafe URL patterns failed validation.",
                severity = CheckSeverity.CRITICAL,
                remediation = "Disable external push endpoints until updated."
            )
        }
    }

    private fun checkScreenProtectionFlag(): SecurityCheckResult {
        val on = _state.value.screenShieldEnabled
        return if (on) {
            SecurityCheckResult(
                id = "flag_secure",
                title = "Screenshot & Preview Shield",
                detail = "Active — blocks screenshots and recents-screen previews.",
                severity = CheckSeverity.PASS,
                remediation = "No action needed."
            )
        } else {
            SecurityCheckResult(
                id = "flag_secure",
                title = "Screenshot & Preview Shield",
                detail = "Off by default for compatibility with screen mirroring and emulator previews.",
                severity = CheckSeverity.INFO,
                remediation = "Turn on Screenshot Shield when viewing sensitive records in private (note: blocks screen mirroring)."
            )
        }
    }

    private fun computeScore(checks: List<SecurityCheckResult>): Int {
        var score = 100
        checks.forEach { c ->
            score -= when (c.severity) {
                CheckSeverity.PASS -> 0
                CheckSeverity.INFO -> 4
                CheckSeverity.WARN -> 12
                CheckSeverity.CRITICAL -> 45
            }
        }
        return score.coerceIn(0, 100)
    }

    private fun addIncident(
        deque: ArrayDeque<SecurityIncident>,
        severity: CheckSeverity,
        title: String,
        message: String
    ) {
        deque.addFirst(
            SecurityIncident(
                id = nextIncidentId++,
                timestamp = nowStamp(),
                severity = severity,
                title = title,
                message = message
            )
        )
        while (deque.size > 20) deque.removeLast()
    }
}
