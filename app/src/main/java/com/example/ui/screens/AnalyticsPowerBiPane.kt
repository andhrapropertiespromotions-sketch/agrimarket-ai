package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AdvancedAnalyticsEngine
import com.example.data.AgriReferenceData
import com.example.data.PowerBiExportScope
import com.example.data.PowerBiExporter
import com.example.data.QuantAnalyticsSnapshot
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.CorrelationMatrixGrid
import com.example.ui.components.LagCorrelationBarChart
import com.example.ui.components.PriceHistogramChart
import com.example.ui.components.RegressionScatterChart
import com.example.ui.components.SeasonalityHeatmapChart
import com.example.ui.components.StatusPill
import com.example.ui.components.TechnicalIndicatorChart
import java.util.Locale

@Composable
fun AnalyticsPowerBiPane(
    snapshot: MarketAnalyticsSnapshot,
    quant: QuantAnalyticsSnapshot,
    exportingPowerBi: Boolean,
    pushingPowerBi: Boolean,
    strings: BilingualStrings,
    onExportPowerBiZip: (Uri, PowerBiExportScope) -> Unit,
    onPushPowerBiTick: (String) -> Unit
) {
    var innerTab by remember { mutableIntStateOf(0) } // 0=Quant, 1=Heatmap, 2=Power BI

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = innerTab == 0,
                onClick = { innerTab = 0 },
                label = { Text(strings.pick("Quant Engine", "క్వాంట్ ఇంజిన్")) },
                leadingIcon = { Icon(Icons.Rounded.Insights, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("analytics_subtab_quant")
            )
            FilterChip(
                selected = innerTab == 1,
                onClick = { innerTab = 1 },
                label = { Text(strings.pick("Heatmap & Spread", "హీట్‌మ్యాప్ & స్ప్రెడ్")) },
                leadingIcon = { Icon(Icons.Rounded.GridOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("analytics_subtab_heatmap")
            )
            FilterChip(
                selected = innerTab == 2,
                onClick = { innerTab = 2 },
                label = { Text(strings.pick("Scenario Lab", "సినారియో ల్యాబ్")) },
                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("analytics_subtab_scenario")
            )
            FilterChip(
                selected = innerTab == 3,
                onClick = { innerTab = 3 },
                label = { Text(strings.pick("ML / DL Lab", "ML / DL ల్యాబ్")) },
                leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("analytics_subtab_mldl")
            )
            FilterChip(
                selected = innerTab == 4,
                onClick = { innerTab = 4 },
                label = { Text(strings.pick("Power BI", "Power BI")) },
                leadingIcon = { Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("analytics_subtab_powerbi")
            )
        }

        when (innerTab) {
            0 -> QuantAnalyticsView(snapshot = snapshot, quant = quant, strings = strings)
            1 -> HeatmapSpreadView(snapshot = snapshot, quant = quant, strings = strings)
            2 -> ScenarioLabView(snapshot = snapshot, quant = quant, strings = strings)
            3 -> MlDeepLearningView(snapshot = snapshot, strings = strings)
            else -> PowerBiHubView(
                snapshot = snapshot,
                exporting = exportingPowerBi,
                pushing = pushingPowerBi,
                strings = strings,
                onExportZip = onExportPowerBiZip,
                onPushTick = onPushPowerBiTick
            )
        }
    }
}

@Composable
private fun QuantAnalyticsView(
    snapshot: MarketAnalyticsSnapshot,
    quant: QuantAnalyticsSnapshot,
    strings: BilingualStrings
) {
    val st = snapshot.stats
    val riskGrade = AdvancedAnalyticsEngine.riskGrade(quant.annualizedVolPct)
    val momentumBg = when (quant.momentumSignal) {
        "BULLISH" -> MaterialTheme.colorScheme.primaryContainer
        "BEARISH" -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val momentumFg = when (quant.momentumSignal) {
        "BULLISH" -> MaterialTheme.colorScheme.onPrimaryContainer
        "BEARISH" -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Executive Momentum & Risk KPI Summary
        item(key = "quant_kpi_card") {
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.pick("Executive Quant Scorecard", "ఎగ్జిక్యూటివ్ క్వాంట్ స్కోర్‌కార్డ్"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "${snapshot.crop.name} • ${snapshot.mandi}, ${snapshot.district.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = quant.momentumSignal,
                        containerColor = momentumBg,
                        contentColor = momentumFg
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMiniTile(
                        label = "RSI-14",
                        value = "%.1f".format(Locale.US, quant.latestRsi14),
                        sub = quant.rsiLabel,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = "Ann. Volatility",
                        value = "${"%.1f".format(Locale.US, quant.annualizedVolPct)}%",
                        sub = riskGrade,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = "Max Drawdown",
                        value = "-${"%.1f".format(Locale.US, quant.maxDrawdownPct)}%",
                        sub = "Peak-to-trough",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMiniTile(
                        label = "VaR 95% (1D)",
                        value = "${"%+.2f".format(Locale.US, quant.var95DailyPct)}%",
                        sub = "Tail risk floor",
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = "P10–P90 Band",
                        value = "₹${"%.0f".format(quant.p10Price / 100.0) }00–${"%.0f".format(quant.p90Price / 100.0)}00",
                        sub = "80% price range",
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = "Reward / Risk",
                        value = "%+.2f".format(Locale.US, quant.rewardRiskRatio),
                        sub = "Sharpe-like ratio",
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    "SMA-7: ₹${"%.0f".format(quant.sma7Latest)} • SMA-30: ₹${"%.0f".format(quant.sma30Latest)} • Bollinger %B: ${"%.2f".format(Locale.US, quant.bollingerPercentB)} • Source: ${snapshot.latestPoint?.source ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Bollinger Bands + SMA + RSI-14
        item(key = "technical_chart") {
            AgriCard {
                Text(
                    strings.pick("Bollinger Bands (20, 2σ), SMA & RSI-14", "బొలింగర్ బ్యాండ్స్, SMA & RSI-14"),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Last 90 daily sessions showing volatility envelopes and trend crossovers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TechnicalIndicatorChart(points = quant.technicalSeries)
            }
        }

        // 10-bin Price Distribution Histogram
        item(key = "price_histogram") {
            AgriCard {
                Text(
                    strings.pick("5-Year Price Distribution Histogram", "5 ఏళ్ల ధరల పంపిణీ హిస్టోగ్రామ్"),
                    style = MaterialTheme.typography.titleMedium
                )
                PriceHistogramChart(bins = quant.histogram)
            }
        }

        // 4x4 Pearson Correlation Matrix
        item(key = "corr_matrix") {
            AgriCard {
                Text(
                    strings.pick("4×4 Correlation Matrix (Pearson r)", "4×4 సహసంబంధ మ్యాట్రిక్స్"),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Linear association across Price, Arrivals, Rainfall & Temperature — not causation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CorrelationMatrixGrid(matrix = quant.corrMatrix)
            }
        }

        // Lag Correlation Analysis
        item(key = "lag_corr") {
            AgriCard {
                Text(
                    strings.pick("Lead–Lag Correlation (0d to 30d)", "లీడ్-లాగ్ సహసంబంధం (0–30 రోజులు)"),
                    style = MaterialTheme.typography.titleMedium
                )
                LagCorrelationBarChart(lags = quant.lagCorrelations)
            }
        }

        // Descriptive Statistics
        item(key = "desc_stats") {
            AgriCard {
                Text(
                    strings.pick("Descriptive Statistics (n=${st.count})", "గణాంక విశ్లేషణ (n=${st.count})"),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                QuantStatRow("Mean", "₹${"%.0f".format(st.mean)}", "Median", "₹${"%.0f".format(st.median)}")
                QuantStatRow("Std Dev", "₹${"%.0f".format(st.stdDev)}", "CV (%)", "${"%.1f".format(st.coeffOfVariationPct)}%")
                QuantStatRow("IQR", "₹${"%.0f".format(st.iqr)}", "Skewness", "${"%.2f".format(st.skewness)}")
                QuantStatRow("Min", "₹${"%.0f".format(st.min)}", "Max", "₹${"%.0f".format(st.max)}")
            }
        }

        // Regression Scatter Plots
        item(key = "reg_arrivals") {
            AgriCard {
                Text(strings.pick("Regression: Price vs Arrivals", "రేఖీయ ప్రతిగమనం: ధర vs ఆగమనాలు"), style = MaterialTheme.typography.titleMedium)
                RegressionScatterChart(
                    xs = snapshot.series.map { it.arrivalsTonnes },
                    ys = snapshot.series.map { it.modalPrice },
                    regression = snapshot.priceArrivalReg,
                    xLabel = "Arrivals (t)",
                    yLabel = "Price (₹/q)"
                )
            }
        }

        item(key = "reg_rain") {
            AgriCard {
                Text(strings.pick("Regression: Price vs Rainfall", "రేఖీయ ప్రతిగమనం: ధర vs వర్షపాతం"), style = MaterialTheme.typography.titleMedium)
                RegressionScatterChart(
                    xs = snapshot.series.map { it.rainfallMm },
                    ys = snapshot.series.map { it.modalPrice },
                    regression = snapshot.priceRainReg,
                    xLabel = "Rainfall (mm)",
                    yLabel = "Price (₹/q)"
                )
            }
        }
    }
}

@Composable
private fun HeatmapSpreadView(
    snapshot: MarketAnalyticsSnapshot,
    quant: QuantAnalyticsSnapshot,
    strings: BilingualStrings
) {
    val fy = snapshot.fiveYear
    val sorted = snapshot.districtComparison
    val top = sorted.firstOrNull()
    val bottom = sorted.lastOrNull()
    val spreadRs = if (top != null && bottom != null) top.second - bottom.second else 0.0
    val spreadPct = if (bottom != null && bottom.second > 0.0) (spreadRs / bottom.second) * 100.0 else 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "seasonality_matrix") {
            AgriCard {
                Text(
                    strings.pick("Seasonality Matrix (Year × Month)", "సీజనాలిటీ మ్యాట్రిక్స్ (సంవత్సరం × నెల)"),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Power BI–style pivot heatmap of monthly modal prices (${snapshot.crop.name}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SeasonalityHeatmapChart(
                    years = quant.heatmapYears,
                    cells = quant.heatmapCells,
                    minPrice = quant.heatmapMin,
                    maxPrice = quant.heatmapMax
                )
            }
        }

        item(key = "arbitrage_spread") {
            AgriCard {
                Text(
                    strings.pick("Inter-District Arbitrage Spread (${snapshot.state.shortCode})", "జిల్లాల మధ్య ధరల వ్యత్యాసం"),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMiniTile(
                        label = "Highest",
                        value = "₹${"%.0f".format(top?.second ?: 0.0)}",
                        sub = top?.first ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = "Lowest",
                        value = "₹${"%.0f".format(bottom?.second ?: 0.0)}",
                        sub = bottom?.first ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniTile(
                        label = "Spread",
                        value = "₹${"%.0f".format(spreadRs)}",
                        sub = "${"%.1f".format(spreadPct)}% gap",
                        modifier = Modifier.weight(1f)
                    )
                }
                if (sorted.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Top 5 Markets Today", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    sorted.take(5).forEachIndexed { idx, (dist, price) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${idx + 1}. $dist", style = MaterialTheme.typography.bodyMedium)
                            Text("₹${"%.0f".format(price)}/q", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item(key = "backtest_summary") {
            AgriCard {
                Text(
                    strings.pick("5-Year CAGR & Year-5 Holdout Validation", "5 ఏళ్ల CAGR & బ్యాక్‌టెస్ట్ ఖచ్చితత్వం"),
                    style = MaterialTheme.typography.titleMedium
                )
                QuantStatRow("5-Year CAGR", "${"%+.1f".format(fy.cagrPct)}%", "Best Sell Month", AgriReferenceData.monthShort(fy.bestSellingMonth))
                QuantStatRow("5Y Average", "₹${"%.0f".format(fy.fiveYearAvg)}", "Lowest Month", AgriReferenceData.monthShort(fy.lowestPriceMonth))
                QuantStatRow("Holdout MAE", "₹${"%.0f".format(fy.backtestMae)}", "Holdout RMSE", "₹${"%.0f".format(fy.backtestRmse)}")
                QuantStatRow("Holdout sMAPE", "${"%.1f".format(fy.backtestSmapePct)}%", "Next-Yr Avg Est.", "₹${"%.0f".format(fy.nextYearProjectedAvg)}")
                Text(
                    "Holdout error is measured strictly by training on Years 1–4 and predicting Year 5 out-of-sample.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PowerBiHubView(
    snapshot: MarketAnalyticsSnapshot,
    exporting: Boolean,
    pushing: Boolean,
    strings: BilingualStrings,
    onExportZip: (Uri, PowerBiExportScope) -> Unit,
    onPushTick: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedScope by remember { mutableStateOf(PowerBiExportScope.SELECTED_PAIR) }
    var pushUrl by remember { mutableStateOf("") }

    val zipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportZip(uri, selectedScope)
        }
    }

    val daxPreview = remember { PowerBiExporter.daxMeasuresPack() }
    val schemaPreview = remember { PowerBiExporter.streamingSchemaJson() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Export Star-Schema ZIP Card
        item(key = "pbi_export_card") {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.pick("Power BI Star-Schema ZIP Bundle", "Power BI స్టార్-స్కీమా ZIP ప్యాకేజీ"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Zero-setup dimensional model ready for Microsoft Power BI Desktop.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                PowerBiExportScope.entries.forEach { scope ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedScope = scope }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedScope == scope,
                            onClick = { selectedScope = scope }
                        )
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(scope.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(scope.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Button(
                    onClick = {
                        val fileName = PowerBiExporter.suggestedZipName(
                            scope = selectedScope,
                            state = snapshot.state,
                            mandi = snapshot.mandi,
                            crop = snapshot.crop
                        )
                        zipLauncher.launch(fileName)
                    },
                    enabled = !exporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_powerbi_zip_button")
                ) {
                    if (exporting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Building Power BI ZIP…")
                    } else {
                        Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.pick("Export Power BI ZIP Bundle", "Power BI ZIP ఎగుమతి చేయండి"))
                    }
                }
            }
        }

        // Bundled Files Checklist
        item(key = "pbi_bundle_contents") {
            AgriCard {
                Text(strings.pick("Included in ZIP (7 Files)", "ZIP లో ఉన్న 7 ఫైళ్లు"), style = MaterialTheme.typography.titleMedium)
                val items = listOf(
                    "FactMandiPrices.csv" to "Daily OHLC-style prices, arrivals, weather, SMA-7/30, daily return %, MSP & source lineage",
                    "DimDate.csv" to "Calendar table with year, quarter, month, weekend flag & Kharif/Rabi/Zaid season",
                    "DimCrop.csv" to "All 14 AP & Telangana crops with Telugu names, MSP benchmark & PMFBY sum insured",
                    "DimMandi.csv" to "22 districts & 48+ mandi yards with GPS lat/lon for Power BI Map visuals",
                    "AgriMarket_DAX_Measures.txt" to "12 ready-to-paste DAX KPIs (YoY Growth %, Volatility CV %, MSP Spread, Supply Index)",
                    "AgriMarket_PowerQuery.pq" to "Power Query M typing script for automated refresh",
                    "PowerBI_Setup_Guide.md" to "Step-by-step relationships & recommended visual layout"
                )
                items.forEach { (fname, desc) ->
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(fname, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // DAX Measures & Streaming Schema Copy Card
        item(key = "pbi_dax_card") {
            AgriCard {
                Text(strings.pick("DAX Measures & Push Schema", "DAX ఫార్ములాలు & స్ట్రీమింగ్ స్కీమా"), style = MaterialTheme.typography.titleMedium)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = daxPreview.lines().take(18).joinToString("\n") + "\n…",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "AgriMarket DAX", daxPreview) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_dax_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy DAX", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "Power BI Push Schema", schemaPreview) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_pbi_schema_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy JSON Schema", maxLines = 1)
                    }
                }
            }
        }

        // Live Push Streaming to Power BI Service
        item(key = "pbi_live_push") {
            val isValidPrefix = pushUrl.isBlank() || pushUrl.trim().startsWith("https://api.powerbi.com/", ignoreCase = true)
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        strings.pick("Live Push to Power BI Service (Optional)", "Power BI సర్వీస్‌కి లైవ్ పుష్ (ఐచ్ఛికం)"),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    "Paste your own Power BI Streaming Dataset Push URL to stream the latest ${snapshot.crop.name} snapshot (${snapshot.mandi}). Only https://api.powerbi.com/ endpoints are accepted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pushUrl,
                    onValueChange = { pushUrl = it },
                    label = { Text("Power BI Push URL") },
                    placeholder = { Text("https://api.powerbi.com/beta/...") },
                    isError = !isValidPrefix,
                    supportingText = if (!isValidPrefix) {
                        { Text("URL must start with https://api.powerbi.com/") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("powerbi_push_url_input")
                )
                Button(
                    onClick = { onPushTick(pushUrl.trim()) },
                    enabled = !pushing && pushUrl.trim().startsWith("https://api.powerbi.com/", ignoreCase = true),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("powerbi_push_button")
                ) {
                    if (pushing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Pushing snapshot…")
                    } else {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.pick("Push Latest Snapshot", "తాజా డేటాను పుష్ చేయండి"))
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMiniTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        }
    }
}

@Composable
private fun QuantStatRow(l1: String, v1: String, l2: String, v2: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(l1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(v1, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(l2, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(v2, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
}
