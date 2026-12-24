package com.example.ui.procurement

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.procurement.CommodityAggregate
import com.example.data.procurement.DistrictAggregate
import com.example.data.procurement.ProcurementCsvParser
import com.example.data.procurement.ProcurementDataset
import com.example.data.procurement.ProcurementSeasonGroup
import com.example.data.procurement.SeasonAggregate
import com.example.ui.components.AgriCard
import com.example.ui.components.KpiTile
import com.example.ui.components.ProvenanceNotice
import com.example.ui.components.StatusPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A. APMARKFED Procurement Dashboard
 */
@Composable
fun ProcurementDashboardPane(
    dataset: ProcurementDataset,
    strings: BilingualStrings,
    onNavigateTab: (Int) -> Unit
) {
    val ov = dataset.overview
    val syncTime = rememberSyncLabel(dataset.lastSyncEpochMs)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("proc_dashboard_list")
    ) {
        item {
            AgriCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            strings.pick("APMARKFED Procurement Overview", "APMARKFED సేకరణ సమీక్ష"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "${strings.pick("Period", "కాలం")}: ${ov.reportingPeriod}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Text(
                            "${strings.pick("Last sync", "చివరి సింక్")}: $syncTime",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                    StatusPill(
                        text = if (dataset.isOfflineFallback) strings.pick("Offline", "ఆఫ్‌లైన్") else strings.pick("Verified", "ధృవీకృతం"),
                        containerColor = if (dataset.isOfflineFallback) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primary,
                        contentColor = if (dataset.isOfflineFallback) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        item {
            Text(
                strings.pick("Season-wise Procurement (${ov.seasonWiseRecordCount} unique rows)", "సీజన్ వారీ సేకరణ (${ov.seasonWiseRecordCount} ప్రత్యేక రికార్డులు)"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiTile(
                    label = strings.procTotalQty,
                    value = "${ProcurementCsvParser.formatQty(ov.seasonWiseQtyMts)} MT",
                    subtitle = "${ov.seasonCount} ${strings.pick("seasons", "సీజన్లు")}",
                    icon = Icons.Rounded.Scale,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = strings.procAmount,
                    value = ProcurementCsvParser.formatRupeesCompact(ov.seasonWiseAmountRs),
                    subtitle = strings.pick("Season-wise value", "సీజన్ విలువ"),
                    icon = Icons.Rounded.CurrencyRupee,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiTile(
                    label = strings.procFarmers,
                    value = ProcurementCsvParser.formatCount(ov.seasonWiseFarmerParticipations),
                    subtitle = strings.pick("Row participations*", "రికార్డు భాగస్వామ్యాలు*"),
                    icon = Icons.Rounded.Groups,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = strings.procDistrictsCommodities,
                    value = "${ov.seasonWiseDistrictCount} / ${ov.commodityCount}",
                    subtitle = strings.pick("Districts / Crops", "జిల్లాలు / పంటలు"),
                    icon = Icons.Rounded.LocationCity,
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        strings.pick("RBK-wise Farmer Dataset Coverage", "RBK వారీ రైతు డేటా పరిధి"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    StatusPill(
                        text = strings.pick("Separate cut", "ప్రత్యేక విభాగం"),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiniStat(strings.pick("Districts", "జిల్లాలు"), "${ov.rbkDistrictCount}")
                    MiniStat(strings.pick("Mandals", "మండలాలు"), "${ov.mandalCount}")
                    MiniStat(strings.pick("RBKs", "RBK లు"), ProcurementCsvParser.formatCount(ov.uniqueRbkCount.toLong()))
                    MiniStat(strings.pick("Qty (MT)", "పరిమాణం"), ProcurementCsvParser.formatQty(ov.rbkQtyMts))
                }
                Text(
                    "${strings.pick("Period", "కాలం")}: ${ov.rbkReportingPeriod} • ${ProcurementCsvParser.formatCount(ov.rbkFarmerParticipations)} ${strings.pick("farmer-RBK participations", "రైతు-RBK భాగస్వామ్యాలు")} • ${ProcurementCsvParser.formatRupeesCompact(ov.rbkAmountRs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            AgriCard {
                Text(
                    strings.pick("Kharif vs Rabi Share (Season-wise)", "ఖరీఫ్ vs రబీ వాటా (సీజన్ వారీ)"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                KharifRabiDonutChart(
                    kharifQty = dataset.kharifSeasonQtyMts,
                    rabiQty = dataset.rabiSeasonQtyMts,
                    kharifLabel = strings.pick("Kharif", "ఖరీఫ్"),
                    rabiLabel = strings.pick("Rabi", "రబీ")
                )
            }
        }

        item {
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        strings.pick("Top 5 Districts by Quantity", "అగ్ర 5 జిల్లాలు (పరిమాణం)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onNavigateTab(2) },
                        label = { Text(strings.pick("View all", "అన్నీ చూడండి")) },
                        modifier = Modifier.testTag("proc_dash_view_districts")
                    )
                }
                val top5 = dataset.districtAggregates.take(5)
                val maxQty = top5.maxOfOrNull { it.qtyMts } ?: 1.0
                top5.forEach { d ->
                    HorizontalBarRow(
                        label = "#${d.rank} ${d.district}",
                        valueText = "${ProcurementCsvParser.formatQty(d.qtyMts)} MT",
                        fraction = (d.qtyMts / maxQty).toFloat().coerceIn(0f, 1f),
                        barColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        strings.pick("Top 5 Commodities", "అగ్ర 5 పంటలు"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onNavigateTab(5) },
                        label = { Text(strings.pick("Analyze", "విశ్లేషణ")) },
                        modifier = Modifier.testTag("proc_dash_view_commodities")
                    )
                }
                val top5 = dataset.commodityAggregates.take(5)
                val maxQty = top5.maxOfOrNull { it.qtyMts } ?: 1.0
                top5.forEach { c ->
                    HorizontalBarRow(
                        label = "#${c.rank} ${c.commodity}",
                        valueText = "${ProcurementCsvParser.formatQty(c.qtyMts)} MT (${"%.1f".format(Locale.US, c.sharePct)}%)",
                        fraction = (c.qtyMts / maxQty).toFloat().coerceIn(0f, 1f),
                        barColor = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        item {
            ProvenanceNotice(
                text = strings.pick(
                    "*Aggregation rule: ${ov.duplicatesRemoved} duplicate season-wise rows were removed on import. Season-wise and RBK-wise are separate reporting cuts and are never summed together. Farmer counts represent summed row participations across commodities/seasons.",
                    "*గమనిక: ${ov.duplicatesRemoved} డూప్లికేట్ సీజన్ వారీ రికార్డులు తొలగించబడ్డాయి. సీజన్ వారీ మరియు RBK వారీ డేటా వేర్వేరు విభాగాలు; వాటిని కలిపి లెక్కించకూడదు. రైతు సంఖ్యలు రికార్డు వారీ భాగస్వామ్యాలను చూపుతాయి."
                )
            )
        }
    }
}

/**
 * B. Season-wise Procurement (Kharif vs Rabi + Commodity breakdown)
 */
@Composable
fun ProcurementSeasonalPane(
    dataset: ProcurementDataset,
    selectedGroup: ProcurementSeasonGroup,
    strings: BilingualStrings,
    onSelectGroup: (ProcurementSeasonGroup) -> Unit
) {
    val visibleAggs = dataset.seasonAggregates.filter {
        selectedGroup == ProcurementSeasonGroup.ALL || it.seasonGroup == selectedGroup.name
    }
    val visibleRecords = dataset.seasonRecords.filter {
        selectedGroup == ProcurementSeasonGroup.ALL || it.seasonGroup == selectedGroup.name
    }
    val commodityTotals = visibleRecords
        .groupBy { it.commodity }
        .map { (name, rows) -> name to rows.sumOf { it.qtyMts } }
        .sortedByDescending { it.second }
        .take(8)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("proc_seasonal_list")
    ) {
        item {
            SeasonGroupFilterRow(selectedGroup = selectedGroup, strings = strings, onSelectGroup = onSelectGroup)
        }

        item {
            AgriCard {
                Text(
                    strings.pick("Kharif vs Rabi Comparison", "ఖరీఫ్ vs రబీ పోలిక"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiTile(
                        label = strings.pick("Kharif Qty", "ఖరీఫ్ పరిమాణం"),
                        value = "${ProcurementCsvParser.formatQty(dataset.kharifSeasonQtyMts)} MT",
                        subtitle = "${ProcurementCsvParser.formatCount(dataset.kharifFarmerParticipations)} ${strings.pick("participations", "భాగస్వామ్యాలు")}",
                        icon = Icons.Rounded.CalendarMonth,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = strings.pick("Rabi Qty", "రబీ పరిమాణం"),
                        value = "${ProcurementCsvParser.formatQty(dataset.rabiSeasonQtyMts)} MT",
                        subtitle = "${ProcurementCsvParser.formatCount(dataset.rabiFarmerParticipations)} ${strings.pick("participations", "భాగస్వామ్యాలు")}",
                        icon = Icons.Rounded.CalendarMonth,
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            AgriCard {
                Text(
                    strings.pick("Quantity by Season (MTs)", "సీజన్ వారీ పరిమాణం (MTs)"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                SeasonBarChart(aggregates = visibleAggs)
            }
        }

        item {
            AgriCard {
                Text(
                    strings.pick("Commodity Comparison (${selectedGroup.labelEn})", "పంటల పోలిక (${if (strings.isTelugu) selectedGroup.labelTe else selectedGroup.labelEn})"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                val maxVal = commodityTotals.maxOfOrNull { it.second } ?: 1.0
                commodityTotals.forEach { (crop, qty) ->
                    HorizontalBarRow(
                        label = crop,
                        valueText = "${ProcurementCsvParser.formatQty(qty)} MT",
                        fraction = (qty / maxVal).toFloat().coerceIn(0f, 1f),
                        barColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        items(visibleAggs, key = { it.season }) { agg ->
            SeasonAggregateCard(agg = agg, strings = strings)
        }
    }
}

/**
 * C. District-wise Procurement
 */
@Composable
fun ProcurementDistrictPane(
    dataset: ProcurementDataset,
    districts: List<DistrictAggregate>,
    selectedCommodity: String,
    selectedSeasonGroup: ProcurementSeasonGroup,
    strings: BilingualStrings,
    onSelectCommodity: (String) -> Unit,
    onSelectSeasonGroup: (ProcurementSeasonGroup) -> Unit
) {
    val allCommodities = listOf("ALL") + dataset.commodityAggregates.map { it.commodity }
    val maxQty = districts.maxOfOrNull { it.qtyMts } ?: 1.0

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("proc_districts_list")
    ) {
        item {
            SeasonGroupFilterRow(selectedGroup = selectedSeasonGroup, strings = strings, onSelectGroup = onSelectSeasonGroup)
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allCommodities.forEach { crop ->
                    FilterChip(
                        selected = selectedCommodity == crop,
                        onClick = { onSelectCommodity(crop) },
                        label = { Text(if (crop == "ALL") strings.pick("All Crops", "అన్ని పంటలు") else crop) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("proc_dist_crop_${crop.lowercase(Locale.US).replace(" ", "_")}")
                    )
                }
            }
        }
        item {
            if (districts.isNotEmpty()) {
                AgriCard {
                    Text(
                        strings.pick("District Ranking (${districts.size} districts)", "జిల్లాల ర్యాంకింగ్ (${districts.size} జిల్లాలు)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    districts.take(8).forEach { d ->
                        HorizontalBarRow(
                            label = "#${d.rank} ${d.district}",
                            valueText = "${ProcurementCsvParser.formatQty(d.qtyMts)} MT",
                            fraction = (d.qtyMts / maxQty).toFloat().coerceIn(0f, 1f),
                            barColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        if (districts.isEmpty()) {
            item {
                EmptyProcurementState(
                    icon = Icons.Rounded.Map,
                    title = strings.pick("No districts match this filter", "ఈ ఫిల్టర్‌కు జిల్లాలు లేవు"),
                    subtitle = strings.pick("Try switching crop or season filter to All.", "పంట లేదా సీజన్ ఫిల్టర్‌ను మార్చండి.")
                )
            }
        } else {
            items(districts, key = { it.district }) { d ->
                AgriCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                text = "#${d.rank}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Column {
                                Text(d.district, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${d.commodityCount} ${strings.pick("crops", "పంటలు")} • ${d.seasonCount} ${strings.pick("seasons", "సీజన్లు")}" +
                                        if (d.rbkCount > 0) " • ${d.rbkCount} RBKs" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            "${"%.1f".format(Locale.US, d.sharePct)}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MiniStat(strings.procTotalQty, "${ProcurementCsvParser.formatQty(d.qtyMts)} MT")
                        MiniStat(strings.procFarmers, ProcurementCsvParser.formatCount(d.farmerParticipations))
                        MiniStat(strings.procAmount, ProcurementCsvParser.formatRupeesCompact(d.amountRs))
                    }
                }
            }
        }
    }
}

/**
 * F. Commodity Analysis
 */
@Composable
fun ProcurementCommodityPane(
    dataset: ProcurementDataset,
    strings: BilingualStrings
) {
    val commodities = dataset.commodityAggregates
    val maxQty = commodities.maxOfOrNull { it.qtyMts } ?: 1.0

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("proc_commodities_list")
    ) {
        item {
            AgriCard {
                Text(
                    strings.pick("Crop-wise Distribution (Kharif vs Rabi)", "పంట వారీ పంపిణీ (ఖరీఫ్ vs రబీ)"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(MaterialTheme.colorScheme.primary, strings.pick("Kharif", "ఖరీఫ్"))
                    LegendDot(MaterialTheme.colorScheme.secondary, strings.pick("Rabi", "రబీ"))
                }
                Spacer(Modifier.height(4.dp))
                commodities.take(10).forEach { c ->
                    CommoditySplitBarRow(commodity = c, maxTotal = maxQty)
                }
            }
        }

        items(commodities, key = { it.commodity }) { c ->
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Agriculture, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Column {
                            Text("#${c.rank} ${c.commodity}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${c.districtCount} ${strings.pick("districts", "జిల్లాలు")} • ${c.seasonCount} ${strings.pick("seasons", "సీజన్లు")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(
                        text = "${"%.1f".format(Locale.US, c.sharePct)}%",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat(strings.procTotalQty, "${ProcurementCsvParser.formatQty(c.qtyMts)} MT")
                    MiniStat(strings.pick("Kharif", "ఖరీఫ్"), ProcurementCsvParser.formatQty(c.kharifQtyMts))
                    MiniStat(strings.pick("Rabi", "రబీ"), ProcurementCsvParser.formatQty(c.rabiQtyMts))
                    MiniStat(strings.procAmount, ProcurementCsvParser.formatRupeesCompact(c.amountRs))
                }
                Text(
                    "${strings.pick("Farmer participations", "రైతు భాగస్వామ్యాలు")}: ${ProcurementCsvParser.formatCount(c.farmerParticipations)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SeasonGroupFilterRow(
    selectedGroup: ProcurementSeasonGroup,
    strings: BilingualStrings,
    onSelectGroup: (ProcurementSeasonGroup) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ProcurementSeasonGroup.entries.forEach { grp ->
            FilterChip(
                selected = selectedGroup == grp,
                onClick = { onSelectGroup(grp) },
                label = { Text(if (strings.isTelugu) grp.labelTe else grp.labelEn) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("proc_season_chip_${grp.name.lowercase(Locale.US)}")
            )
        }
    }
}

@Composable
private fun SeasonAggregateCard(agg: SeasonAggregate, strings: BilingualStrings) {
    AgriCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(agg.season, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            StatusPill(
                text = agg.seasonGroup,
                containerColor = if (agg.seasonGroup == "KHARIF") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (agg.seasonGroup == "KHARIF") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MiniStat(strings.procTotalQty, "${ProcurementCsvParser.formatQty(agg.qtyMts)} MT")
            MiniStat(strings.procFarmers, ProcurementCsvParser.formatCount(agg.farmerParticipations))
            MiniStat(strings.procAmount, ProcurementCsvParser.formatRupeesCompact(agg.amountRs))
            MiniStat(strings.pick("Rows", "రికార్డులు"), "${agg.recordCount}")
        }
    }
}

@Composable
private fun KharifRabiDonutChart(
    kharifQty: Double,
    rabiQty: Double,
    kharifLabel: String,
    rabiLabel: String
) {
    val total = (kharifQty + rabiQty).coerceAtLeast(0.001)
    val kharifPct = ((kharifQty / total) * 100.0).toFloat()
    val rabiPct = 100f - kharifPct
    val kharifColor = MaterialTheme.colorScheme.primary
    val rabiColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(112.dp)) {
            Canvas(modifier = Modifier.size(112.dp)) {
                val stroke = 20.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke)
                )
                val kharifSweep = (kharifPct / 100f) * 360f
                drawArc(
                    color = kharifColor,
                    startAngle = -90f,
                    sweepAngle = kharifSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                drawArc(
                    color = rabiColor,
                    startAngle = -90f + kharifSweep,
                    sweepAngle = 360f - kharifSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    ProcurementCsvParser.formatQty(kharifQty + rabiQty),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text("MTs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            LegendValueRow(kharifColor, kharifLabel, "${ProcurementCsvParser.formatQty(kharifQty)} MT (${"%.1f".format(Locale.US, kharifPct)}%)")
            LegendValueRow(rabiColor, rabiLabel, "${ProcurementCsvParser.formatQty(rabiQty)} MT (${"%.1f".format(Locale.US, rabiPct)}%)")
        }
    }
}

@Composable
private fun SeasonBarChart(aggregates: List<SeasonAggregate>) {
    if (aggregates.isEmpty()) return
    val maxQty = aggregates.maxOfOrNull { it.qtyMts }?.coerceAtLeast(1.0) ?: 1.0
    val kharifColor = MaterialTheme.colorScheme.primary
    val rabiColor = MaterialTheme.colorScheme.secondary

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val count = aggregates.size.coerceAtLeast(1)
            val gap = 12.dp.toPx()
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8f)
            aggregates.forEachIndexed { idx, agg ->
                val ratio = (agg.qtyMts / maxQty).toFloat().coerceIn(0.02f, 1f)
                val barHeight = size.height * ratio
                val left = idx * (barWidth + gap)
                val top = size.height - barHeight
                drawRoundRect(
                    color = if (agg.seasonGroup == "KHARIF") kharifColor else rabiColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            aggregates.forEach { agg ->
                Text(
                    agg.season.replace("Kharif-", "K").replace("Rabi ", "R"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun HorizontalBarRow(
    label: String,
    valueText: String,
    fraction: Float,
    barColor: Color
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            drawRect(color = trackColor, size = size)
            drawRect(color = barColor, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height))
        }
    }
}

@Composable
private fun CommoditySplitBarRow(commodity: CommodityAggregate, maxTotal: Double) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val kharifColor = MaterialTheme.colorScheme.primary
    val rabiColor = MaterialTheme.colorScheme.secondary
    val kFrac = (commodity.kharifQtyMts / maxTotal).toFloat().coerceIn(0f, 1f)
    val rFrac = (commodity.rabiQtyMts / maxTotal).toFloat().coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(commodity.commodity, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(
                "${ProcurementCsvParser.formatQty(commodity.qtyMts)} MT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
        ) {
            drawRect(color = trackColor, size = size)
            val kWidth = size.width * kFrac
            drawRect(color = kharifColor, size = Size(kWidth, size.height))
            drawRect(
                color = rabiColor,
                topLeft = Offset(kWidth, 0f),
                size = Size((size.width * rFrac).coerceAtMost(size.width - kWidth), size.height)
            )
        }
    }
}

@Composable
fun MiniStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun LegendValueRow(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(12.dp).background(color, CircleShape))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EmptyProcurementState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    AgriCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun rememberSyncLabel(epochMs: Long): String {
    if (epochMs <= 0L) return "Not synced yet"
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(epochMs))
}
