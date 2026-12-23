package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AgriReferenceData
import com.example.data.CommodityInfo
import com.example.data.NextYearCropRecommendation
import com.example.data.PriceSeriesPoint
import com.example.ui.ArchiveWeatherUiState
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.MultiYearSeasonalityChart
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegativeCrimson
import com.example.ui.theme.PositiveEmerald

fun LazyListScope.fiveYearDailyItems(
    snapshot: MarketAnalyticsSnapshot,
    archiveWeatherState: ArchiveWeatherUiState,
    exportingCsv: Boolean,
    importingCsv: Boolean = false,
    importedCsvTotalRows: Int = 0,
    selectedYear: Int?,
    selectedMonth: Int?,
    searchQuery: String,
    strings: BilingualStrings,
    onSelectYear: (Int?) -> Unit,
    onSelectMonth: (Int?) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefreshArchiveWeather: () -> Unit,
    onRequestExportCsv: () -> Unit,
    onRequestImportCsv: () -> Unit = {},
    onClearImportedCsv: () -> Unit = {}
) {
    val fy = snapshot.fiveYear

    // 5-Year KPI summary + real Open-Meteo Archive Weather indicator
    item(key = "fy_summary_card") {
        AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            strings.pick("5-Year Daily History", "5 ఏళ్ల రోజువారీ చరిత్ర"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "${fy.totalDaysCount} days • ${snapshot.district.name} (${snapshot.mandi})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshArchiveWeather,
                    modifier = Modifier.testTag("refresh_archive_weather_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh 5-year historical weather")
                }
            }

            // Archive weather provenance pill
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (archiveWeatherState) {
                        ArchiveWeatherUiState.Loading -> {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                "Fetching real 5Y daily weather (Open-Meteo Archive)…",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        is ArchiveWeatherUiState.Success -> {
                            Icon(
                                Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = PositiveEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Real weather loaded: ${archiveWeatherState.daysLoaded} daily rows • Prices: REFERENCE_5Y_SERIES + Firestore",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        is ArchiveWeatherUiState.Error -> {
                            Icon(
                                Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(archiveWeatherState.message, style = MaterialTheme.typography.bodySmall)
                        }
                        ArchiveWeatherUiState.Idle -> {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Tap refresh to load real 5Y historical rainfall & temperature.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniBox("5Y Avg", "₹${"%.0f".format(fy.fiveYearAvg)}/q", Modifier.weight(1f))
                MetricMiniBox("5Y CAGR", "${"%+.1f".format(fy.cagrPct)}%", Modifier.weight(1f))
                MetricMiniBox("Peak Month", AgriReferenceData.monthShort(fy.bestSellingMonth), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniBox("5Y Range", "₹${"%.0f".format(fy.fiveYearMin)}–${"%.0f".format(fy.fiveYearMax)}", Modifier.weight(1.3f))
                MetricMiniBox("Low Month", AgriReferenceData.monthShort(fy.lowestPriceMonth), Modifier.weight(0.7f))
            }

            // Holdout accuracy card
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        strings.pick(
                            "Year-5 Holdout Validation (Trained on Years 1–4 only)",
                            "5వ సంవత్సరం పరీక్ష (మొదటి 4 ఏళ్ల డేటాపై)"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "MAE ₹${"%.0f".format(fy.backtestMae)}/q  •  RMSE ₹${"%.0f".format(fy.backtestRmse)}/q  •  sMAPE ${"%.1f".format(fy.backtestSmapePct)}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Export & Import official AGMARKNET CSV controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRequestExportCsv,
                    enabled = !exportingCsv,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_csv_button")
                ) {
                    if (exportingCsv) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pick("Export CSV", "CSV సేవ్"))
                    }
                }
                FilledTonalButton(
                    onClick = onRequestImportCsv,
                    enabled = !importingCsv,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_csv_button")
                ) {
                    if (importingCsv) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(strings.pick("Import CSV", "CSV ఇంపోర్ట్"))
                    }
                }
            }
            if (importedCsvTotalRows > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Loaded $importedCsvTotalRows imported CSV rows (${snapshot.importedCsvCount} matched ${snapshot.crop.name}).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.TextButton(onClick = onClearImportedCsv) {
                        Text("Clear")
                    }
                }
            }
        }
    }

    // 5-Year YoY Seasonality Overlay Chart
    item(key = "fy_seasonality_chart") {
        AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                strings.pick("5-Year YoY Monthly Overlay + Next Year", "5 ఏళ్ల నెలవారీ ధరల పోలిక + తదుపరి ఏడాది"),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Projected next-year avg: ₹${"%.0f".format(fy.nextYearProjectedAvg)}/q (band ₹${"%.0f".format(fy.nextYearLow)}–₹${"%.0f".format(fy.nextYearHigh)})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MultiYearSeasonalityChart(
                years = fy.years,
                nextYearOutlook = fy.monthlyOutlookNextYear
            )
        }
    }

    // Year-by-year table
    item(key = "fy_yoy_table") {
        AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(strings.pick("Year-by-Year Summary", "సంవత్సరాల వారీగా సారాంశం"), style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Year", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.65f))
                Text("Avg ₹/q", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.85f))
                Text("Min–Max", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.25f))
                Text("Rain (mm)", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.8f))
            }
            fy.years.reversed().forEach { ys ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(ys.year.toString(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(0.65f))
                    Text("₹${"%.0f".format(ys.avgPrice)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.85f))
                    Text("₹${"%.0f".format(ys.minPrice)}–${"%.0f".format(ys.maxPrice)}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.25f))
                    Text("${"%.0f".format(ys.totalRainMm)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(0.8f))
                }
            }
        }
    }

    // Dynamic Everyday Data Filters
    val availableYears = fy.years.map { it.year }.reversed()
    val filteredDays = snapshot.series.asReversed().filter { pt ->
        val yr = pt.date.take(4).toIntOrNull()
        val mo = pt.date.substring(5, 7).toIntOrNull()
        val matchYr = selectedYear == null || yr == selectedYear
        val matchMo = selectedMonth == null || mo == selectedMonth
        val q = searchQuery.trim()
        val matchQ = q.isEmpty() || pt.date.contains(q, ignoreCase = true) ||
            "%.0f".format(pt.modalPrice).contains(q) ||
            pt.source.contains(q, ignoreCase = true)
        matchYr && matchMo && matchQ
    }

    item(key = "fy_daily_filters") {
        AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    strings.pick("Dynamic Daily Data Ledger", "రోజువారీ డేటా పట్టిక"),
                    style = MaterialTheme.typography.titleMedium
                )
                StatusPill(
                    text = "${filteredDays.size} days",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search date (e.g. 2024-06) or price…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_search_field")
            )
            // Year chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedYear == null,
                    onClick = { onSelectYear(null) },
                    label = { Text("All 5Y") }
                )
                availableYears.forEach { yr ->
                    FilterChip(
                        selected = selectedYear == yr,
                        onClick = { onSelectYear(yr) },
                        label = { Text(yr.toString()) }
                    )
                }
            }
            // Month chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedMonth == null,
                    onClick = { onSelectMonth(null) },
                    label = { Text("All Mo") }
                )
                for (m in 1..12) {
                    FilterChip(
                        selected = selectedMonth == m,
                        onClick = { onSelectMonth(m) },
                        label = { Text(AgriReferenceData.monthShort(m)) }
                    )
                }
            }
        }
    }

    if (filteredDays.isEmpty()) {
        item(key = "fy_daily_empty") {
            Text(
                "No daily entries match your filter.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    } else {
        items(
            items = filteredDays,
            key = { "${it.date}_${it.market}_${it.source}" }
        ) { pt ->
            DailyPriceRowCard(
                point = pt,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun DailyPriceRowCard(
    point: PriceSeriesPoint,
    modifier: Modifier = Modifier
) {
    val isUser = !point.source.startsWith("REFERENCE")
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
        else MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(point.date, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val badgeText = when (point.source) {
                        "DATA_GOV_AGMARKNET" -> "AGMARKNET LIVE"
                        "CSV_IMPORT" -> "CSV IMPORT"
                        else -> if (isUser) "LIVE / USER" else "REF 5Y"
                    }
                    StatusPill(
                        text = badgeText,
                        containerColor = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "₹${"%.0f".format(point.modalPrice)}/q",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Min–Max ₹${"%.0f".format(point.minPrice)}–${"%.0f".format(point.maxPrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Arr ${"%.0f".format(point.arrivalsTonnes)} t",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "${"%.1f".format(point.rainfallMm)}mm • ${"%.1f".format(point.tempC)}°C",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

fun LazyListScope.nextYearCropItems(
    snapshot: MarketAnalyticsSnapshot,
    recommendations: List<NextYearCropRecommendation>,
    seasonFilter: String,
    strings: BilingualStrings,
    onSelectSeason: (String) -> Unit,
    onSelectCrop: (CommodityInfo) -> Unit,
    onAskGeminiAboutCrop: (NextYearCropRecommendation) -> Unit
) {
    val seasons = listOf("ALL", "KHARIF", "RABI", "HORTICULTURAL")

    item(key = "ny_filter_card") {
        AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                strings.pick("Next-Year Crop Predictor", "తదుపరి ఏడాది ఉత్తమ పంట సిఫార్సు"),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Analyzes 5 full years (1,826 days/crop) in ${snapshot.district.name}, ${snapshot.state.displayName} (${snapshot.mandi}). Ranked by CAGR trend, upside vs 5Y average, price stability & holdout accuracy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                seasons.forEach { s ->
                    FilterChip(
                        selected = seasonFilter == s,
                        onClick = { onSelectSeason(s) },
                        label = { Text(s) },
                        modifier = Modifier.testTag("season_chip_${s.lowercase()}")
                    )
                }
            }
        }
    }

    val top = recommendations.firstOrNull()
    if (top != null) {
        item(key = "ny_top_pick") {
            AgriCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            strings.pick("#1 Best Next-Year Crop", "#1 ఉత్తమ పంట"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    StatusPill(
                        text = "Score ${"%.0f".format(top.suitabilityScore)}/100",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }

                Text(
                    if (strings.isTelugu) "${top.crop.teluguName} (${top.crop.name})" else top.crop.name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    top.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricMiniBox("Proj Next Yr", "₹${"%.0f".format(top.projectedNextYearAvg)}/q", Modifier.weight(1f))
                    MetricMiniBox("Vs 5Y Avg", "${"%+.1f".format(top.expectedUpsidePct)}%", Modifier.weight(1f))
                    MetricMiniBox("Sell Peak", AgriReferenceData.monthShort(top.bestSellingMonth), Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAskGeminiAboutCrop(top) },
                        modifier = Modifier.testTag("ask_gemini_top_crop_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pick("Ask Gemini Why", "Gemini ని అడగండి"))
                    }
                    FilledTonalButton(onClick = { onSelectCrop(top.crop) }) {
                        Text(strings.pick("Inspect 5Y", "5Y చూడండి"))
                    }
                }
            }
        }
    }

    item(key = "ny_rank_header") {
        Text(
            strings.pick("All ${recommendations.size} Ranked Commodities", "ర్యాంక్ చేసిన ${recommendations.size} పంటలు"),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
    }

    items(
        items = recommendations,
        key = { "ny_${it.crop.name}" }
    ) { rec ->
        RankedCropRow(
            rank = recommendations.indexOf(rec) + 1,
            rec = rec,
            isSelected = rec.crop.name == snapshot.crop.name,
            isTelugu = strings.isTelugu,
            onClick = { onSelectCrop(rec.crop) },
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun RankedCropRow(
    rank: Int,
    rec: NextYearCropRecommendation,
    isSelected: Boolean,
    isTelugu: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val barColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val upsideColor = if (rec.expectedUpsidePct >= 0) PositiveEmerald else NegativeCrimson

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "#$rank  ${if (isTelugu) rec.crop.teluguName else rec.crop.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${rec.crop.defaultSeason} • ${rec.crop.category} • Peak ${AgriReferenceData.monthShort(rec.bestSellingMonth)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "Score ${"%.0f".format(rec.suitabilityScore)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${"%+.1f".format(rec.expectedUpsidePct)}% vs 5Y",
                        style = MaterialTheme.typography.labelSmall,
                        color = upsideColor
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRoundRect(trackColor, size = size, cornerRadius = CornerRadius(6f, 6f))
                    val frac = (rec.suitabilityScore / 100.0).toFloat().coerceIn(0.05f, 1f)
                    drawRoundRect(barColor, size = Size(size.width * frac, size.height), cornerRadius = CornerRadius(6f, 6f))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Now ₹${"%.0f".format(rec.currentModalPrice)}/q", style = MaterialTheme.typography.labelSmall)
                Text("Next Yr ₹${"%.0f".format(rec.projectedNextYearAvg)}/q", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                Text("sMAPE ${"%.1f".format(rec.backtestSmapePct)}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MetricMiniBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
