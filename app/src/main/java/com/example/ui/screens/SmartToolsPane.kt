package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AgriSmartToolsEngine
import com.example.data.ApDistrict
import com.example.data.CommodityInfo
import com.example.data.MandiUnitConverter
import com.example.data.ShareFormatter
import com.example.data.SoilReport
import com.example.ui.WeatherUiState
import com.example.ui.components.AgriCard
import com.example.ui.components.StatusPill
import java.util.Locale

@Composable
fun SmartToolsPane(
    selectedCrop: CommodityInfo,
    selectedDistrict: ApDistrict,
    latestSoil: SoilReport?,
    latestPrice: Double,
    weatherState: WeatherUiState,
    strings: BilingualStrings,
    onSpeakText: (String) -> Unit
) {
    var toolTab by remember { mutableIntStateOf(0) } // 0=NPK, 1=Spray, 2=Units, 3=Schemes

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = toolTab == 0,
                onClick = { toolTab = 0 },
                label = { Text(strings.pick("NPK Calc", "ఎరువుల లెక్కింపు")) },
                leadingIcon = { Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tool_tab_npk")
            )
            FilterChip(
                selected = toolTab == 1,
                onClick = { toolTab = 1 },
                label = { Text(strings.pick("Spray & Water", "స్ప్రే & నీరు")) },
                leadingIcon = { Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tool_tab_spray")
            )
            FilterChip(
                selected = toolTab == 2,
                onClick = { toolTab = 2 },
                label = { Text(strings.pick("Units", "కొలతలు")) },
                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tool_tab_units")
            )
            FilterChip(
                selected = toolTab == 3,
                onClick = { toolTab = 3 },
                label = { Text(strings.pick("Schemes", "పథకాలు")) },
                leadingIcon = { Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tool_tab_schemes")
            )
        }

        when (toolTab) {
            0 -> FertilizerCalcView(selectedCrop, latestSoil, strings)
            1 -> SprayAdvisorView(selectedDistrict, weatherState, strings, onSpeakText)
            2 -> UnitConverterView(latestPrice, strings)
            else -> GovtSchemesView(strings)
        }
    }
}

@Composable
private fun FertilizerCalcView(
    selectedCrop: CommodityInfo,
    latestSoil: SoilReport?,
    strings: BilingualStrings
) {
    val context = LocalContext.current
    var acresStr by remember { mutableStateOf("2.0") }
    val acres = acresStr.toDoubleOrNull()?.coerceIn(0.1, 200.0) ?: 2.0

    val plan = remember(selectedCrop, acres, latestSoil) {
        AgriSmartToolsEngine.calculateFertilizerBags(selectedCrop, acres, latestSoil)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.pick("NPK Fertilizer Bag Calculator", "NPK ఎరువుల బస్తాల లెక్కింపు"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (plan.usedSoilCard) "Personalized from saved Soil Card (${latestSoil?.testDate})"
                            else "Using standard ${selectedCrop.name} baseline — add Soil Card for exact gaps",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        val txt = buildString {
                            appendLine("NPK Fertilizer Plan — ${selectedCrop.name} (${"%.1f".format(plan.areaAcres)} acres)")
                            appendLine("• Urea (45kg): ${"%.1f".format(plan.ureaBags50kg)} bags")
                            appendLine("• DAP (50kg): ${"%.1f".format(plan.dapBags50kg)} bags")
                            appendLine("• MOP (50kg): ${"%.1f".format(plan.mopBags50kg)} bags")
                            appendLine("Est. Govt MRP Cost: ₹${"%.0f".format(plan.estimatedCostRs)}")
                            appendLine("Shared from AgriMarket AI (indicative guidance — confirm with RBK/AO).")
                        }
                        ShareFormatter.launchShareSheet(context, "Fertilizer Plan", txt)
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share fertilizer plan")
                    }
                }

                OutlinedTextField(
                    value = acresStr,
                    onValueChange = { acresStr = it },
                    label = { Text("Field Area (Acres)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("npk_acres_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BagTile("Urea (45kg)", "${"%.1f".format(Locale.US, plan.ureaBags50kg)} bags", "46% N", Modifier.weight(1f))
                    BagTile("DAP (50kg)", "${"%.1f".format(Locale.US, plan.dapBags50kg)} bags", "18-46-0", Modifier.weight(1f))
                    BagTile("MOP (50kg)", "${"%.1f".format(Locale.US, plan.mopBags50kg)} bags", "60% K₂O", Modifier.weight(1f))
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Indicative Cost: ₹${"%.0f".format(plan.estimatedCostRs)} total (${"%.2f".format(Locale.US, plan.areaHectares)} ha) • N ${"%.0f".format(plan.nDeficitKg)} / P ${"%.0f".format(plan.pDeficitKg)} / K ${"%.0f".format(plan.kDeficitKg)} kg",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                HorizontalDivider()
                Text("Recommended 3-Stage Split Schedule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                plan.splitSchedule.forEach { (stage, dose) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stage, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(dose, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text(
                    "Indicative ICAR/ANGRAU-style estimate. Confirm final dosage with your local Agricultural Officer or Rythu Bharosa Kendra.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SprayAdvisorView(
    selectedDistrict: ApDistrict,
    weatherState: WeatherUiState,
    strings: BilingualStrings,
    onSpeakText: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            when (weatherState) {
                is WeatherUiState.Success -> {
                    val w = weatherState.weather
                    val advice = remember(w) { AgriSmartToolsEngine.evaluateSprayWindow(w) }
                    val (bg, fg) = when (advice.verdict) {
                        "GO" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                        "CAUTION" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                    }
                    AgriCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    strings.pick("Spray & Irrigation Window", "స్ప్రే & నీటిపారుదల సలహా"),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "${selectedDistrict.name} • Live Open-Meteo (${w.observedAt})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                onSpeakText("${advice.verdict}. ${advice.headline}. Best window: ${advice.bestWindow}. ${advice.irrigationAdvice}. Fungal risk is ${advice.fungalRisk}.")
                            }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = "Read spray advice aloud")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(text = "SPRAY: ${advice.verdict}", containerColor = bg, contentColor = fg)
                            StatusPill(
                                text = "FUNGAL: ${advice.fungalRisk}",
                                containerColor = if (advice.fungalRisk == "HIGH") MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (advice.fungalRisk == "HIGH") MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }

                        Text(advice.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Best Window: ${advice.bestWindow}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BagTile("Temp", "${"%.1f".format(Locale.US, w.tempC)}°C", "Live", Modifier.weight(1f))
                            BagTile("Wind", "${"%.0f".format(w.windKmh)} km/h", "Drift check", Modifier.weight(1f))
                            BagTile("Humidity", "${w.humidityPct}%", "Rain ${"%.1f".format(Locale.US, w.precipitationMm)}mm", Modifier.weight(1f))
                        }
                        advice.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }

                        HorizontalDivider()
                        Text("Irrigation Guidance", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(advice.irrigationAdvice, style = MaterialTheme.typography.bodySmall)

                        HorizontalDivider()
                        Text("Disease Pressure Watch (${advice.fungalRisk})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(advice.fungalNote, style = MaterialTheme.typography.bodySmall)
                    }
                }
                WeatherUiState.Loading -> {
                    AgriCard { Text("Loading live Open-Meteo weather for ${selectedDistrict.name}…", style = MaterialTheme.typography.bodyMedium) }
                }
                is WeatherUiState.Error -> {
                    AgriCard { Text(weatherState.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun UnitConverterView(latestPrice: Double, strings: BilingualStrings) {
    var landInput by remember { mutableStateOf("1") }
    var landUnit by remember { mutableStateOf("Acres") }
    var weightInput by remember { mutableStateOf("10") }
    var weightUnit by remember { mutableStateOf("Quintals") }
    var priceInput by remember(latestPrice) { mutableStateOf("%.0f".format(latestPrice)) }

    val landMap = remember(landInput, landUnit) {
        MandiUnitConverter.convertLand(landInput.toDoubleOrNull() ?: 0.0, landUnit)
    }
    val weightMap = remember(weightInput, weightUnit) {
        MandiUnitConverter.convertWeight(weightInput.toDoubleOrNull() ?: 0.0, weightUnit)
    }
    val priceMap = remember(priceInput) {
        MandiUnitConverter.convertPriceFromQuintal(priceInput.toDoubleOrNull() ?: 0.0)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Text(strings.pick("Land Converter (AP & TG)", "భూమి కొలతల మార్పిడి"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = landInput,
                    onValueChange = { landInput = it },
                    label = { Text("Enter $landUnit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Acres", "Hectares", "Guntas", "Cents", "Sq. Yards").forEach { u ->
                        FilterChip(selected = landUnit == u, onClick = { landUnit = u }, label = { Text(u) })
                    }
                }
                landMap.forEach { (k, v) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, style = MaterialTheme.typography.bodySmall)
                        Text("%.2f".format(Locale.US, v), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            AgriCard {
                Text(strings.pick("Produce Weight & Bags", "బరువు & బస్తాల మార్పిడి"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { weightInput = it },
                    label = { Text("Enter $weightUnit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Quintals", "Kg", "Tonnes", "50kg Bags", "40kg Bags (Chilli)").forEach { u ->
                        FilterChip(selected = weightUnit == u, onClick = { weightUnit = u }, label = { Text(u) })
                    }
                }
                weightMap.forEach { (k, v) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, style = MaterialTheme.typography.bodySmall)
                        Text("%.2f".format(Locale.US, v), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            AgriCard {
                Text(strings.pick("Mandi Price Equivalent", "మండి ధర సమానత్వం"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { priceInput = it },
                    label = { Text("Price (₹ per Quintal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                priceMap.forEach { (k, v) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, style = MaterialTheme.typography.bodySmall)
                        Text("₹${"%.2f".format(Locale.US, v)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GovtSchemesView(strings: BilingualStrings) {
    val context = LocalContext.current
    var scopeFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(scopeFilter) {
        AgriSmartToolsEngine.schemesDirectory.filter { scopeFilter == "ALL" || it.scope == scopeFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All", "AP" to "Andhra Pradesh", "TG" to "Telangana", "CENTRAL" to "Central Govt").forEach { (k, label) ->
                    FilterChip(selected = scopeFilter == k, onClick = { scopeFilter = k }, label = { Text(label) })
                }
            }
        }

        items(filtered, key = { it.id }) { s ->
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(
                        text = s.scope,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(s.benefitSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    s.helplineNumber?.let { phone ->
                        Button(
                            onClick = {
                                val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                context.startActivity(dial)
                            },
                            modifier = Modifier.testTag("call_helpline_${s.id}")
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Call $phone")
                        }
                    }
                    s.portalUrl?.let { url ->
                        OutlinedButton(
                            onClick = {
                                val web = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                context.startActivity(web)
                            },
                            modifier = Modifier.testTag("open_scheme_${s.id}")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.pick("Official Portal", "అధికారిక పోర్టల్"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BagTile(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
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
