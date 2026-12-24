package com.example.ui.procurement

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.procurement.MandalAggregate
import com.example.data.procurement.ProcurementCsvParser
import com.example.data.procurement.ProcurementDataset
import com.example.data.procurement.ProcurementRbkRecord
import com.example.data.procurement.ProcurementSeasonGroup
import com.example.data.procurement.RbkSortOption
import com.example.ui.components.AgriCard
import com.example.ui.components.ProvenanceNotice
import com.example.ui.components.StatusPill
import java.util.Locale

/**
 * D. RBK-wise Procurement with search, district filter, mandal filter, sort, and lazy pagination
 */
@Composable
fun ProcurementRbkPane(
    dataset: ProcurementDataset,
    filteredRecords: List<ProcurementRbkRecord>,
    filterState: ProcurementFilterState,
    availableDistricts: List<String>,
    availableMandals: List<String>,
    strings: BilingualStrings,
    onSearchChange: (String) -> Unit,
    onDistrictChange: (String) -> Unit,
    onMandalChange: (String) -> Unit,
    onSortChange: (RbkSortOption) -> Unit,
    onSeasonGroupChange: (ProcurementSeasonGroup) -> Unit,
    onLoadMore: () -> Unit
) {
    val visible = filteredRecords.take(filterState.rbkVisibleCount)
    val hasMore = filteredRecords.size > visible.size

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("proc_rbk_list")
    ) {
        item {
            OutlinedTextField(
                value = filterState.rbkSearchQuery,
                onValueChange = onSearchChange,
                label = { Text(strings.pick("Search RBK, Mandal, or District", "RBK, మండలం లేదా జిల్లా వెతకండి")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (filterState.rbkSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = strings.pick("Clear search", "వెతుకులాట క్లియర్ చేయండి"))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("proc_rbk_search")
            )
        }

        item {
            SeasonGroupFilterRow(
                selectedGroup = filterState.seasonGroup,
                strings = strings,
                onSelectGroup = onSeasonGroupChange
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("ALL") + availableDistricts).forEach { dist ->
                    FilterChip(
                        selected = filterState.rbkDistrictFilter == dist,
                        onClick = { onDistrictChange(dist) },
                        label = { Text(if (dist == "ALL") strings.pick("All Districts", "అన్ని జిల్లాలు") else dist) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("proc_rbk_dist_${dist.lowercase(Locale.US)}")
                    )
                }
            }
        }

        if (availableMandals.size <= 60 || filterState.rbkDistrictFilter != "ALL") {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (listOf("ALL") + availableMandals).forEach { mandal ->
                        FilterChip(
                            selected = filterState.rbkMandalFilter == mandal,
                            onClick = { onMandalChange(mandal) },
                            label = { Text(if (mandal == "ALL") strings.pick("All Mandals", "అన్ని మండలాలు") else mandal) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.pick("Sort:", "క్రమం:"), style = MaterialTheme.typography.labelMedium)
                RbkSortOption.entries.forEach { opt ->
                    FilterChip(
                        selected = filterState.rbkSortOption == opt,
                        onClick = { onSortChange(opt) },
                        label = { Text(if (strings.isTelugu) opt.labelTe else opt.labelEn) },
                        modifier = Modifier.testTag("proc_rbk_sort_${opt.key}")
                    )
                }
            }
        }

        item {
            Text(
                strings.pick(
                    "Showing ${visible.size} of ${filteredRecords.size} RBK records (total dataset: ${dataset.rbkRecords.size})",
                    "${filteredRecords.size} RBK రికార్డులలో ${visible.size} చూపుతోంది (మొత్తం: ${dataset.rbkRecords.size})"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (visible.isEmpty()) {
            item {
                EmptyProcurementState(
                    icon = Icons.Rounded.Storefront,
                    title = strings.pick("No RBK entries found", "RBK రికార్డులు కనుగొనబడలేదు"),
                    subtitle = strings.pick("Try clearing the search query or switching district/mandal.", "వెతుకులాట లేదా ఫిల్టర్ మార్చి మళ్ళీ ప్రయత్నించండి.")
                )
            }
        } else {
            items(visible, key = { it.dedupKey }) { rec ->
                AgriCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(rec.rbk, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${rec.mandal} • ${rec.district}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = rec.season,
                            containerColor = if (rec.seasonGroup == "KHARIF") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (rec.seasonGroup == "KHARIF") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MiniStat(strings.procTotalQty, "${ProcurementCsvParser.formatQtyExact(rec.qtyMts)} MT")
                        MiniStat(strings.procFarmers, ProcurementCsvParser.formatCount(rec.farmerParticipations))
                        MiniStat(strings.procAmount, ProcurementCsvParser.formatRupeesCompact(rec.amountRs))
                    }
                }
            }
        }

        if (hasMore) {
            item {
                OutlinedButton(
                    onClick = onLoadMore,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("proc_rbk_load_more")
                ) {
                    Text(
                        strings.pick(
                            "Load more (${filteredRecords.size - visible.size} remaining)",
                            "మరిన్ని చూడండి (${filteredRecords.size - visible.size} మిగిలాయి)"
                        )
                    )
                }
            }
        }
    }
}

/**
 * E. Mandal-wise Procurement
 */
@Composable
fun ProcurementMandalPane(
    mandals: List<MandalAggregate>,
    availableDistricts: List<String>,
    selectedDistrict: String,
    strings: BilingualStrings,
    onSelectDistrict: (String) -> Unit
) {
    val maxQty = mandals.maxOfOrNull { it.qtyMts } ?: 1.0

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("proc_mandals_list")
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("ALL") + availableDistricts).forEach { dist ->
                    FilterChip(
                        selected = selectedDistrict == dist,
                        onClick = { onSelectDistrict(dist) },
                        label = { Text(if (dist == "ALL") strings.pick("All Districts", "అన్ని జిల్లాలు") else dist) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("proc_mandal_dist_${dist.lowercase(Locale.US)}")
                    )
                }
            }
        }

        if (mandals.isNotEmpty()) {
            item {
                AgriCard {
                    Text(
                        strings.pick("Top Mandals (${mandals.size} total)", "అగ్ర మండలాలు (మొత్తం ${mandals.size})"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    mandals.take(8).forEach { m ->
                        HorizontalBarRow(
                            label = "${m.mandal} (${m.district})",
                            valueText = "${ProcurementCsvParser.formatQty(m.qtyMts)} MT • ${m.rbkCount} RBKs",
                            fraction = (m.qtyMts / maxQty).toFloat().coerceIn(0f, 1f),
                            barColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        items(mandals, key = { "${it.district}|${it.mandal}" }) { m ->
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.mandal, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${m.district} • ${m.seasons.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = "${m.rbkCount} RBKs",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat(strings.procTotalQty, "${ProcurementCsvParser.formatQty(m.qtyMts)} MT")
                    MiniStat(strings.procFarmers, ProcurementCsvParser.formatCount(m.farmerParticipations))
                    MiniStat(strings.procAmount, ProcurementCsvParser.formatRupeesCompact(m.amountRs))
                }
            }
        }
    }
}

/**
 * G. Procurement Reports — summaries, PDF export, share intent, admin-gated CSV export/import
 */
@Composable
fun ProcurementReportsPane(
    dataset: ProcurementDataset,
    isAdminUser: Boolean,
    exportBusy: Boolean,
    isRemoteApiConfigured: Boolean,
    strings: BilingualStrings,
    onExportPdf: () -> Unit,
    onExportSeasonCsv: () -> Unit,
    onExportRbkCsv: () -> Unit,
    onImportSeasonCsv: () -> Unit,
    onImportRbkCsv: () -> Unit
) {
    val context = LocalContext.current
    val ov = dataset.overview
    val shareSummary = ProcurementCsvParser.buildAiProcurementSummary(dataset)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("proc_reports_list")
    ) {
        item {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        strings.pick("Executive Summary & Data Provenance", "సారాంశం & డేటా మూలం"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "${strings.pick("Source", "మూలం")}: ${if (strings.isTelugu) dataset.source.labelTe else dataset.source.labelEn}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "${strings.pick("Shared Backend API", "షేర్డ్ బ్యాకెండ్ API")}: ${if (isRemoteApiConfigured) strings.pick("Configured", "కాన్ఫిగర్ చేయబడింది") else strings.pick("Not configured (using local CSVs)", "కాన్ఫిగర్ కాలేదు (స్థానిక CSVలు)")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${strings.pick("Season-wise", "సీజన్ వారీ")}: ${ov.seasonWiseRecordCount} unique rows • ${ProcurementCsvParser.formatQtyExact(ov.seasonWiseQtyMts)} MTs • ${ProcurementCsvParser.formatCount(ov.seasonWiseFarmerParticipations)} participations",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "${strings.pick("RBK-wise", "RBK వారీ")}: ${ov.rbkRecordCount} rows • ${ProcurementCsvParser.formatQtyExact(ov.rbkQtyMts)} MTs • ${ov.mandalCount} mandals • ${ov.uniqueRbkCount} RBKs",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "${strings.pick("Data Quality", "డేటా నాణ్యత")}: ${ov.duplicatesRemoved} duplicates removed • ${ov.blankMandalRowsNormalized} blank mandals normalized to UNSPECIFIED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            AgriCard {
                Text(
                    strings.pick("Report Export & Sharing", "నివేదిక ఎగుమతి & షేర్"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = onExportPdf,
                    enabled = !exportBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("proc_export_pdf_btn")
                ) {
                    if (exportBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(strings.pick("Save PDF Summary Report", "PDF నివేదిక సేవ్ చేయండి"))
                }
                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "APMARKFED Procurement Summary")
                            putExtra(Intent.EXTRA_TEXT, shareSummary)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Procurement Report"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("proc_share_summary_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.pick("Share Aggregate Summary", "సారాంశం షేర్ చేయండి"))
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
                        strings.pick("Admin Dataset Export & Import", "అడ్మిన్ CSV ఎగుమతి & దిగుమతి"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!isAdminUser) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Admin claim required", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
                if (!isAdminUser) {
                    Text(
                        strings.pick(
                            "Raw CSV import and full dataset CSV export are restricted to verified Admin accounts (server custom claim).",
                            "పూర్తి CSV ఎగుమతి మరియు దిగుమతి ధృవీకరించబడిన అడ్మిన్ ఖాతాలకు మాత్రమే పరిమితం."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onExportSeasonCsv,
                        enabled = isAdminUser && !exportBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("proc_export_season_csv_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pick("Season CSV", "సీజన్ CSV"))
                    }
                    OutlinedButton(
                        onClick = onExportRbkCsv,
                        enabled = isAdminUser && !exportBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("proc_export_rbk_csv_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pick("RBK CSV", "RBK CSV"))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onImportSeasonCsv,
                        enabled = isAdminUser,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("proc_import_season_csv_btn")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pick("Import Season", "సీజన్ దిగుమతి"))
                    }
                    OutlinedButton(
                        onClick = onImportRbkCsv,
                        enabled = isAdminUser,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("proc_import_rbk_csv_btn")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pick("Import RBK", "RBK దిగుమతి"))
                    }
                }
            }
        }

        item {
            ProvenanceNotice(
                text = strings.pick(
                    "Privacy guarantee: Only official aggregate procurement records are processed. No personal farmer names, phone numbers, or Aadhaar IDs are stored, cached, or sent to Gemini.",
                    "గోప్యతా హామీ: అధికారిక సమిష్టి సేకరణ రికార్డులు మాత్రమే ఉపయోగించబడతాయి. వ్యక్తిగత రైతు వివరాలు సేవ్ చేయబడవు లేదా Gemini కు పంపబడవు."
                )
            )
        }
    }
}
