package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.example.core.BilingualStrings
import com.example.data.AgriReferenceData
import com.example.data.DistrictWeather
import com.example.data.NextYearCropRecommendation
import com.example.data.PriceAlert
import com.example.data.SmartAlertItem
import com.example.data.TargetState
import com.example.ui.AiTaskState
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.WeatherUiState
import com.example.ui.components.AgriCard
import com.example.ui.components.CropDistrictSelectorBar
import com.example.ui.components.KpiTile
import com.example.ui.components.ProvenanceNotice
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegativeCrimson
import com.example.ui.theme.PositiveEmerald

@Composable
fun OverviewScreen(
    snapshot: MarketAnalyticsSnapshot,
    weatherState: WeatherUiState,
    marketBriefState: AiTaskState<String>,
    topRecommendation: NextYearCropRecommendation?,
    alerts: List<PriceAlert>,
    smartAlerts: List<SmartAlertItem> = emptyList(),
    strings: BilingualStrings,
    onSelectState: (TargetState) -> Unit,
    onSelectCrop: (com.example.data.CommodityInfo) -> Unit,
    onSelectDistrict: (com.example.data.ApDistrict) -> Unit,
    onSelectMandi: (String) -> Unit,
    onOpenFiveYear: () -> Unit,
    onOpenNextYear: () -> Unit,
    onRefreshWeather: () -> Unit,
    onGenerateBrief: () -> Unit,
    onSpeakText: (String) -> Unit,
    onAddAlert: (String, String, String, Double, String) -> Unit,
    onToggleAlert: (String, Boolean) -> Unit,
    onDeleteAlert: (String) -> Unit
) {
    var showAlertDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial hero banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(168.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_farm_1798045828151),
                    contentDescription = "Aerial view of Andhra Pradesh and Telangana farmland",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x330B2316), Color(0xCC0B2316))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = if (snapshot.userObsCount > 0) "5Y + LIVE USER DATA" else "5Y REF • ${snapshot.state.shortCode}",
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        )
                        Text(
                            snapshot.latestPoint?.date ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (strings.isTelugu) {
                                "${snapshot.crop.teluguName} • ${snapshot.district.teluguName}"
                            } else {
                                "${snapshot.crop.name} • ${snapshot.district.name}"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${snapshot.mandi} • ${if (strings.isTelugu) snapshot.state.teluguName else snapshot.state.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        item {
            CropDistrictSelectorBar(
                selectedState = snapshot.state,
                selectedCrop = snapshot.crop,
                selectedDistrict = snapshot.district,
                selectedMandi = snapshot.mandi,
                isTelugu = strings.isTelugu,
                onSelectState = onSelectState,
                onSelectCrop = onSelectCrop,
                onSelectDistrict = onSelectDistrict,
                onSelectMandi = onSelectMandi
            )
        }

        item {
            ProvenanceNotice(
                text = strings.provenanceBanner,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // 2x2 Executive KPI Grid
        item {
            val modal = snapshot.latestPoint?.modalPrice ?: 0.0
            val delta = snapshot.dailyChangePct
            val deltaPos = delta >= 0.0
            val endPred = snapshot.forecast.points.lastOrNull()?.predicted ?: modal
            val arr = snapshot.latestPoint?.arrivalsTonnes ?: 0.0
            val topDist = snapshot.districtComparison.firstOrNull()

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = strings.pick("Modal Price", "మోడల్ ధర"),
                        value = "₹${"%.0f".format(modal)}",
                        subtitle = "${if (deltaPos) "+" else ""}${"%.1f".format(delta)}% vs prev day",
                        icon = if (deltaPos) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                        accent = if (deltaPos) PositiveEmerald else NegativeCrimson,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = strings.pick("${snapshot.forecast.horizonDays}D Forecast", "${snapshot.forecast.horizonDays} రోజుల అంచనా"),
                        value = "₹${"%.0f".format(endPred)}",
                        subtitle = "${snapshot.forecast.trendDirection} (${"%+.1f".format(snapshot.forecast.expectedChangePct)}%)",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = strings.pick("Supply Arrivals", "మార్కెట్ ఆగమనాలు"),
                        value = "${"%.0f".format(arr)} t",
                        subtitle = "Index ${"%.2f".format(snapshot.supplyDemand.supplyIndex)} • ${snapshot.supplyDemand.signalTitle}",
                        icon = Icons.Rounded.Grain,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = strings.pick("Highest ${snapshot.state.shortCode} Yard", "అత్యధిక జిల్లా ధర"),
                        value = "₹${"%.0f".format(topDist?.second ?: 0.0)}",
                        subtitle = topDist?.first ?: "",
                        icon = Icons.Rounded.Speed,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
                snapshot.mspComparison?.let { msp ->
                    Surface(
                        color = if (msp.isBelowMsp) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (msp.isBelowMsp) {
                                "⚠ Below indicative MSP (₹${"%.0f".format(msp.entry.mspPerQuintal)}/q) by ₹${"%.0f".format(-msp.diffPerQuintal)}/q — check govt procurement."
                            } else {
                                "✓ Above indicative MSP (₹${"%.0f".format(msp.entry.mspPerQuintal)}/q) by +₹${"%.0f".format(msp.diffPerQuintal)}/q."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // 5-Year Intelligence & Top Next-Year Crop Highlight
        item {
            val fy = snapshot.fiveYear
            AgriCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            strings.pick("5-Year & Next-Year Outlook", "5 ఏళ్ల & వచ్చే ఏడాది అంచనా"),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    StatusPill(
                        text = "${fy.totalDaysCount}d",
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                }
                Text(
                    "CAGR ${"%+.1f".format(fy.cagrPct)}%  •  Best selling month: ${AgriReferenceData.monthShort(fy.bestSellingMonth)}  •  Y5 sMAPE ${"%.1f".format(fy.backtestSmapePct)}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (topRecommendation != null) {
                    Text(
                        strings.pick(
                            "Top Next-Year Crop in ${snapshot.district.name}: ${topRecommendation.crop.name} (Score ${"%.0f".format(topRecommendation.suitabilityScore)}/100, Proj ₹${"%.0f".format(topRecommendation.projectedNextYearAvg)}/q)",
                            "${snapshot.district.teluguName}లో వచ్చే ఏడాది ఉత్తమ పంట: ${topRecommendation.crop.teluguName} (స్కోర్ ${"%.0f".format(topRecommendation.suitabilityScore)}/100)"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onOpenFiveYear,
                        modifier = Modifier.testTag("overview_open_5y_button")
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pick("5Y Daily", "5Y రోజువారీ"))
                    }
                    Button(
                        onClick = onOpenNextYear,
                        modifier = Modifier.testTag("overview_open_next_year_button")
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pick("Next-Year Picks", "పంట సిఫార్సు"))
                    }
                }
            }
        }

        // Supply-Demand Signal Card
        item {
            val sd = snapshot.supplyDemand
            val pillBg = when (sd.quadrant) {
                "OVERSUPPLY", "WEAK_DEMAND" -> MaterialTheme.colorScheme.tertiaryContainer
                "TIGHT_SUPPLY", "STRONG_DEMAND" -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
            val pillFg = when (sd.quadrant) {
                "OVERSUPPLY", "WEAK_DEMAND" -> MaterialTheme.colorScheme.onTertiaryContainer
                "TIGHT_SUPPLY", "STRONG_DEMAND" -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSecondaryContainer
            }
            AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.pick("Supply–Demand Signal", "సరఫరా–డిమాండ్ సూచన"), style = MaterialTheme.typography.titleMedium)
                    StatusPill(sd.signalTitle, pillBg, pillFg)
                }
                Text(sd.signalDetail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("7d Avg Arrivals: ${"%.1f".format(sd.recentArrivalsAvg)} t", style = MaterialTheme.typography.labelSmall)
                    Text("Baseline: ${"%.1f".format(sd.baselineArrivalsAvg)} t", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Live Open-Meteo Weather Card
        item {
            WeatherCard(
                districtName = snapshot.district.name,
                weatherState = weatherState,
                strings = strings,
                onRefresh = onRefreshWeather,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Gemini Executive AI Market Brief
        item {
            AgriCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.pick("Gemini Market Brief", "Gemini మార్కెట్ సారాంశం"), style = MaterialTheme.typography.titleMedium)
                    }
                    if (marketBriefState is AiTaskState.Success) {
                        IconButton(onClick = { onSpeakText(marketBriefState.data) }) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Read brief aloud")
                        }
                    }
                }

                when (marketBriefState) {
                    AiTaskState.Idle -> {
                        Text(
                            strings.pick(
                                "Synthesize live Open-Meteo weather, supply index, volatility & forecast into an executive brief.",
                                "వాతావరణం, సరఫరా సూచిక, ధర హెచ్చుతగ్గులు & అంచనాలను AI సారాంశంగా పొందండి."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onGenerateBrief,
                            modifier = Modifier.testTag("generate_market_brief_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.pick("Generate AI Brief", "AI సారాంశం రూపొందించు"))
                        }
                    }
                    AiTaskState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(strings.pick("Synthesizing with Gemini…", "Gemini తో విశ్లేషిస్తోంది…"), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is AiTaskState.Streaming -> {
                        Text(marketBriefState.text, style = MaterialTheme.typography.bodyMedium)
                    }
                    is AiTaskState.Success -> {
                        Text(marketBriefState.data, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = onGenerateBrief) {
                            Text(strings.pick("Regenerate brief", "మళ్ళీ రూపొందించు"))
                        }
                    }
                    is AiTaskState.Error -> {
                        Text(marketBriefState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onGenerateBrief) { Text("Retry") }
                    }
                }
            }
        }

        // Price Shock Anomalies + Custom Alerts
        item {
            AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(strings.pick("Alerts & Anomalies", "అలర్ట్‌లు & అసాధారణ ధరలు"), style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(
                        onClick = { showAlertDialog = true },
                        modifier = Modifier.testTag("add_alert_button")
                    ) {
                        Icon(Icons.Rounded.AddAlert, contentDescription = "Add price alert")
                    }
                }

                if (smartAlerts.isNotEmpty()) {
                    smartAlerts.forEach { sa ->
                        Surface(
                            color = if (sa.isUrgent) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(sa.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(sa.category, style = MaterialTheme.typography.labelSmall)
                                }
                                Text(sa.detail, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (snapshot.anomalies.isEmpty() && smartAlerts.isEmpty()) {
                    Text(
                        strings.pick("No statistical price shocks detected in the current window.", "ప్రస్తుత విండోలో అసాధారణ ధర మార్పులు లేవు."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    snapshot.anomalies.take(3).forEach { an ->
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${an.date} • ₹${"%.0f".format(an.price)}/q", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(an.severity, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                }
                                Text(an.reason, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (alerts.isNotEmpty()) {
                    Text(strings.pick("Your Custom Watch Alerts", "మీ ధర అలర్ట్‌లు"), style = MaterialTheme.typography.labelLarge)
                    alerts.forEach { al ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${al.crop} (${al.district})", style = MaterialTheme.typography.titleSmall)
                                Text("${al.condition} ₹${"%.0f".format(al.thresholdPrice)}/q", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = al.active, onCheckedChange = { onToggleAlert(al.id, it) })
                            IconButton(onClick = { onDeleteAlert(al.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete alert", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAlertDialog) {
        var thresholdText by remember { mutableStateOf("%.0f".format((snapshot.latestPoint?.modalPrice ?: 2000.0) * 1.1)) }
        var isAbove by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAlertDialog = false },
            title = { Text("Add Price Watch Alert") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${snapshot.crop.name} • ${snapshot.district.name}", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { isAbove = true }) { Text(if (isAbove) "✓ Above" else "Above") }
                        FilledTonalButton(onClick = { isAbove = false }) { Text(if (!isAbove) "✓ Below" else "Below") }
                    }
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("Threshold (₹ / quintal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = thresholdText.toDoubleOrNull()
                    if (v != null && v > 0) {
                        onAddAlert(snapshot.crop.name, snapshot.district.name, if (isAbove) "ABOVE" else "BELOW", v, "")
                        showAlertDialog = false
                    }
                }) { Text("Save Alert") }
            },
            dismissButton = {
                TextButton(onClick = { showAlertDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun WeatherCard(
    districtName: String,
    weatherState: WeatherUiState,
    strings: BilingualStrings,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    AgriCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Column {
                    Text(strings.pick("Live Weather • $districtName", "లైవ్ వాతావరణం • $districtName"), style = MaterialTheme.typography.titleMedium)
                    Text("Open-Meteo Forecast API", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onRefresh, modifier = Modifier.testTag("refresh_weather_button")) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh weather")
            }
        }

        when (weatherState) {
            WeatherUiState.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Fetching Open-Meteo data…", style = MaterialTheme.typography.bodySmall)
                }
            }
            is WeatherUiState.Error -> {
                Text(weatherState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            is WeatherUiState.Success -> WeatherDetails(weatherState.weather)
        }
    }
}

@Composable
private fun WeatherDetails(w: DistrictWeather) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${"%.1f".format(w.tempC)}°C", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("${w.humidityPct}% RH", style = MaterialTheme.typography.labelMedium)
                }
                Text("Rain ${"%.1f".format(w.precipitationMm)} mm  •  ${"%.0f".format(w.windKmh)} km/h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (w.dailyForecast.isNotEmpty()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(w.dailyForecast) { d ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(d.date.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${"%.0f".format(d.tempMaxC)}°/${"%.0f".format(d.tempMinC)}°", style = MaterialTheme.typography.labelMedium)
                        Text("${"%.1f".format(d.rainMm)}mm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
