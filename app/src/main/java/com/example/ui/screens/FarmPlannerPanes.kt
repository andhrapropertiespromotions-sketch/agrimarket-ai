package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AgriReferenceData
import com.example.data.AnalyticsEngine
import com.example.data.ApDistrict
import com.example.data.BestMandiFinder
import com.example.data.BuyerRequirement
import com.example.data.CommodityInfo
import com.example.data.CropCycle
import com.example.data.FarmExpense
import com.example.data.ShareFormatter
import com.example.ui.components.AgriCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegativeCrimson
import com.example.ui.theme.PositiveEmerald

// -------------------------------------------------------------------------
// Feature 4: Crop Calendar & Season Expense Tracker
// -------------------------------------------------------------------------

@Composable
fun CropCalendarAndExpensePane(
    selectedCrop: CommodityInfo,
    selectedDistrict: ApDistrict,
    latestPrice: Double,
    cropCycles: List<CropCycle>,
    farmExpenses: List<FarmExpense>,
    strings: BilingualStrings,
    onAddCropCycle: (String, String, String, String, Double, Double, String) -> Unit,
    onAdvanceCycleStatus: (String, String) -> Unit,
    onDeleteCycle: (String) -> Unit,
    onAddExpense: (String, String, Double, String, String) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    var sowingDate by remember { mutableStateOf(AgriReferenceData.todayIso()) }
    var areaStr by remember { mutableStateOf("1.5") }
    var yieldStr by remember { mutableStateOf("35") }
    var cycleSeason by remember(selectedCrop) { mutableStateOf(selectedCrop.defaultSeason) }

    var expCategory by remember { mutableStateOf("SEEDS") }
    var expAmountStr by remember { mutableStateOf("2500") }
    var expNote by remember { mutableStateOf("") }

    val cropTotalExpense = farmExpenses
        .filter { it.crop.equals(selectedCrop.name, true) }
        .sumOf { it.amount }
    val allTotalExpense = farmExpenses.sumOf { it.amount }
    val activeCycle = cropCycles.firstOrNull {
        it.crop.equals(selectedCrop.name, true) && it.status == "active"
    }
    val estYield = activeCycle?.expectedYieldQuintals ?: (yieldStr.toDoubleOrNull() ?: 30.0)
    val breakEvenPerQ = if (estYield > 0.0) cropTotalExpense / estYield else 0.0
    val projectedRevenue = estYield * latestPrice
    val projectedNet = projectedRevenue - cropTotalExpense

    val expenseCategories = listOf("SEEDS", "FERTILIZER", "PESTICIDE", "LABOR", "IRRIGATION", "MACHINERY", "OTHER")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Summary card: break-even & ROI
        item {
            AgriCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.pick("Season Break-Even (${selectedCrop.name})", "సీజన్ లాభ-నష్ట సమతౌల్యం"), style = MaterialTheme.typography.titleMedium)
                    }
                    StatusPill(
                        text = if (projectedNet >= 0) "EST PROFIT" else "AT RISK",
                        containerColor = if (projectedNet >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        contentColor = if (projectedNet >= 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Logged Cost", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${"%.0f".format(cropTotalExpense)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Break-Even", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${"%.0f".format(breakEvenPerQ)}/q", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Est. Margin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${if (projectedNet >= 0) "+" else ""}₹${"%.0f".format(projectedNet)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (projectedNet >= 0) PositiveEmerald else NegativeCrimson
                        )
                    }
                }
                Text(
                    "Based on ${"%.1f".format(estYield)} q expected yield × latest modal ₹${"%.0f".format(latestPrice)}/q • Total logged all crops: ₹${"%.0f".format(allTotalExpense)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Add Crop Cycle
        item {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(strings.pick("Add Crop Sowing Cycle", "విత్తిన పంట చక్రం నమోదు"), style = MaterialTheme.typography.titleMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("KHARIF", "RABI", "HORTICULTURAL").forEach { s ->
                        FilterChip(selected = cycleSeason == s, onClick = { cycleSeason = s }, label = { Text(s.take(6)) })
                    }
                }
                OutlinedTextField(
                    value = sowingDate,
                    onValueChange = { sowingDate = it },
                    label = { Text("Sowing Date (yyyy-MM-dd)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = areaStr,
                        onValueChange = { areaStr = it },
                        label = { Text("Area (ha)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = yieldStr,
                        onValueChange = { yieldStr = it },
                        label = { Text("Est. Yield (q)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Button(
                    onClick = {
                        val a = areaStr.toDoubleOrNull() ?: 0.0
                        val y = yieldStr.toDoubleOrNull() ?: 0.0
                        if (a > 0 && y > 0 && sowingDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                            onAddCropCycle(selectedCrop.name, selectedDistrict.name, cycleSeason, sowingDate, a, y, "")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_crop_cycle_button")
                ) {
                    Text(strings.pick("Start Crop Calendar", "పంట క్యాలెండర్ ప్రారంభించు"))
                }
            }
        }

        if (cropCycles.isNotEmpty()) {
            item { Text("Active & Past Crop Cycles (${cropCycles.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(cropCycles, key = { "cyc_${it.id}" }) { cyc ->
                val info = AgriReferenceData.commodityByName(cyc.crop)
                val daysElapsed = ((System.currentTimeMillis() / 86_400_000L) - AnalyticsEngine.parseIsoToEpochDay(cyc.sowingDate)).coerceAtLeast(0L)
                val typicalDuration = when (cyc.season) {
                    "HORTICULTURAL" -> 110L
                    "RABI" -> 125L
                    else -> 135L
                }
                val progress = (daysElapsed.toFloat() / typicalDuration.toFloat()).coerceIn(0f, 1f)
                val stage = when {
                    cyc.status != "active" -> cyc.status.uppercase()
                    progress < 0.2f -> "GERMINATION"
                    progress < 0.55f -> "VEGETATIVE"
                    progress < 0.85f -> "FLOWERING / POD"
                    else -> "HARVEST WINDOW"
                }
                val barColor = MaterialTheme.colorScheme.primary
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                AgriCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${cyc.crop} • ${cyc.season} (${cyc.district})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Sown ${cyc.sowingDate} • Day $daysElapsed/$typicalDuration • Peak ${AgriReferenceData.monthShort(info.seasonalPeakMonth)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(stage, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRoundRect(trackColor, size = size, cornerRadius = CornerRadius(6f, 6f))
                            drawRoundRect(barColor, size = Size(size.width * progress, size.height), cornerRadius = CornerRadius(6f, 6f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${"%.1f".format(cyc.areaHectares)} ha • ${"%.1f".format(cyc.expectedYieldQuintals)} q", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.weight(1f))
                        if (cyc.status == "active") {
                            OutlinedButton(onClick = { onAdvanceCycleStatus(cyc.id, "harvested") }) { Text("Harvested") }
                        }
                        IconButton(onClick = { onDeleteCycle(cyc.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete crop cycle")
                        }
                    }
                }
            }
        }

        // Log Season Expense
        item {
            AgriCard {
                Text(strings.pick("Log Farm Expense (${selectedCrop.name})", "పంట ఖర్చు నమోదు"), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    expenseCategories.forEach { cat ->
                        FilterChip(selected = expCategory == cat, onClick = { expCategory = cat }, label = { Text(cat) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = expAmountStr,
                        onValueChange = { expAmountStr = it },
                        label = { Text("Amount ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = expNote,
                        onValueChange = { expNote = it },
                        label = { Text("Note (optional)") },
                        modifier = Modifier.weight(1.4f),
                        singleLine = true
                    )
                }
                Button(
                    onClick = {
                        val amt = expAmountStr.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            onAddExpense(selectedCrop.name, expCategory, amt, AgriReferenceData.todayIso(), expNote)
                            expNote = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_expense_button")
                ) {
                    Text(strings.pick("Save Expense", "ఖర్చు సేవ్ చేయండి"))
                }
            }
        }

        if (farmExpenses.isNotEmpty()) {
            item { Text("Recent Expenses (${farmExpenses.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(farmExpenses.sortedByDescending { it.expenseDate }, key = { "exp_${it.id}" }) { exp ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${exp.category} • ${exp.crop}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${exp.expenseDate}${if (exp.notes.isNotBlank()) " • ${exp.notes}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("₹${"%.0f".format(exp.amount)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { onDeleteExpense(exp.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// Feature 8: Verified Buyer Requirements Board (Zero Fabricated Contacts)
// -------------------------------------------------------------------------

@Composable
fun BuyerRequirementsBoardPane(
    selectedCrop: CommodityInfo,
    selectedDistrict: ApDistrict,
    latestPrice: Double,
    requirements: List<BuyerRequirement>,
    strings: BilingualStrings,
    onAddRequirement: (String, String, String, Double, Double, String, String, String) -> Unit,
    onDeleteRequirement: (String) -> Unit
) {
    val context = LocalContext.current
    var companyName by remember { mutableStateOf("") }
    var reqQtyStr by remember { mutableStateOf("50") }
    var offerPriceStr by remember(latestPrice) { mutableStateOf("%.0f".format(latestPrice * 1.04)) }
    var contactRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var docVerified by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Handshake, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(strings.pick("Buyer Requirements Board", "కొనుగోలుదారుల అవసరాల బోర్డు"), style = MaterialTheme.typography.titleMedium)
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No fabricated buyers or phone numbers are shown here. Log real inquiries from mills, FPOs, or processors; mark licence checked only after you verify GST / mandi licence documents.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Mill / FPO / Buyer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reqQtyStr,
                        onValueChange = { reqQtyStr = it },
                        label = { Text("Qty Needed (q)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = offerPriceStr,
                        onValueChange = { offerPriceStr = it },
                        label = { Text("Offer ₹/q") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = contactRef,
                    onValueChange = { contactRef = it },
                    label = { Text("Verified Contact / Licence / GST Ref") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Quality / moisture terms (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !docVerified,
                        onClick = { docVerified = false },
                        label = { Text("Pending Admin") }
                    )
                    FilterChip(
                        selected = docVerified,
                        onClick = { docVerified = true },
                        label = { Text("Doc Checked") },
                        leadingIcon = if (docVerified) {
                            { Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
                Button(
                    onClick = {
                        val qty = reqQtyStr.toDoubleOrNull() ?: 0.0
                        val price = offerPriceStr.toDoubleOrNull() ?: 0.0
                        if (companyName.trim().length >= 2 && qty > 0 && price > 0 && contactRef.trim().length >= 3) {
                            onAddRequirement(
                                companyName.trim(),
                                selectedCrop.name,
                                selectedDistrict.name,
                                qty,
                                price,
                                contactRef.trim(),
                                if (docVerified) "VERIFIED_BY_USER_DOC" else "PENDING_ADMIN",
                                notes.trim()
                            )
                            companyName = ""
                            contactRef = ""
                            notes = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_buyer_requirement_button")
                ) {
                    Text(strings.pick("Save Buyer Inquiry", "కొనుగోలుదారు అభ్యర్థన సేవ్"))
                }
            }
        }

        if (requirements.isEmpty()) {
            item {
                AgriCard {
                    Text(
                        "No real buyer inquiries saved yet. Once you log one from an FPO, rice/chilli mill, or processor, we automatically compute a Match Score (price, distance, quantity fit & verification status).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item {
                Text("Saved Buyer Matches (${requirements.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(requirements, key = { "buyer_${it.id}" }) { req ->
                val buyerDist = AgriReferenceData.districtByName(req.district)
                val km = BestMandiFinder.haversineKm(
                    selectedDistrict.latitude, selectedDistrict.longitude,
                    buyerDist.latitude, buyerDist.longitude
                )
                val priceRatio = if (latestPrice > 0.0) (req.offeredPricePerQuintal / latestPrice).coerceIn(0.0, 1.0) else 0.7
                val distScore = (1.0 - (km / 400.0)).coerceIn(0.0, 1.0)
                val qtyFit = (req.requiredQtyQuintals / 50.0).coerceIn(0.2, 1.0)
                val historyScore = if (req.verificationStatus == "VERIFIED_BY_USER_DOC") 0.95 else 0.45
                val matchScore = AnalyticsEngine.calculateMatchScore(priceRatio, distScore, qtyFit, historyScore)
                val verified = req.verificationStatus == "VERIFIED_BY_USER_DOC"

                AgriCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.companyName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${req.crop} • ${req.district} (~${"%.0f".format(km)} km) • ${"%.0f".format(req.requiredQtyQuintals)} q",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = "Match ${"%.0f".format(matchScore)}%",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Offer ₹${"%.0f".format(req.offeredPricePerQuintal)}/q", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Ref: ${req.contactRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = if (verified) "DOC CHECKED" else "PENDING ADMIN",
                            containerColor = if (verified) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = if (verified) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = {
                            ShareFormatter.launchShareSheet(
                                context,
                                "Buyer Requirement: ${req.companyName}",
                                "Buyer: ${req.companyName}\nCrop: ${req.crop} (${req.district})\nQty: ${"%.0f".format(req.requiredQtyQuintals)} q @ ₹${"%.0f".format(req.offeredPricePerQuintal)}/q\nMatch Score: ${"%.0f".format(matchScore)}%\nVerification: ${req.verificationStatus}"
                            )
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share buyer inquiry")
                        }
                        IconButton(onClick = { onDeleteRequirement(req.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete buyer inquiry")
                        }
                    }
                }
            }
        }
    }
}
