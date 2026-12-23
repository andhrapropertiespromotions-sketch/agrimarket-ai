package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AgriSmartToolsEngine
import com.example.data.QuantAnalyticsSnapshot
import com.example.data.ScenarioOutcome
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.StatusPill
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Composable
fun ScenarioLabView(
    snapshot: MarketAnalyticsSnapshot,
    quant: QuantAnalyticsSnapshot,
    strings: BilingualStrings
) {
    val latestPrice = snapshot.latestPoint?.modalPrice ?: snapshot.crop.baseModalPrice
    val defaultYield = remember(snapshot.crop) {
        when {
            snapshot.crop.name.contains("Tomato", true) -> 90f
            snapshot.crop.name.contains("Onion", true) -> 65f
            snapshot.crop.name.contains("Banana", true) -> 160f
            snapshot.crop.name.contains("Paddy", true) -> 24f
            snapshot.crop.name.contains("Maize", true) -> 26f
            snapshot.crop.name.contains("Chilli", true) -> 18f
            snapshot.crop.name.contains("Turmeric", true) -> 22f
            else -> 12f
        }
    }

    var acres by remember { mutableFloatStateOf(2.0f) }
    var yieldPerAcre by remember(snapshot.crop) { mutableFloatStateOf(defaultYield) }
    var priceShock by remember { mutableFloatStateOf(0f) }
    var yieldShock by remember { mutableFloatStateOf(0f) }
    var costShock by remember { mutableFloatStateOf(0f) }
    var mcHorizon by remember { mutableIntStateOf(90) }

    val baseCostPerAcre = remember(snapshot.crop) {
        (snapshot.crop.sumInsuredPerHa * 0.42).coerceIn(18_000.0, 75_000.0)
    }

    val stress = remember(latestPrice, yieldPerAcre, baseCostPerAcre, acres, priceShock, yieldShock, costShock) {
        AgriSmartToolsEngine.evaluateScenario(
            basePricePerQ = latestPrice,
            baseYieldPerAcreQ = yieldPerAcre.toDouble(),
            baseCostPerAcre = baseCostPerAcre,
            acres = acres.toDouble(),
            priceShockPct = priceShock.toDouble(),
            yieldShockPct = yieldShock.toDouble(),
            costShockPct = costShock.toDouble()
        )
    }

    val mc = remember(latestPrice, quant.annualizedVolPct, snapshot.crop.annualDriftPct, mcHorizon, snapshot.mspComparison) {
        AgriSmartToolsEngine.runMonteCarlo(
            currentPrice = latestPrice,
            annualizedVolPct = quant.annualizedVolPct.coerceAtLeast(14.0),
            annualDriftPct = snapshot.crop.annualDriftPct * 100.0,
            horizonDays = mcHorizon,
            mspBenchmark = snapshot.mspComparison?.entry?.mspPerQuintal,
            runs = 1000
        )
    }

    val rotation = remember(snapshot.crop.name) {
        AgriSmartToolsEngine.rotationSuggestionFor(snapshot.crop.name)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. What-If Stress Tester
        item(key = "scenario_stress_card") {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.pick("What-If Profit Stress Tester", "వాట్-ఇఫ్ లాభ ఒత్తిడి పరీక్ష"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "${snapshot.crop.name} • Base ₹${"%.0f".format(latestPrice)}/q • Est. Cost ₹${"%.0f".format(baseCostPerAcre)}/acre",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LabeledSlider(
                    label = "Land Area",
                    valueText = "${"%.1f".format(Locale.US, acres)} acres",
                    value = acres,
                    range = 0.5f..20f,
                    onChange = { acres = it }
                )
                LabeledSlider(
                    label = "Expected Yield",
                    valueText = "${"%.0f".format(yieldPerAcre)} q/acre",
                    value = yieldPerAcre,
                    range = (defaultYield * 0.4f).coerceAtLeast(2f)..(defaultYield * 1.8f),
                    onChange = { yieldPerAcre = it }
                )
                LabeledSlider(
                    label = "Market Price Shock",
                    valueText = "${"%+.0f".format(priceShock)}%",
                    value = priceShock,
                    range = -30f..30f,
                    onChange = { priceShock = it }
                )
                LabeledSlider(
                    label = "Weather / Yield Shock",
                    valueText = "${"%+.0f".format(yieldShock)}%",
                    value = yieldShock,
                    range = -40f..30f,
                    onChange = { yieldShock = it }
                )
                LabeledSlider(
                    label = "Input Cost Shock",
                    valueText = "${"%+.0f".format(costShock)}%",
                    value = costShock,
                    range = -15f..30f,
                    onChange = { costShock = it }
                )

                HorizontalDivider()

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScenarioMetricTile(
                        label = "Stressed Profit",
                        value = "₹${"%.0f".format(stress.stressed.netProfit)}",
                        sub = "${"%+.0f".format(stress.stressed.roiPct)}% ROI",
                        positive = stress.stressed.netProfit >= 0,
                        modifier = Modifier.weight(1f)
                    )
                    ScenarioMetricTile(
                        label = "Break-Even Price",
                        value = "₹${"%.0f".format(stress.breakEvenPricePerQ)}/q",
                        sub = "Min price needed",
                        positive = latestPrice >= stress.breakEvenPricePerQ,
                        modifier = Modifier.weight(1f)
                    )
                    ScenarioMetricTile(
                        label = "Break-Even Yield",
                        value = "${"%.1f".format(Locale.US, stress.breakEvenYieldPerAcreQ)} q",
                        sub = "Per acre",
                        positive = yieldPerAcre >= stress.breakEvenYieldPerAcreQ,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(4.dp))
                ScenarioComparisonChart(
                    outcomes = listOf(stress.bear, stress.base, stress.stressed, stress.bull)
                )
            }
        }

        // 2. Monte Carlo 1,000-Run Price Simulator
        item(key = "monte_carlo_card") {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Casino, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.pick("Monte Carlo Simulator (1,000 Runs)", "మాంటే కార్లో ధరల సిమ్యులేటర్"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Seeded price paths using crop drift & ${"%.1f".format(Locale.US, quant.annualizedVolPct.coerceAtLeast(14.0))}% volatility.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 90, 180).forEach { d ->
                        FilterChip(
                            selected = mcHorizon == d,
                            onClick = { mcHorizon = d },
                            label = { Text("${d}d") },
                            modifier = Modifier.testTag("mc_horizon_${d}d")
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScenarioMetricTile(
                        label = "P10 Downside",
                        value = "₹${"%.0f".format(mc.p10Price)}",
                        sub = "10th pct",
                        positive = mc.p10Price >= mc.currentPrice,
                        modifier = Modifier.weight(1f)
                    )
                    ScenarioMetricTile(
                        label = "P50 Median",
                        value = "₹${"%.0f".format(mc.p50Price)}",
                        sub = "Most likely",
                        positive = mc.p50Price >= mc.currentPrice,
                        modifier = Modifier.weight(1f)
                    )
                    ScenarioMetricTile(
                        label = "P90 Upside",
                        value = "₹${"%.0f".format(mc.p90Price)}",
                        sub = "90th pct",
                        positive = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                MonteCarloHistogramBar(
                    counts = mc.histogramCounts,
                    minPrice = mc.histMin,
                    maxPrice = mc.histMax
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Chance above today (₹${"%.0f".format(mc.currentPrice)}): ${"%.0f".format(mc.probAboveCurrentPct)}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    mc.probAboveMspPct?.let { pmsp ->
                        Text(
                            "Above MSP: ${"%.0f".format(pmsp)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Text(
                    "Simulation illustrates statistical dispersion only — not a guaranteed future market price.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. Soil-Smart Crop Rotation Advisor
        item(key = "rotation_advisor_card") {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Autorenew, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        strings.pick("Next-Season Crop Rotation", "తదుపరి సీజన్ పంట మార్పిడి"),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    "After ${rotation.currentCrop}, consider planting:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rotation.recommendedNext.forEach { nextCrop ->
                        StatusPill(
                            text = nextCrop,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(rotation.seasonTip, style = MaterialTheme.typography.bodySmall)
                Text(
                    rotation.soilBenefit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ScenarioMetricTile(
    label: String,
    value: String,
    sub: String,
    positive: Boolean,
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
            Text(
                sub,
                style = MaterialTheme.typography.labelSmall,
                color = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ScenarioComparisonChart(outcomes: List<ScenarioOutcome>) {
    val maxMag = outcomes.maxOfOrNull { abs(it.netProfit) }?.coerceAtLeast(1000.0) ?: 1000.0
    val posColor = MaterialTheme.colorScheme.primary
    val negColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Net Profit Comparison (Bear / Base / Yours / Bull)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        outcomes.forEach { o ->
            val frac = (abs(o.netProfit) / maxMag).toFloat().coerceIn(0.04f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    o.label.substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(0.9f)
                )
                Canvas(
                    modifier = Modifier
                        .weight(2.2f)
                        .height(14.dp)
                ) {
                    drawRoundRect(trackColor, size = size, cornerRadius = CornerRadius(8f, 8f))
                    drawRoundRect(
                        color = if (o.netProfit >= 0) posColor else negColor,
                        size = Size(size.width * frac, size.height),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
                Text(
                    "₹${"%.0f".format(o.netProfit / 1000.0)}k",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (o.netProfit >= 0) posColor else negColor,
                    modifier = Modifier.weight(0.8f)
                )
            }
        }
    }
}

@Composable
private fun MonteCarloHistogramBar(
    counts: List<Int>,
    minPrice: Double,
    maxPrice: Double
) {
    if (counts.isEmpty()) return
    val maxC = max(counts.maxOrNull() ?: 1, 1)
    val barColor = MaterialTheme.colorScheme.secondary
    val baseLine = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            val w = size.width
            val h = size.height
            val gap = 6f
            val bw = ((w - gap * (counts.size - 1)) / counts.size).coerceAtLeast(6f)
            counts.forEachIndexed { idx, c ->
                val bh = ((c.toFloat() / maxC.toFloat()) * (h - 10f)).coerceAtLeast(if (c > 0) 6f else 2f)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(idx * (bw + gap), h - bh),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
            drawLine(baseLine, Offset(0f, h), Offset(w, h), strokeWidth = 2f)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("₹${"%.0f".format(minPrice)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Simulated end-price density", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("₹${"%.0f".format(maxPrice)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
