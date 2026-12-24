package com.example.data.procurement

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

data class SeasonMergeResult(
    val records: List<ProcurementSeasonRecord>,
    val rawRowsSeen: Int,
    val duplicatesRemoved: Int
)

data class RbkParseResult(
    val records: List<ProcurementRbkRecord>,
    val rawRowsSeen: Int,
    val duplicatesRemoved: Int,
    val blankMandalRowsNormalized: Int
)

/**
 * Pure Kotlin CSV parser, deduplicator, and aggregator for APMARKFED datasets.
 * Handles:
 * - UTF-8 BOM stripping
 * - Trailing empty columns (e.g., 12-col Seasonwiseprocurementdetails2023.csv)
 * - Trailing whitespace in headers (e.g., "Season ")
 * - Alternate column labels ("Qty" vs "Qty(MTs)", "Amount" vs "Amount(Rs)")
 * - Blank Mandal values normalized to "UNSPECIFIED"
 * - Exact deduplication across overlapping season-wise files without double counting
 */
object ProcurementCsvParser {

    const val UNSPECIFIED_MANDAL = "UNSPECIFIED"

    fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    fun normalizeSeasonGroup(season: String): String {
        val lower = season.trim().lowercase(Locale.US)
        return when {
            lower.contains("kharif") -> "KHARIF"
            lower.contains("rabi") -> "RABI"
            else -> "OTHER"
        }
    }

    private fun normalizeHeader(raw: String): String =
        raw.removePrefix("\uFEFF")
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "")

    private fun parseDoubleSafe(raw: String?): Double? {
        val cleaned = raw?.trim()?.replace(",", "")?.replace("₹", "") ?: return null
        if (cleaned.isEmpty() || cleaned.equals("na", true) || cleaned.equals("n/a", true) || cleaned == "-") {
            return null
        }
        return cleaned.toDoubleOrNull()
    }

    private fun parseLongSafe(raw: String?): Long? {
        val dbl = parseDoubleSafe(raw) ?: return null
        return dbl.toLong()
    }

    private fun findCol(headers: List<String>, vararg aliases: String): Int {
        val aliasSet = aliases.map { normalizeHeader(it) }.toSet()
        return headers.indexOfFirst { it in aliasSet }
    }

    private fun cleanText(raw: String?): String =
        raw?.trim()?.replace(Regex("\\s+"), " ").orEmpty()

    fun parseSeasonWiseCsv(csvText: String): List<ProcurementSeasonRecord> {
        val lines = csvText
            .removePrefix("\uFEFF")
            .lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val headerCols = parseCsvLine(lines.first()).map(::normalizeHeader)
        val idxDistrict = findCol(headerCols, "district")
        val idxCommodity = findCol(headerCols, "commodity", "crop")
        val idxSeason = findCol(headerCols, "season")
        val idxQty = findCol(headerCols, "qty", "qtymts", "quantity", "quantitymts")
        val idxFarmers = findCol(headerCols, "nooffarmers", "farmers", "farmercount", "farmerparticipations")
        val idxAmount = findCol(headerCols, "amount", "amountrs", "value")

        if (idxDistrict < 0 || idxCommodity < 0 || idxSeason < 0 || idxQty < 0 || idxFarmers < 0) {
            return emptyList()
        }

        val out = mutableListOf<ProcurementSeasonRecord>()
        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            val district = cleanText(cols.getOrNull(idxDistrict)).uppercase(Locale.US)
            val commodity = cleanText(cols.getOrNull(idxCommodity))
            val season = cleanText(cols.getOrNull(idxSeason))
            if (district.isEmpty() || commodity.isEmpty() || season.isEmpty()) continue
            val qty = parseDoubleSafe(cols.getOrNull(idxQty)) ?: continue
            val farmers = parseLongSafe(cols.getOrNull(idxFarmers)) ?: 0L
            val amount = if (idxAmount >= 0) parseDoubleSafe(cols.getOrNull(idxAmount)) else null
            out.add(
                ProcurementSeasonRecord(
                    district = district,
                    commodity = commodity,
                    season = season,
                    seasonGroup = normalizeSeasonGroup(season),
                    qtyMts = qty,
                    farmerParticipations = farmers,
                    amountRs = amount
                )
            )
        }
        return out
    }

    /**
     * Merges one or more season-wise CSV payloads (e.g., primary + alt duplicate file)
     * keeping only unique (district, commodity, season) rows.
     */
    fun mergeAndDeduplicateSeasonWise(vararg csvTexts: String): SeasonMergeResult {
        val unique = LinkedHashMap<String, ProcurementSeasonRecord>()
        var rawCount = 0
        var dupes = 0
        for (text in csvTexts) {
            if (text.isBlank()) continue
            val parsed = parseSeasonWiseCsv(text)
            rawCount += parsed.size
            for (rec in parsed) {
                val key = rec.dedupKey
                val existing = unique[key]
                if (existing == null) {
                    unique[key] = rec
                } else {
                    dupes++
                    // Keep the record that has amount populated if existing lacks it
                    if (existing.amountRs == null && rec.amountRs != null) {
                        unique[key] = rec
                    }
                }
            }
        }
        return SeasonMergeResult(
            records = unique.values.toList(),
            rawRowsSeen = rawCount,
            duplicatesRemoved = dupes
        )
    }

    fun deduplicateSeasonRecords(records: List<ProcurementSeasonRecord>): SeasonMergeResult {
        val unique = LinkedHashMap<String, ProcurementSeasonRecord>()
        var dupes = 0
        for (rec in records) {
            val key = rec.dedupKey
            val existing = unique[key]
            if (existing == null) {
                unique[key] = rec
            } else {
                dupes++
                if (existing.amountRs == null && rec.amountRs != null) {
                    unique[key] = rec
                }
            }
        }
        return SeasonMergeResult(unique.values.toList(), records.size, dupes)
    }

    fun parseRbkWiseCsv(csvText: String): RbkParseResult {
        val lines = csvText
            .removePrefix("\uFEFF")
            .lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return RbkParseResult(emptyList(), 0, 0, 0)

        val headerCols = parseCsvLine(lines.first()).map(::normalizeHeader)
        val idxDistrict = findCol(headerCols, "district")
        val idxMandal = findCol(headerCols, "mandal")
        val idxRbk = findCol(headerCols, "rbk", "rbkname")
        val idxQty = findCol(headerCols, "qtymts", "qty", "quantity")
        val idxFarmers = findCol(headerCols, "nooffarmers", "farmers", "farmercount", "farmerparticipations")
        val idxAmount = findCol(headerCols, "amountrs", "amount", "value")
        val idxSeason = findCol(headerCols, "season")

        if (idxDistrict < 0 || idxRbk < 0 || idxQty < 0 || idxFarmers < 0 || idxSeason < 0) {
            return RbkParseResult(emptyList(), 0, 0, 0)
        }

        val unique = LinkedHashMap<String, ProcurementRbkRecord>()
        var rawCount = 0
        var dupes = 0
        var blankMandals = 0

        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            val district = cleanText(cols.getOrNull(idxDistrict)).uppercase(Locale.US)
            val rawMandal = if (idxMandal >= 0) cleanText(cols.getOrNull(idxMandal)) else ""
            val rbk = cleanText(cols.getOrNull(idxRbk)).uppercase(Locale.US)
            val season = cleanText(cols.getOrNull(idxSeason))
            if (district.isEmpty() || rbk.isEmpty() || season.isEmpty()) continue
            val qty = parseDoubleSafe(cols.getOrNull(idxQty)) ?: continue
            val farmers = parseLongSafe(cols.getOrNull(idxFarmers)) ?: 0L
            val amount = if (idxAmount >= 0) parseDoubleSafe(cols.getOrNull(idxAmount)) else null

            val mandal = if (rawMandal.isEmpty()) {
                blankMandals++
                UNSPECIFIED_MANDAL
            } else {
                rawMandal.uppercase(Locale.US)
            }

            rawCount++
            val rec = ProcurementRbkRecord(
                district = district,
                mandal = mandal,
                rbk = rbk,
                qtyMts = qty,
                farmerParticipations = farmers,
                amountRs = amount,
                season = season,
                seasonGroup = normalizeSeasonGroup(season)
            )
            if (unique.containsKey(rec.dedupKey)) {
                dupes++
            } else {
                unique[rec.dedupKey] = rec
            }
        }

        return RbkParseResult(
            records = unique.values.toList(),
            rawRowsSeen = rawCount,
            duplicatesRemoved = dupes,
            blankMandalRowsNormalized = blankMandals
        )
    }

    fun buildDataset(
        seasonRecords: List<ProcurementSeasonRecord>,
        rbkRecords: List<ProcurementRbkRecord>,
        source: ProcurementDataSource,
        lastSyncEpochMs: Long,
        isOfflineFallback: Boolean,
        duplicatesRemoved: Int,
        blankMandalRowsNormalized: Int
    ): ProcurementDataset {
        val cleanSeason = deduplicateSeasonRecords(seasonRecords).records
        val cleanRbk = rbkRecords.distinctBy { it.dedupKey }

        val seasonTotalQty = cleanSeason.sumOf { it.qtyMts }
        val seasonTotalFarmers = cleanSeason.sumOf { it.farmerParticipations }
        val seasonAmountList = cleanSeason.mapNotNull { it.amountRs }
        val seasonTotalAmount = if (seasonAmountList.isNotEmpty()) seasonAmountList.sum() else null

        val rbkTotalQty = cleanRbk.sumOf { it.qtyMts }
        val rbkTotalFarmers = cleanRbk.sumOf { it.farmerParticipations }
        val rbkAmountList = cleanRbk.mapNotNull { it.amountRs }
        val rbkTotalAmount = if (rbkAmountList.isNotEmpty()) rbkAmountList.sum() else null

        val seasonNames = cleanSeason.map { it.season }.distinct().sorted()
        val rbkSeasonNames = cleanRbk.map { it.season }.distinct().sorted()

        val uniqueMandals = cleanRbk.map { "${it.district}|${it.mandal}" }.distinct().size
        val uniqueRbks = cleanRbk.map { "${it.district}|${it.mandal}|${it.rbk}" }.distinct().size

        val overview = ProcurementOverview(
            seasonWiseQtyMts = seasonTotalQty,
            seasonWiseFarmerParticipations = seasonTotalFarmers,
            seasonWiseAmountRs = seasonTotalAmount,
            seasonWiseRecordCount = cleanSeason.size,
            seasonWiseDistrictCount = cleanSeason.map { it.district }.distinct().size,
            commodityCount = cleanSeason.map { it.commodity }.distinct().size,
            seasonCount = seasonNames.size,
            rbkQtyMts = rbkTotalQty,
            rbkFarmerParticipations = rbkTotalFarmers,
            rbkAmountRs = rbkTotalAmount,
            rbkRecordCount = cleanRbk.size,
            rbkDistrictCount = cleanRbk.map { it.district }.distinct().size,
            mandalCount = uniqueMandals,
            uniqueRbkCount = uniqueRbks,
            reportingPeriod = formatReportingPeriod(seasonNames),
            rbkReportingPeriod = formatReportingPeriod(rbkSeasonNames),
            duplicatesRemoved = duplicatesRemoved,
            blankMandalRowsNormalized = blankMandalRowsNormalized
        )

        val seasonAggs = cleanSeason
            .groupBy { it.season }
            .map { (season, rows) ->
                val amounts = rows.mapNotNull { it.amountRs }
                SeasonAggregate(
                    season = season,
                    seasonGroup = rows.first().seasonGroup,
                    qtyMts = rows.sumOf { it.qtyMts },
                    farmerParticipations = rows.sumOf { it.farmerParticipations },
                    amountRs = if (amounts.isNotEmpty()) amounts.sum() else null,
                    recordCount = rows.size,
                    districtCount = rows.map { it.district }.distinct().size,
                    commodityCount = rows.map { it.commodity }.distinct().size
                )
            }
            .sortedWith(compareBy<SeasonAggregate>({ it.seasonGroup }, { it.season }))

        val rbkByDistrict = cleanRbk.groupBy { it.district }
        val districtAggs = cleanSeason
            .groupBy { it.district }
            .map { (district, rows) ->
                val amounts = rows.mapNotNull { it.amountRs }
                val rbkRows = rbkByDistrict[district].orEmpty()
                val qty = rows.sumOf { it.qtyMts }
                DistrictAggregate(
                    rank = 0,
                    district = district,
                    qtyMts = qty,
                    farmerParticipations = rows.sumOf { it.farmerParticipations },
                    amountRs = if (amounts.isNotEmpty()) amounts.sum() else null,
                    commodityCount = rows.map { it.commodity }.distinct().size,
                    seasonCount = rows.map { it.season }.distinct().size,
                    rbkCount = rbkRows.map { "${it.mandal}|${it.rbk}" }.distinct().size,
                    mandalCount = rbkRows.map { it.mandal }.distinct().size,
                    sharePct = if (seasonTotalQty > 0) (qty / seasonTotalQty) * 100.0 else 0.0
                )
            }
            .sortedByDescending { it.qtyMts }
            .mapIndexed { idx, agg -> agg.copy(rank = idx + 1) }

        val mandalAggs = cleanRbk
            .groupBy { it.district to it.mandal }
            .map { (key, rows) ->
                val amounts = rows.mapNotNull { it.amountRs }
                MandalAggregate(
                    district = key.first,
                    mandal = key.second,
                    rbkCount = rows.map { it.rbk }.distinct().size,
                    recordCount = rows.size,
                    qtyMts = rows.sumOf { it.qtyMts },
                    farmerParticipations = rows.sumOf { it.farmerParticipations },
                    amountRs = if (amounts.isNotEmpty()) amounts.sum() else null,
                    seasons = rows.map { it.season }.distinct().sorted()
                )
            }
            .sortedByDescending { it.qtyMts }

        val commodityAggs = cleanSeason
            .groupBy { it.commodity }
            .map { (commodity, rows) ->
                val amounts = rows.mapNotNull { it.amountRs }
                val qty = rows.sumOf { it.qtyMts }
                CommodityAggregate(
                    rank = 0,
                    commodity = commodity,
                    qtyMts = qty,
                    farmerParticipations = rows.sumOf { it.farmerParticipations },
                    amountRs = if (amounts.isNotEmpty()) amounts.sum() else null,
                    districtCount = rows.map { it.district }.distinct().size,
                    seasonCount = rows.map { it.season }.distinct().size,
                    kharifQtyMts = rows.filter { it.seasonGroup == "KHARIF" }.sumOf { it.qtyMts },
                    rabiQtyMts = rows.filter { it.seasonGroup == "RABI" }.sumOf { it.qtyMts },
                    sharePct = if (seasonTotalQty > 0) (qty / seasonTotalQty) * 100.0 else 0.0
                )
            }
            .sortedByDescending { it.qtyMts }
            .mapIndexed { idx, agg -> agg.copy(rank = idx + 1) }

        return ProcurementDataset(
            source = source,
            lastSyncEpochMs = lastSyncEpochMs,
            isOfflineFallback = isOfflineFallback,
            seasonRecords = cleanSeason,
            rbkRecords = cleanRbk,
            overview = overview,
            seasonAggregates = seasonAggs,
            districtAggregates = districtAggs,
            mandalAggregates = mandalAggs,
            commodityAggregates = commodityAggs
        )
    }

    fun filterDistrictAggregates(
        records: List<ProcurementSeasonRecord>,
        rbkRecords: List<ProcurementRbkRecord>,
        commodityFilter: String,
        seasonGroup: ProcurementSeasonGroup
    ): List<DistrictAggregate> {
        val filtered = records.filter { rec ->
            val commOk = commodityFilter == "ALL" || rec.commodity.equals(commodityFilter, ignoreCase = true)
            val seasonOk = seasonGroup == ProcurementSeasonGroup.ALL || rec.seasonGroup == seasonGroup.name
            commOk && seasonOk
        }
        val totalQty = filtered.sumOf { it.qtyMts }
        val rbkByDistrict = rbkRecords.groupBy { it.district }
        return filtered
            .groupBy { it.district }
            .map { (district, rows) ->
                val amounts = rows.mapNotNull { it.amountRs }
                val rbkRows = rbkByDistrict[district].orEmpty()
                val qty = rows.sumOf { it.qtyMts }
                DistrictAggregate(
                    rank = 0,
                    district = district,
                    qtyMts = qty,
                    farmerParticipations = rows.sumOf { it.farmerParticipations },
                    amountRs = if (amounts.isNotEmpty()) amounts.sum() else null,
                    commodityCount = rows.map { it.commodity }.distinct().size,
                    seasonCount = rows.map { it.season }.distinct().size,
                    rbkCount = rbkRows.map { "${it.mandal}|${it.rbk}" }.distinct().size,
                    mandalCount = rbkRows.map { it.mandal }.distinct().size,
                    sharePct = if (totalQty > 0) (qty / totalQty) * 100.0 else 0.0
                )
            }
            .sortedByDescending { it.qtyMts }
            .mapIndexed { idx, agg -> agg.copy(rank = idx + 1) }
    }

    fun filterAndSortRbks(
        rbkRecords: List<ProcurementRbkRecord>,
        districtFilter: String,
        mandalFilter: String,
        seasonGroup: ProcurementSeasonGroup,
        searchQuery: String,
        sortOption: RbkSortOption
    ): List<ProcurementRbkRecord> {
        val q = searchQuery.trim().lowercase(Locale.US)
        val filtered = rbkRecords.filter { rec ->
            val distOk = districtFilter == "ALL" || rec.district.equals(districtFilter, ignoreCase = true)
            val mandalOk = mandalFilter == "ALL" || rec.mandal.equals(mandalFilter, ignoreCase = true)
            val seasonOk = seasonGroup == ProcurementSeasonGroup.ALL || rec.seasonGroup == seasonGroup.name
            val searchOk = q.isEmpty() ||
                rec.rbk.lowercase(Locale.US).contains(q) ||
                rec.mandal.lowercase(Locale.US).contains(q) ||
                rec.district.lowercase(Locale.US).contains(q) ||
                rec.season.lowercase(Locale.US).contains(q)
            distOk && mandalOk && seasonOk && searchOk
        }
        return when (sortOption) {
            RbkSortOption.QTY_DESC -> filtered.sortedByDescending { it.qtyMts }
            RbkSortOption.FARMERS_DESC -> filtered.sortedByDescending { it.farmerParticipations }
            RbkSortOption.AMOUNT_DESC -> filtered.sortedByDescending { it.amountRs ?: -1.0 }
            RbkSortOption.NAME_ASC -> filtered.sortedWith(compareBy({ it.rbk }, { it.district }))
        }
    }

    fun formatReportingPeriod(seasons: List<String>): String {
        if (seasons.isEmpty()) return "Unavailable"
        val years = seasons.flatMap { s ->
            Regex("\\d{4}").findAll(s).mapNotNull { it.value.toIntOrNull() }.toList()
        }.distinct().sorted()
        return if (years.isNotEmpty()) {
            "${seasons.size} seasons (${years.first()}–${years.last()})"
        } else {
            seasons.joinToString(", ")
        }
    }

    /**
     * Concise, PII-free aggregate summary appended to Gemini's grounded context.
     */
    fun buildAiProcurementSummary(dataset: ProcurementDataset): String {
        val ov = dataset.overview
        val topDist = dataset.districtAggregates.firstOrNull()
        val topComm = dataset.commodityAggregates.firstOrNull()
        val topMandal = dataset.mandalAggregates.firstOrNull()
        val topRbk = dataset.rbkRecords.maxByOrNull { it.qtyMts }
        val inrAmt = ov.seasonWiseAmountRs?.let { formatRupeesCompact(it) } ?: "Unavailable"
        return buildString {
            appendLine("--- APMARKFED Procurement Intelligence (Aggregate Only, No Farmer PII) ---")
            appendLine("Source: ${dataset.source.labelEn} | Season-wise Period: ${ov.reportingPeriod} | Duplicates removed: ${ov.duplicatesRemoved}")
            appendLine("Season-wise Totals (${ov.seasonWiseRecordCount} unique rows, ${ov.seasonWiseDistrictCount} districts, ${ov.commodityCount} commodities): ${formatQty(ov.seasonWiseQtyMts)} MTs, ${formatCount(ov.seasonWiseFarmerParticipations)} farmer-commodity participations (not deduplicated individual farmers), Amount $inrAmt")
            appendLine("Kharif vs Rabi (Season-wise): Kharif ${formatQty(dataset.kharifSeasonQtyMts)} MTs (${formatCount(dataset.kharifFarmerParticipations)} participations) | Rabi ${formatQty(dataset.rabiSeasonQtyMts)} MTs (${formatCount(dataset.rabiFarmerParticipations)} participations)")
            if (topDist != null) {
                appendLine("Highest District: ${topDist.district} (${formatQty(topDist.qtyMts)} MTs, ${"%.1f".format(Locale.US, topDist.sharePct)}% share, ${formatCount(topDist.farmerParticipations)} participations)")
            }
            if (topComm != null) {
                appendLine("Highest Commodity: ${topComm.commodity} (${formatQty(topComm.qtyMts)} MTs, ${"%.1f".format(Locale.US, topComm.sharePct)}% share, Kharif ${formatQty(topComm.kharifQtyMts)} / Rabi ${formatQty(topComm.rabiQtyMts)} MTs)")
            }
            appendLine("RBK-wise Subset (${ov.rbkRecordCount} rows, ${ov.rbkDistrictCount} districts, ${ov.mandalCount} mandals, ${ov.uniqueRbkCount} RBKs, ${ov.rbkReportingPeriod}): ${formatQty(ov.rbkQtyMts)} MTs, ${formatCount(ov.rbkFarmerParticipations)} farmer-RBK participations. NOTE: Never add Season-wise and RBK-wise totals together; they are separate reporting cuts.")
            if (topMandal != null) {
                appendLine("Top Mandal (RBK dataset): ${topMandal.mandal} (${topMandal.district}) — ${formatQty(topMandal.qtyMts)} MTs, ${topMandal.rbkCount} RBKs, ${formatCount(topMandal.farmerParticipations)} participations")
            }
            if (topRbk != null) {
                appendLine("Highest Single RBK Entry: ${topRbk.rbk} (${topRbk.mandal}, ${topRbk.district}, ${topRbk.season}) — ${formatQty(topRbk.qtyMts)} MTs, ${formatCount(topRbk.farmerParticipations)} participations")
            }
        }
    }

    fun formatQty(qty: Double): String {
        val absVal = abs(qty)
        return when {
            absVal >= 1_000_000.0 -> String.format(Locale.US, "%.2fM", qty / 1_000_000.0)
            absVal >= 1_000.0 -> NumberFormat.getNumberInstance(Locale.US).apply {
                maximumFractionDigits = 1
                minimumFractionDigits = 0
            }.format(qty)
            else -> String.format(Locale.US, "%.1f", qty)
        }
    }

    fun formatQtyExact(qty: Double): String =
        NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 0
        }.format(qty)

    fun formatCount(value: Long): String =
        NumberFormat.getNumberInstance(Locale.US).format(value)

    fun formatRupeesCompact(amountRs: Double?): String {
        if (amountRs == null) return "N/A"
        val crores = amountRs / 10_000_000.0
        val lakhs = amountRs / 100_000.0
        return when {
            abs(crores) >= 1.0 -> String.format(Locale.US, "₹%.2f Cr", crores)
            abs(lakhs) >= 1.0 -> String.format(Locale.US, "₹%.2f L", lakhs)
            else -> "₹" + NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 0 }.format(amountRs)
        }
    }

    fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    fun toSummaryCsv(dataset: ProcurementDataset): String = buildString {
        appendLine("Dataset,District,Commodity,Season,QtyMTs,FarmerParticipations,AmountRs,Source")
        dataset.seasonRecords.forEach { r ->
            appendLine(
                listOf(
                    "SEASON_WISE",
                    escapeCsv(r.district),
                    escapeCsv(r.commodity),
                    escapeCsv(r.season),
                    "%.2f".format(Locale.US, r.qtyMts),
                    r.farmerParticipations.toString(),
                    r.amountRs?.let { "%.2f".format(Locale.US, it) } ?: "",
                    escapeCsv(dataset.source.name)
                ).joinToString(",")
            )
        }
    }

    fun toRbkCsv(dataset: ProcurementDataset): String = buildString {
        appendLine("District,Mandal,RBK,Season,QtyMTs,FarmerParticipations,AmountRs,Source")
        dataset.rbkRecords.forEach { r ->
            appendLine(
                listOf(
                    escapeCsv(r.district),
                    escapeCsv(r.mandal),
                    escapeCsv(r.rbk),
                    escapeCsv(r.season),
                    "%.2f".format(Locale.US, r.qtyMts),
                    r.farmerParticipations.toString(),
                    r.amountRs?.let { "%.2f".format(Locale.US, it) } ?: "",
                    escapeCsv(dataset.source.name)
                ).joinToString(",")
            )
        }
    }
}
