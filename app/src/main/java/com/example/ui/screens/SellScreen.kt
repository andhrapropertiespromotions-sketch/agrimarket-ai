package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.example.data.AgriReferenceData
import com.example.data.AnalyticsEngine
import com.example.data.ApDistrict
import com.example.data.CommodityInfo
import com.example.data.InsuranceDraft
import com.example.data.ProduceListing
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Share
import com.example.data.BuyerRequirement
import com.example.data.CropCycle
import com.example.data.FarmExpense
import com.example.data.ShareFormatter
import com.example.ui.components.AgriCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.PositiveEmerald

@Composable
fun SellScreen(
    selectedCrop: CommodityInfo,
    selectedDistrict: ApDistrict,
    latestPrice: Double,
    listings: List<ProduceListing>,
    insuranceDrafts: List<InsuranceDraft>,
    buyerRequirements: List<BuyerRequirement> = emptyList(),
    cropCycles: List<CropCycle> = emptyList(),
    farmExpenses: List<FarmExpense> = emptyList(),
    strings: BilingualStrings,
    onCreateListing: (String, String, Double, Double, String, String) -> Unit,
    onAdvanceListingStatus: (String, String) -> Unit,
    onDeleteListing: (String) -> Unit,
    onAddBuyerRequirement: (String, String, String, Double, Double, String, String, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteBuyerRequirement: (String) -> Unit = {},
    onAddCropCycle: (String, String, String, String, Double, Double, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onAdvanceCropCycleStatus: (String, String) -> Unit = { _, _ -> },
    onDeleteCropCycle: (String) -> Unit = {},
    onAddFarmExpense: (String, String, Double, String, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteFarmExpense: (String) -> Unit = {},
    onSaveInsuranceDraft: (String, String, String, Double) -> Unit,
    onDeleteInsuranceDraft: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = strings.pick("Direct Sell & Farm Plan", "నేరుగా విక్రయం & పంట ప్రణాళిక"),
                subtitle = strings.pick("Profit, listings, buyers, season calendar & PMFBY", "లాభం, లిస్టింగ్, కొనుగోలుదారులు, సీజన్ & బీమా")
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 5),
                    icon = {}
                ) { Text(strings.pick("Profit", "లాభం"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 5),
                    icon = {}
                ) { Text(strings.pick("Sell", "లిస్టింగ్"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                SegmentedButton(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 5),
                    icon = {}
                ) { Text(strings.pick("Buyers", "కొనుగోలు"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                SegmentedButton(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    shape = SegmentedButtonDefaults.itemShape(3, 5),
                    icon = {}
                ) { Text(strings.pick("Season", "సీజన్"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                SegmentedButton(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    shape = SegmentedButtonDefaults.itemShape(4, 5),
                    icon = {}
                ) { Text(strings.pick("PMFBY", "బీమా"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
            }
        }

        when (selectedTab) {
            0 -> ProfitAndStoragePane(selectedCrop, selectedDistrict, latestPrice, strings)
            1 -> ListingsAndStorageGuidePane(
                selectedCrop, selectedDistrict, latestPrice, listings, strings,
                onCreateListing, onAdvanceListingStatus, onDeleteListing
            )
            2 -> BuyerRequirementsBoardPane(
                selectedCrop = selectedCrop,
                selectedDistrict = selectedDistrict,
                latestPrice = latestPrice,
                requirements = buyerRequirements,
                strings = strings,
                onAddRequirement = onAddBuyerRequirement,
                onDeleteRequirement = onDeleteBuyerRequirement
            )
            3 -> CropCalendarAndExpensePane(
                selectedCrop = selectedCrop,
                selectedDistrict = selectedDistrict,
                latestPrice = latestPrice,
                cropCycles = cropCycles,
                farmExpenses = farmExpenses,
                strings = strings,
                onAddCropCycle = onAddCropCycle,
                onAdvanceCycleStatus = onAdvanceCropCycleStatus,
                onDeleteCycle = onDeleteCropCycle,
                onAddExpense = onAddFarmExpense,
                onDeleteExpense = onDeleteFarmExpense
            )
            else -> InsurancePrepPane(
                selectedCrop, selectedDistrict, insuranceDrafts, strings,
                onSaveInsuranceDraft, onDeleteInsuranceDraft
            )
        }
    }
}

@Composable
private fun ProfitAndStoragePane(
    selectedCrop: CommodityInfo,
    selectedDistrict: ApDistrict,
    latestPrice: Double,
    strings: BilingualStrings
) {
    val context = LocalContext.current
    var qtyStr by remember { mutableStateOf("20") }
    var mandiPriceStr by remember(latestPrice) { mutableStateOf("%.0f".format(latestPrice)) }
    var directPriceStr by remember(latestPrice) { mutableStateOf("%.0f".format(latestPrice * 1.05)) }
    var commPctStr by remember { mutableStateOf("6") }
    var cultCostStr by remember { mutableStateOf("30000") }

    var laterPriceStr by remember(latestPrice) { mutableStateOf("%.0f".format(latestPrice * 1.12)) }
    var spoilageStr by remember { mutableStateOf("3") }
    var storageCostStr by remember { mutableStateOf("1800") }

    val qty = qtyStr.toDoubleOrNull() ?: 20.0
    val mandiRes = AnalyticsEngine.calculateProfit(
        pricePerQuintal = mandiPriceStr.toDoubleOrNull() ?: 0.0,
        quantityQuintals = qty,
        commissionPct = commPctStr.toDoubleOrNull() ?: 0.0,
        marketFee = 0.0,
        transport = 1000.0,
        packing = 600.0,
        storage = 0.0,
        cultivationCost = cultCostStr.toDoubleOrNull() ?: 0.0
    )
    val directRes = AnalyticsEngine.calculateProfit(
        pricePerQuintal = directPriceStr.toDoubleOrNull() ?: 0.0,
        quantityQuintals = qty,
        commissionPct = 0.0,
        marketFee = 0.0,
        transport = 2500.0,
        packing = 800.0,
        storage = 0.0,
        cultivationCost = cultCostStr.toDoubleOrNull() ?: 0.0
    )
    val storeRes = AnalyticsEngine.calculateStoreOrSell(
        todayPrice = mandiPriceStr.toDoubleOrNull() ?: 0.0,
        todayQty = qty,
        expectedLaterPrice = laterPriceStr.toDoubleOrNull() ?: 0.0,
        spoilagePct = spoilageStr.toDoubleOrNull() ?: 0.0,
        storageCost = storageCostStr.toDoubleOrNull() ?: 0.0,
        extraTransport = 500.0
    )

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
                    Text(strings.pick("Net Profit Comparison (${selectedCrop.name})", "లాభ పోలిక (${selectedCrop.teluguName})"), style = MaterialTheme.typography.titleMedium)
                    IconButton(
                        onClick = {
                            val body = ShareFormatter.profitReportText(
                                cropName = selectedCrop.name,
                                districtName = selectedDistrict.name,
                                qtyQuintals = qty,
                                mandiNet = mandiRes.netIncome,
                                mandiProfit = mandiRes.profit,
                                directNet = directRes.netIncome,
                                directProfit = directRes.profit
                            )
                            ShareFormatter.launchShareSheet(context, "Share Profit Comparison", body)
                        },
                        modifier = Modifier.testTag("share_profit_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share profit comparison")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty (q)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = commPctStr, onValueChange = { commPctStr = it }, label = { Text("Mandi Comm %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = cultCostStr, onValueChange = { cultCostStr = it }, label = { Text("Cult. Cost ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mandiPriceStr, onValueChange = { mandiPriceStr = it }, label = { Text("Intermediary ₹/q") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = directPriceStr, onValueChange = { directPriceStr = it }, label = { Text("Direct Buyer ₹/q") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
                HorizontalDivider()
                CompareRow("Gross Value", mandiRes.gross, directRes.gross)
                CompareRow("Commission", mandiRes.commissionAmount, directRes.commissionAmount)
                CompareRow("Transport + Load", mandiRes.transport + mandiRes.packing, directRes.transport + directRes.packing)
                CompareRow("Net Income", mandiRes.netIncome, directRes.netIncome, bold = true)
                CompareRow("Est. Profit", mandiRes.profit, directRes.profit, bold = true)
                val diff = directRes.profit - mandiRes.profit
                Surface(
                    color = if (diff >= 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (diff >= 0) "Direct selling earns ₹${"%.0f".format(diff)} more after estimated costs."
                        else "Intermediary mandi nets ₹${"%.0f".format(-diff)} more after direct transport.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        item {
            AgriCard {
                Text(strings.pick("Store or Sell Calculator (7-Day)", "నిల్వ లేదా విక్రయం లెక్కింపు"), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = laterPriceStr, onValueChange = { laterPriceStr = it }, label = { Text("Later ₹/q") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = spoilageStr, onValueChange = { spoilageStr = it }, label = { Text("Loss %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = storageCostStr, onValueChange = { storageCostStr = it }, label = { Text("Storage ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
                Text("Sell Now: ₹${"%.0f".format(storeRes.sellNowValue)}  •  Store Later: ₹${"%.0f".format(storeRes.storeLaterValue)}", style = MaterialTheme.typography.labelMedium)
                Text(storeRes.recommendation, style = MaterialTheme.typography.bodySmall, color = PositiveEmerald, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CompareRow(label: String, mandiVal: Double, directVal: Double, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.2f))
        Text("₹${"%.0f".format(mandiVal)}", style = MaterialTheme.typography.labelMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
        Text("₹${"%.0f".format(directVal)}", style = MaterialTheme.typography.labelMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ListingsAndStorageGuidePane(
    selectedCrop: CommodityInfo,
    selectedDistrict: ApDistrict,
    latestPrice: Double,
    listings: List<ProduceListing>,
    strings: BilingualStrings,
    onCreateListing: (String, String, Double, Double, String, String) -> Unit,
    onAdvanceListingStatus: (String, String) -> Unit,
    onDeleteListing: (String) -> Unit
) {
    val context = LocalContext.current
    var qtyStr by remember { mutableStateOf("25") }
    var priceStr by remember(latestPrice) { mutableStateOf("%.0f".format(latestPrice * 1.04)) }
    var grade by remember { mutableStateOf("A") }
    var notes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Text(strings.pick("Publish Produce Listing", "పంట విక్రయ లిస్టింగ్ నమోదు"), style = MaterialTheme.typography.titleMedium)
                Text(
                    "Buyer contacts are never fabricated. Real industry buyers require admin verification before a trusted badge is issued.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty (q)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = priceStr, onValueChange = { priceStr = it }, label = { Text("Ask ₹/q") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("A", "B", "C", "FAQ").forEach { g ->
                        FilterChip(selected = grade == g, onClick = { grade = g }, label = { Text("Grade $g") })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Harvest & moisture note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        val q = qtyStr.toDoubleOrNull() ?: 0.0
                        val p = priceStr.toDoubleOrNull() ?: 0.0
                        if (q > 0 && p > 0) {
                            onCreateListing(selectedCrop.name, selectedDistrict.name, q, p, grade, notes)
                            notes = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_listing_button")
                ) {
                    Text(strings.pick("Post Listing", "లిస్టింగ్ ప్రచురించు"))
                }
            }
        }

        if (listings.isNotEmpty()) {
            item { Text("Your Active & Past Listings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(listings, key = { it.id }) { item ->
                val terminal = item.status == "sold" || item.status == "closed"
                AgriCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.crop} • Grade ${item.grade} (${item.district})", style = MaterialTheme.typography.titleSmall)
                            Text("${"%.1f".format(item.quantityQuintals)} q @ ₹${"%.0f".format(item.expectedPrice)}/q", style = MaterialTheme.typography.labelMedium)
                        }
                        StatusPill(
                            text = item.status.uppercase(),
                            containerColor = if (terminal) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (terminal) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (item.status == "open") {
                            OutlinedButton(onClick = { onAdvanceListingStatus(item.id, "reserved") }) { Text("Reserve") }
                            Button(onClick = { onAdvanceListingStatus(item.id, "sold") }) { Text("Mark Sold") }
                        } else if (item.status == "reserved") {
                            Button(onClick = { onAdvanceListingStatus(item.id, "sold") }) { Text("Mark Sold") }
                            OutlinedButton(onClick = { onAdvanceListingStatus(item.id, "closed") }) { Text("Close") }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = {
                            ShareFormatter.launchShareSheet(
                                context,
                                "Produce Listing: ${item.crop}",
                                ShareFormatter.listingCardText(item)
                            )
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share listing")
                        }
                        IconButton(onClick = { onDeleteListing(item.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete listing")
                        }
                    }
                }
            }
        }

        item {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(strings.pick("Harvesting & Storage Guide", "కోత & నిల్వ మార్గదర్శకాలు"), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    if (strings.isTelugu) selectedCrop.harvestSignTe else "Harvest Sign: ${selectedCrop.harvestSign}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (strings.isTelugu) selectedCrop.preservationAdviceTe else "Preservation: ${selectedCrop.preservationAdvice}",
                    style = MaterialTheme.typography.bodySmall
                )
                HorizontalDivider()
                AgriReferenceData.storageTypesGuide.forEach { sf ->
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("${sf.name} — ${sf.type}", style = MaterialTheme.typography.titleSmall)
                        Text("${sf.district} • ${sf.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun InsurancePrepPane(
    selectedCrop: CommodityInfo,
    selectedDistrict: ApDistrict,
    drafts: List<InsuranceDraft>,
    strings: BilingualStrings,
    onSaveDraft: (String, String, String, Double) -> Unit,
    onDeleteDraft: (String) -> Unit
) {
    val context = LocalContext.current
    var season by remember(selectedCrop) { mutableStateOf(selectedCrop.defaultSeason) }
    var areaStr by remember { mutableStateOf("2.0") }

    val area = areaStr.toDoubleOrNull() ?: 0.0
    val sumInsured = selectedCrop.sumInsuredPerHa * area
    val capRate = when (season) {
        "KHARIF" -> 0.02
        "RABI" -> 0.015
        else -> 0.05
    }
    val estPremium = sumInsured * capRate

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Text(strings.pick("PMFBY Crop Insurance Prep", "PMFBY పంట బీమా తయారీ"), style = MaterialTheme.typography.titleMedium)
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Your details are prepared locally & in your cloud account. The application is NOT yet submitted — submit officially on pmfby.gov.in.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text("Crop: ${selectedCrop.name} • District: ${selectedDistrict.name}", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("KHARIF" to "Kharif (2%)", "RABI" to "Rabi (1.5%)", "HORTICULTURAL" to "Hort. (5%)").forEach { (key, label) ->
                        FilterChip(selected = season == key, onClick = { season = key }, label = { Text(label) })
                    }
                }
                OutlinedTextField(
                    value = areaStr,
                    onValueChange = { areaStr = it },
                    label = { Text("Insured Area (Hectares)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text("Indicative Sum Insured: ₹${"%.0f".format(sumInsured)} • Capped Farmer Share: ₹${"%.0f".format(estPremium)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { if (area > 0) onSaveDraft(selectedCrop.name, selectedDistrict.name, season, area) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_insurance_draft_button")
                    ) { Text("Prepare Draft") }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://pmfby.gov.in"))
                            context.startActivity(intent)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_pmfby_portal_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PMFBY Portal")
                    }
                }
            }
        }

        if (drafts.isNotEmpty()) {
            item { Text("Prepared Drafts (${drafts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(drafts, key = { it.id }) { d ->
                AgriCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${d.crop} • ${d.season} (${d.district})", style = MaterialTheme.typography.titleSmall)
                            Text("${"%.2f".format(d.areaHectares)} ha • Est. Premium ₹${"%.0f".format(d.estimatedPremium)} (NOT submitted)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteDraft(d.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete draft")
                        }
                    }
                }
            }
        }
    }
}
