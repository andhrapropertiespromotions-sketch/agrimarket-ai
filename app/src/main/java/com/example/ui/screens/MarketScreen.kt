package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AgriReferenceData
import com.example.data.ApDistrict
import com.example.data.CommodityInfo
import com.example.data.MarketObservation
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.ArrivalsBarChart
import com.example.ui.components.CropDistrictSelectorBar
import com.example.ui.components.DistrictComparisonChart
import com.example.ui.components.ForecastBandChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun MarketScreen(
    snapshot: MarketAnalyticsSnapshot,
    horizonDays: Int,
    userObservations: List<MarketObservation>,
    strings: BilingualStrings,
    onSelectCrop: (CommodityInfo) -> Unit,
    onSelectDistrict: (ApDistrict) -> Unit,
    onSelectHorizon: (Int) -> Unit,
    onLogObservation: (String, String, String, String, Double, Double, Double, Double, String) -> Unit,
    onDeleteObservation: (String) -> Unit
) {
    var showLogDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = strings.pick("Mandi & Forecast", "మండీ & ధర అంచనా"),
                    subtitle = strings.pick("Walk-forward forecasting & AP district comparison", "వాక్-ఫార్వర్డ్ అంచనా & జిల్లా ధరల పోలిక")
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

        item {
            CropDistrictSelectorBar(
                selectedCrop = snapshot.crop,
                selectedDistrict = snapshot.district,
                isTelugu = strings.isTelugu,
                onSelectCrop = onSelectCrop,
                onSelectDistrict = onSelectDistrict
            )
        }

        // Forecast chart card
        item {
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
                    StatusPill(
                        text = snapshot.forecast.trendDirection,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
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

        // Model benchmarking table
        item {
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
        item {
            AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.pick("Market Arrivals (14D Tonnes)", "మార్కెట్ ఆగమనాలు (14 రోజులు)"), style = MaterialTheme.typography.titleMedium)
                    Text("Avg ${"%.0f".format(snapshot.supplyDemand.recentArrivalsAvg)} t", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                ArrivalsBarChart(series = snapshot.series)
            }
        }

        // 8 AP District comparison
        item {
            AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(strings.pick("AP District Price Comparison", "ఆంధ్రప్రదేశ్ జిల్లా ధరల పోలిక"), style = MaterialTheme.typography.titleMedium)
                DistrictComparisonChart(
                    items = snapshot.districtComparison,
                    selectedDistrict = snapshot.district.name
                )
            }
        }

        // User-entered official mandi observations
        item {
            AgriCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(strings.pick("Your Logged Mandi Observations", "మీరు నమోదు చేసిన మండీ ధరలు"), style = MaterialTheme.typography.titleMedium)
                if (userObservations.isEmpty()) {
                    Text(
                        strings.pick(
                            "No manual mandi entries yet. Tap Log to record official AGMARKNET prices into your cloud history.",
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
                                Text("${obs.crop} • ${obs.district} (${obs.observationDate})", style = MaterialTheme.typography.titleSmall)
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
                    Text("${snapshot.crop.name} • ${snapshot.district.primaryMarket}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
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
                            snapshot.crop.name, snapshot.district.name, snapshot.district.primaryMarket,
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
}
