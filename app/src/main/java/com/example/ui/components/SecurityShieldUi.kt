package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.CheckSeverity
import com.example.core.SecurityCheckResult
import com.example.core.SecurityDrillType
import com.example.core.SecurityIncident
import com.example.core.SecurityShieldState

/**
 * Full-screen protective overlay blocking app content whenever an active security
 * alert or safety drill locks the app. Unlocks only after resolving & re-scanning clean.
 */
@Composable
fun SecurityLockOverlay(
    state: SecurityShieldState,
    onResolveAndUnlock: () -> Unit,
    onRescanOnly: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("security_lock_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = if (state.isSimulatedLock) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isSimulatedLock) Icons.Rounded.Lock else Icons.Rounded.GppBad,
                        contentDescription = "App locked for security",
                        tint = if (state.isSimulatedLock) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            StatusPill(
                text = if (state.isSimulatedLock) "SAFETY SIMULATION DRILL" else "APP LOCKED • ACTION REQUIRED",
                containerColor = if (state.isSimulatedLock) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                contentColor = if (state.isSimulatedLock) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(Modifier.height(10.dp))

            Text(
                state.lockReasonTitle.ifBlank { "Security Shield Locked" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                state.lockReasonDetail.ifBlank { "App access is paused to protect your records." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))
            AgriCard {
                Text("Steps to Resolve & Reopen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                state.lockRemediationSteps.forEachIndexed { idx, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Text("${idx + 1}.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(step, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onResolveAndUnlock,
                enabled = !state.isScanning,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("security_resolve_unlock_button")
            ) {
                if (state.isScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Verifying Security…")
                } else {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Resolve Issue, Re-Scan & Unlock")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRescanOnly,
                enabled = !state.isScanning,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("security_rescan_locked_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Re-Scan Device Now")
            }
        }
    }
}

/**
 * Interactive Security Shield audit dashboard displaying real device check results,
 * live monitor settings, attack-response simulation drills, and incident history.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityDashboardSheet(
    state: SecurityShieldState,
    onRunScan: () -> Unit,
    onToggleMonitor: (Boolean) -> Unit,
    onToggleStrictLock: (Boolean) -> Unit,
    onToggleScreenShield: (Boolean) -> Unit,
    onRunDrill: (SecurityDrillType) -> Unit,
    onManualLock: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scoreColor = when {
        state.isLocked || state.score < 55 -> MaterialTheme.colorScheme.error
        state.score < 80 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("security_dashboard_sheet")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = scoreColor)
                        Column {
                            Text("Security Shield & Self-Test", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Live checks • ${state.totalScansRun} scans • Last ${state.lastScanTime}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close security dashboard")
                    }
                }
            }

            // Score Ring + Primary Scan CTA
            item {
                AgriCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                            val track = MaterialTheme.colorScheme.surfaceVariant
                            Canvas(modifier = Modifier.size(82.dp)) {
                                val sw = 12f
                                drawArc(track, 0f, 360f, false, style = Stroke(sw))
                                drawArc(
                                    color = scoreColor,
                                    startAngle = -90f,
                                    sweepAngle = (state.score / 100f) * 360f,
                                    useCenter = false,
                                    style = Stroke(sw, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${state.score}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = scoreColor)
                                Text("/100", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(
                                text = when {
                                    state.isLocked -> "LOCKED"
                                    state.score >= 80 -> "PROTECTED"
                                    else -> "REVIEW ITEMS"
                                },
                                containerColor = scoreColor.copy(alpha = 0.16f),
                                contentColor = scoreColor
                            )
                            Text(
                                if (state.monitorEnabled) "Background checks active every 15s while app is open."
                                else "Periodic checks are paused.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRunScan,
                            enabled = !state.isScanning,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("security_run_scan_button")
                        ) {
                            if (state.isScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Run Scan Now")
                        }
                        OutlinedButton(
                            onClick = { onDismiss(); onManualLock() },
                            modifier = Modifier.testTag("security_manual_lock_button")
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Lock App")
                        }
                    }
                }
            }

            // Protection Controls
            item {
                AgriCard {
                    Text("Active Protection Settings", style = MaterialTheme.typography.titleMedium)
                    SettingSwitchRow(
                        title = "Continuous Monitor (15s)",
                        subtitle = "Runs live safety checks whenever the app is open.",
                        checked = state.monitorEnabled,
                        onCheckedChange = onToggleMonitor
                    )
                    HorizontalDivider()
                    SettingSwitchRow(
                        title = "Auto-Lock on Critical Alert",
                        subtitle = "Locks the workspace immediately on proxy/injection alerts.",
                        checked = state.strictAutoLock,
                        onCheckedChange = onToggleStrictLock
                    )
                    HorizontalDivider()
                    SettingSwitchRow(
                        title = "Block Screenshots & Previews",
                        subtitle = "Hides screen from captures, recents & live screen mirroring.",
                        checked = state.screenShieldEnabled,
                        onCheckedChange = onToggleScreenShield
                    )
                }
            }

            // Real Device Check Results
            item {
                Text("Live Device Checks (${state.checks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(state.checks, key = { it.id }) { chk ->
                SecurityCheckCard(chk)
            }

            // Safe Attack-Response Simulation Drills
            item {
                AgriCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text("Safety Simulation Drills", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Test how the app automatically locks on threats and unlocks only after resolving and re-scanning.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SecurityDrillType.entries.forEach { drill ->
                        OutlinedButton(
                            onClick = { onDismiss(); onRunDrill(drill) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drill_${drill.name.lowercase()}")
                        ) {
                            Text(drill.label)
                        }
                    }
                }
            }

            // Incident Log
            if (state.incidents.isNotEmpty()) {
                item {
                    Text("Recent Security Log", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(state.incidents.take(8), key = { it.id }) { inc ->
                    IncidentRow(inc)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SecurityCheckCard(check: SecurityCheckResult) {
    val (icon, tint) = when (check.severity) {
        CheckSeverity.PASS -> Icons.Rounded.CheckCircle to MaterialTheme.colorScheme.primary
        CheckSeverity.INFO -> Icons.Rounded.Info to MaterialTheme.colorScheme.secondary
        CheckSeverity.WARN -> Icons.Rounded.WarningAmber to MaterialTheme.colorScheme.tertiary
        CheckSeverity.CRITICAL -> Icons.Rounded.GppBad to MaterialTheme.colorScheme.error
    }
    AgriCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = check.severity.name, tint = tint, modifier = Modifier.padding(top = 2.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(check.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(check.severity.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tint)
                }
                Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (check.severity != CheckSeverity.PASS) {
                    Text("Tip: ${check.remediation}", style = MaterialTheme.typography.labelSmall, color = tint)
                }
            }
        }
    }
}

@Composable
private fun IncidentRow(inc: SecurityIncident) {
    val tint = when (inc.severity) {
        CheckSeverity.PASS -> MaterialTheme.colorScheme.primary
        CheckSeverity.INFO -> MaterialTheme.colorScheme.secondary
        CheckSeverity.WARN -> MaterialTheme.colorScheme.tertiary
        CheckSeverity.CRITICAL -> MaterialTheme.colorScheme.error
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(tint, RoundedCornerShape(50))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text("${inc.title} • ${inc.timestamp}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(inc.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (inc.resolved) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = "Resolved", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
        }
    }
}
