package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AgriReferenceData
import com.example.data.ApDistrict
import com.example.data.CommodityInfo
import com.example.data.CsvExportScope
import com.example.data.CsvExporter
import com.example.data.MarketObservation
import com.example.data.NextYearCropRecommendation
import com.example.data.TargetState
import com.example.ui.AgmarknetUiState
import com.example.ui.ArchiveWeatherUiState
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.ArrivalsBarChart
import com.example.ui.components.CropDistrictSelectorBar
import com.example.ui.components.DistrictComparisonChart
import com.example.ui.components.ForecastBandChart
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.data.BestMandiOption
import com.example.data.DataQualityReport
import com.example.data.DataSourceType
import com.example.data.ShareFormatter
import com.example.ui.components.DistrictMapNode
import com.example.ui.components.MarketMapCard
import com.example.ui.theme.NegativeCrimson
import com.example.ui.theme.PositiveEmerald
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun MarketScreen(
    snapshot: MarketAnalyticsSnapshot,
    horizonDays: Int,
    seasonFilter: String,
    archiveWeatherState: ArchiveWeatherUiState,
    agmarknetState: AgmarknetUiState = AgmarknetUiState.MissingKey,
    exportingCsv: Boolean = false,
    importingCsv: Boolean = false,
    importedCsvTotalRows: Int = 0,
    bestMandis: List<BestMandiOption> = emptyList(),
    mandiQtyQuintals: Double = 20.0,
    mandiTransportRate: Double = 0.55,
    mandiBothStates: Boolean = true,
    nextYearRecs: List<NextYearCropRecommendation>,
    userObservations: List<MarketObservation>,
    strings: BilingualStrings,
    initialMode: Int = 0,
    onSelectState: (TargetState) -> Unit,
    onSelectCrop: (CommodityInfo) -> Unit,
    onSelectDistrict: (ApDistrict) -> Unit,
    onSelectMandi: (String) -> Unit,
    onSelectHorizon: (Int) -> Unit,
    onSelectSeason: (String) -> Unit,
    onRefreshArchiveWeather: () -> Unit,
    onRefreshAgmarknet: () -> Unit = {},
    onUpdateMandiRankParams: (Double, Double, Boolean) -> Unit = { _, _, _ -> },
    onAskGeminiAboutCrop: (NextYearCropRecommendation) -> Unit,
    onExportCsv: (Uri, CsvExportScope) -> Unit = { _, _ -> },
    onImportCsv: (Uri) -> Unit = {},
    onClearImportedCsv: () -> Unit = {},
    dataQualityReport: DataQualityReport? = null,
    isolationAnomalyCount: Int = 0,
    onImportXlsx: (Uri) -> Unit = {},
    onExportXlsx: (Uri) -> Unit = {},
    onExportPdf: (Uri) -> Unit = {},
    onLogObservation: (String, String, String, String, Double, Double, Double, Double, String) -> Unit,
    onDeleteObservation: (String) -> Unit
) {
    val context = LocalContext.current
    var mode by rememberSaveable(initialMode) { mutableIntStateOf(initialMode) }
    var showLogDialog by remember { mutableStateOf(false) }
    var showCsvDialog by remember { mutableStateOf(false) }
    var pendingCsvScope by remember { mutableStateOf(CsvExportScope.SELECTED_PAIR) }

    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportCsv(uri, pendingCsvScope)
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportCsv(uri)
        }
    }

    val xlsxImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportXlsx(uri)
    }

    val xlsxExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) onExportXlsx(uri)
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) onExportPdf(uri)
    }

    // 5-year daily ledger filters
    var selectedYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedMonth by rememberSaveable { mutableStateOf<Int?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "market_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = strings.pick("Mandi & 5-Year AI", "మండీ & 5 ఏళ్ల విశ్లేషణ"),
                    subtitle = strings.pick(
                        "AP & Telangana • All 14 commodities & mandis",
                        "ఆంధ్రప్రదేశ్ & తెలంగాణ • 14 పంటలు & మండీలు"
                    )
                )
                Button(
                    onClick = { showLogDialog = true },
                    modifier = Modifier.testTag("log_mandi_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.pick("Log", "నమోదు"))
                }
            }
        }

        item(key = "market_selector") {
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

        item(key = "market_mode_tabs") {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                SegmentedButton(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 3),
                    icon = { Icon(Icons.Rounded.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("market_tab_forecast")
                ) {
                    Text(strings.pick("Forecast", "అంచనా"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 3),
                    icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("market_tab_5y_daily")
                ) {
                    Text(strings.pick("5Y Daily", "5Y రోజువారీ"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = mode == 2,
                    onClick = { mode = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 3),
                    icon = { Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("market_tab_next_year")
                ) {
                    Text(strings.pick("Next Year", "వచ్చే ఏడాది"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        when (mode) {
            1 -> fiveYearDailyItems(
                snapshot = snapshot,
                archiveWeatherState = archiveWeatherState,
                exportingCsv = exportingCsv,
                importingCsv = importingCsv,
                importedCsvTotalRows = importedCsvTotalRows,
                selectedYear = selectedYear,
                selectedMonth = selectedMonth,
                searchQuery = searchQuery,
                strings = strings,
                onSelectYear = { selectedYear = it },
                onSelectMonth = { selectedMonth = it },
                onSearchChange = { searchQuery = it },
                onRefreshArchiveWeather = onRefreshArchiveWeather,
                onRequestExportCsv = { showCsvDialog = true },
                onRequestImportCsv = {
                    csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain"))
                },
                onClearImportedCsv = onClearImportedCsv
            )

            2 -> nextYearCropItems(
                snapshot = snapshot,
                recommendations = nextYearRecs,
                seasonFilter = seasonFilter,
                strings = strings,
                onSelectSeason = onSelectSeason,
                onSelectCrop = {
                    onSelectCrop(it)
                    mode = 1
                },
                onAskGeminiAboutCrop = onAskGeminiAboutCrop
            )

            else -> {
                // Live AGMARKNET (data.gov.in) sync banner
                item(key = "fc_agmarknet_sync") {
                    AgriCard(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (agmarknetState is AgmarknetUiState.Loading) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        strings.pick("Live AGMARKNET Feed", "లైవ్ AGMARKNET ధరలు"),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                val msg = when (agmarknetState) {
                                    AgmarknetUiState.MissingKey -> "Add DATA_GOV_API_KEY in AI Studio Secrets to sync official daily mandi prices."
                                    AgmarknetUiState.Idle -> "Tap refresh to fetch live ${snapshot.state.displayName} mandi prices from data.gov.in."
                                    AgmarknetUiState.Loading -> "Fetching official ${snapshot.state.displayName} mandi prices…"
                                    is AgmarknetUiState.Success -> "Synced ${agmarknetState.recordsCount} live rows (${snapshot.liveAgmarknetCount} matched ${snapshot.crop.name})."
                                    is AgmarknetUiState.Error -> agmarknetState.message
                                }
                                Text(
                                    msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onRefreshAgmarknet,
                                modifier = Modifier.testTag("refresh_agmarknet_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh live AGMARKNET prices")
                            }
                        }
                    }
                }

                // Forecast chart card
                item(key = "fc_band") {
                    AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(strings.pick("Price Trajectory & Band", "ధర గ్రాఫ్ & అంచనా పరిధి"), style = MaterialTheme.typography.titleMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        val body = ShareFormatter.forecastSummaryText(
                                            state = snapshot.state,
                                            district = snapshot.district,
                                            mandi = snapshot.mandi,
                                            crop = snapshot.crop,
                                            latestPrice = snapshot.latestPoint?.modalPrice ?: 0.0,
                                            horizonDays = horizonDays,
                                            trend = snapshot.forecast.trendDirection,
                                            endPred = snapshot.forecast.points.lastOrNull()?.predicted ?: 0.0,
                                            expectedChangePct = snapshot.forecast.expectedChangePct,
                                            mspComparison = snapshot.mspComparison
                                        )
                                        ShareFormatter.launchShareSheet(context, "Share Crop Forecast", body)
                                    },
                                    modifier = Modifier.testTag("share_forecast_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share forecast on WhatsApp")
                                }
                                StatusPill(
                                    text = snapshot.forecast.trendDirection,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(7, 15, 30).forEach { h ->
                                FilterChip(
                                    selected = horizonDays == h,
                                    onClick = { onSelectHorizon(h) },
                                    label = { Text(if (h == 30) "30D (Exp)" else "${h}D") }
                                )
                            }
                        }

                        ForecastBandChart(
                            history = snapshot.series,
                            forecast = snapshot.forecast.points
                        )

                        Text(
                            snapshot.forecast.methodologyNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Feature 2: MSP Comparison & Below-MSP Warning Card
                snapshot.mspComparison?.let { msp ->
                    item(key = "fc_msp_card") {
                        AgriCard(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            containerColor = if (msp.isBelowMsp) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.pick("MSP Comparison", "కనీస మద్దతు ధర (MSP)"), style = MaterialTheme.typography.titleMedium)
                                StatusPill(
                                    text = if (msp.isBelowMsp) "BELOW MSP" else "ABOVE MSP",
                                    containerColor = if (msp.isBelowMsp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    contentColor = if (msp.isBelowMsp) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Indicative MSP: ₹${"%.0f".format(msp.entry.mspPerQuintal)}/q", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${if (msp.diffPerQuintal >= 0) "+" else ""}₹${"%.0f".format(msp.diffPerQuintal)}/q (${"%+.1f".format(msp.diffPct)}%)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (msp.isBelowMsp) NegativeCrimson else PositiveEmerald
                                )
                            }
                            Text(
                                "${msp.entry.seasonLabel} • ${msp.entry.sourceNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Feature 3: Transport-Adjusted Best Mandi to Sell Ranker
                if (bestMandis.isNotEmpty()) {
                    item(key = "fc_best_mandi") {
                        var qtyText by remember(mandiQtyQuintals) { mutableStateOf("%.0f".format(mandiQtyQuintals)) }
                        var rateText by remember(mandiTransportRate) { mutableStateOf("%.2f".format(mandiTransportRate)) }
                        AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(strings.pick("Best Mandi (After Transport)", "రవాణా తర్వాత ఉత్తమ మండీ"), style = MaterialTheme.typography.titleMedium)
                                }
                                FilterChip(
                                    selected = mandiBothStates,
                                    onClick = { onUpdateMandiRankParams(mandiQtyQuintals, mandiTransportRate, !mandiBothStates) },
                                    label = { Text(if (mandiBothStates) "AP+TG" else snapshot.state.shortCode) }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = qtyText,
                                    onValueChange = { qtyText = it },
                                    label = { Text("Lot Qty (q)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = rateText,
                                    onValueChange = { rateText = it },
                                    label = { Text("₹/km/q") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedButton(onClick = {
                                    onUpdateMandiRankParams(
                                        qtyText.toDoubleOrNull() ?: mandiQtyQuintals,
                                        rateText.toDoubleOrNull() ?: mandiTransportRate,
                                        mandiBothStates
                                    )
                                }) {
                                    Text("Rank")
                                }
                            }
                            HorizontalDivider()
                            bestMandis.take(5).forEachIndexed { idx, opt ->
                                Surface(
                                    color = if (idx == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "#${idx + 1} ${opt.mandiName} (${opt.state.shortCode})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "${"%.0f".format(opt.distanceKm)} km • Gross ₹${"%.0f".format(opt.modalPrice)}/q • Trans ₹${"%.0f".format(opt.transportCostTotal)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("₹${"%.0f".format(opt.netPerQuintal)}/q", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text("Net ₹${"%.0f".format(opt.netProceedsTotal)}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Model benchmarking table
                item(key = "fc_benchmarks") {
                    AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(strings.pick("Walk-Forward Model Benchmark", "మోడల్ మూల్యాంకనం (Walk-Forward)"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Evaluated on time-ordered holdout window without future leakage. Never fabricated accuracy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("Model", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.5f))
                            Text("MAE", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.75f))
                            Text("RMSE", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.75f))
                            Text("sMAPE", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.75f))
                        }
                        snapshot.forecast.benchmarks.forEach { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.5f)) {
                                    Text(bm.modelName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        bm.intervalCoveragePct?.let { "${bm.role} • Cov ${"%.0f".format(it)}%" } ?: bm.role,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("₹${"%.0f".format(bm.mae)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.75f))
                                Text("₹${"%.0f".format(bm.rmse)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.75f))
                                Text("${"%.1f".format(bm.smapePct)}%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.75f))
                            }
                        }
                    }
                }

                // 14-day arrivals chart
                item(key = "fc_arrivals") {
                    AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.pick("Market Arrivals (14D Tonnes)", "మార్కెట్ ఆగమనాలు (14 రోజులు)"), style = MaterialTheme.typography.titleMedium)
                            val arrLabel = if (snapshot.supplyDemand.quadrant == "UNAVAILABLE") {
                                "Arrival data unavailable"
                            } else {
                                "Avg ${"%.0f".format(snapshot.supplyDemand.recentArrivalsAvg)} t"
                            }
                            Text(arrLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (snapshot.supplyDemand.quadrant == "UNAVAILABLE") {
                            Text(
                                "Recent official records omit arrival tonnage; app does not substitute artificial volumes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            ArrivalsBarChart(series = snapshot.series)
                        }
                    }
                }

                // Dataset Quality & Provenance + Excel / PDF export actions
                item(key = "fc_data_quality") {
                    val qr = dataQualityReport
                    AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                strings.pick("Data Quality & Reports", "డేటా నాణ్యత & నివేదికలు"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            StatusPill(
                                text = snapshot.latestPoint?.sourceType?.label ?: "Synthetic Demo",
                                containerColor = if (snapshot.latestPoint?.sourceType?.isOfficial == true)
                                    MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = if (snapshot.latestPoint?.sourceType?.isOfficial == true)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (qr != null) {
                            Text(
                                "${qr.officialObservations} official • ${qr.syntheticObservations} synthetic demo • ${qr.missingArrivalsCount} missing arrivals • ${qr.duplicateKeyCount} dupes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Span: ${qr.earliestDate} → ${qr.latestDate} • ${qr.freshnessLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Isolation Forest outliers (1Y): $isolationAnomalyCount • 5Y official verified: ${if (qr.hasFiveYearOfficialHistory) "YES" else "NO (demo fills gaps)"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    xlsxImportLauncher.launch(
                                        arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("import_xlsx_button")
                            ) {
                                Text("Import .XLSX", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    xlsxExportLauncher.launch("AgriMarket_${snapshot.crop.name.replace(" ", "_")}.xlsx")
                                },
                                modifier = Modifier.weight(1f).testTag("export_xlsx_button")
                            ) {
                                Text("Export .XLSX", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    pdfExportLauncher.launch("AgriMarket_${snapshot.crop.name.replace(" ", "_")}_Report.pdf")
                                },
                                modifier = Modifier.weight(1f).testTag("export_pdf_button")
                            ) {
                                Text("PDF Brief", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // Interactive AP & Telangana Geographic Mandi Map
                item(key = "fc_geo_map") {
                    val mapNodes = remember(snapshot.crop.name, snapshot.district.name, bestMandis, snapshot.latestPoint) {
                        val bestByDist = bestMandis.associateBy { it.district.name }
                        AgriReferenceData.districts.map { dist ->
                            val bm = bestByDist[dist.name]
                            val isActive = dist.name == snapshot.district.name
                            val modal = if (isActive) snapshot.latestPoint?.modalPrice ?: dist.latitude
                            else bm?.modalPrice ?: snapshot.crop.baseModalPrice * (0.91 + ((dist.name.hashCode() and 0xFF) % 19) / 100.0)
                            val srcType = if (isActive) snapshot.latestPoint?.sourceType ?: DataSourceType.SYNTHETIC_DEMO
                            else DataSourceType.SYNTHETIC_DEMO
                            val arrAvail = if (isActive) snapshot.latestPoint?.arrivalsAvailable ?: false else false
                            val arrVal = if (isActive) snapshot.latestPoint?.arrivalsTonnes ?: 0.0 else 0.0
                            DistrictMapNode(dist, modal, srcType, arrAvail, arrVal)
                        }
                    }
                    MarketMapCard(
                        nodes = mapNodes,
                        selectedDistrictName = snapshot.district.name,
                        cropName = snapshot.crop.name,
                        onSelectDistrict = { dist ->
                            onSelectState(dist.state)
                            onSelectDistrict(dist)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // District comparison for active state (12 AP or 10 Telangana)
                item(key = "fc_district_comp") {
                    AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            strings.pick(
                                "${snapshot.state.displayName} District Price Comparison (${snapshot.districtComparison.size} Districts)",
                                "${snapshot.state.teluguName} జిల్లా ధరల పోలిక"
                            ),
                            style = MaterialTheme.typography.titleMedium
                        )
                        DistrictComparisonChart(
                            items = snapshot.districtComparison,
                            selectedDistrict = snapshot.district.name
                        )
                    }
                }

                // User-entered official mandi observations
                item(key = "fc_user_obs") {
                    AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(strings.pick("Your Logged Mandi Observations", "మీరు నమోదు చేసిన మండీ ధరలు"), style = MaterialTheme.typography.titleMedium)
                        if (userObservations.isEmpty()) {
                            Text(
                                strings.pick(
                                    "No manual mandi entries yet. Tap Log to record official AGMARKNET prices into your cloud 5-year history.",
                                    "ఇంకా మాన్యువల్ ధరలు నమోదు కాలేదు. అధికారిక ధరలను సేవ్ చేయడానికి నమోదు నొక్కండి."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            userObservations.sortedByDescending { it.observationDate }.forEach { obs ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${obs.crop} • ${obs.market} (${obs.observationDate})", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Modal ₹${"%.0f".format(obs.modalPrice)}/q • Range ₹${"%.0f".format(obs.minPrice)}–${"%.0f".format(obs.maxPrice)} • ${"%.1f".format(obs.arrivalsTonnes)} t",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteObservation(obs.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete observation", modifier = Modifier.size(20.dp))
                                    }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogDialog) {
        var modalStr by remember { mutableStateOf("%.0f".format(snapshot.latestPoint?.modalPrice ?: 2200.0)) }
        var minStr by remember { mutableStateOf("%.0f".format((snapshot.latestPoint?.modalPrice ?: 2200.0) * 0.9)) }
        var maxStr by remember { mutableStateOf("%.0f".format((snapshot.latestPoint?.modalPrice ?: 2200.0) * 1.1)) }
        var arrStr by remember { mutableStateOf("45") }
        var dateStr by remember { mutableStateOf(AgriReferenceData.todayIso()) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            title = { Text("Log Mandi Observation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${snapshot.crop.name} • ${snapshot.mandi} (${snapshot.state.shortCode})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = dateStr, onValueChange = { dateStr = it }, label = { Text("Date (yyyy-MM-dd)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = minStr, onValueChange = { minStr = it }, label = { Text("Min ₹/q") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = maxStr, onValueChange = { maxStr = it }, label = { Text("Max ₹/q") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = modalStr, onValueChange = { modalStr = it }, label = { Text("Modal ₹/q") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = arrStr, onValueChange = { arrStr = it }, label = { Text("Arrivals (t)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Source / Lot Note") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minP = minStr.toDoubleOrNull() ?: 0.0
                    val maxP = maxStr.toDoubleOrNull() ?: minP
                    val modP = modalStr.toDoubleOrNull() ?: 0.0
                    val arr = arrStr.toDoubleOrNull() ?: 0.0
                    if (modP > 0 && maxP >= minP && dateStr.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                        onLogObservation(
                            snapshot.crop.name, snapshot.district.name, snapshot.mandi,
                            dateStr, minP, maxP, modP, arr, notes
                        )
                        showLogDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showLogDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCsvDialog) {
        AlertDialog(
            onDismissRequest = { showCsvDialog = false },
            title = { Text(strings.pick("Export 2021–2026 Daily CSV", "2021–2026 రోజువారీ CSV డౌన్‌లోడ్")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Columns: date, year, month, day, state, district, mandi, commodity, category, min/max/modal ₹/q, arrivals, rainfall, temp, price_source, weather_source.\n\nNote: Prices use REFERENCE_5Y_SERIES merged with your Firestore entries (not official AGMARKNET CSVs). Weather uses Open-Meteo Archive where loaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CsvExportScope.entries.forEach { scope ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pendingCsvScope = scope }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = pendingCsvScope == scope,
                                onClick = { pendingCsvScope = scope }
                            )
                            Column(modifier = Modifier.padding(start = 6.dp)) {
                                Text(scope.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    scope.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCsvDialog = false
                        val filename = CsvExporter.suggestedFileName(
                            scope = pendingCsvScope,
                            state = snapshot.state,
                            district = snapshot.district,
                            mandi = snapshot.mandi,
                            crop = snapshot.crop
                        )
                        csvCreateLauncher.launch(filename)
                    },
                    modifier = Modifier.testTag("confirm_export_csv_button")
                ) {
                    Text(strings.pick("Save CSV", "CSV సేవ్"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCsvDialog = false }) { Text("Cancel") }
            }
        )
    }
}
