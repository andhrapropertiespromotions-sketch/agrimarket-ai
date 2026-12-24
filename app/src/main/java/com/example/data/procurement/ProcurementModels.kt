package com.example.data.procurement

import com.squareup.moshi.JsonClass

/**
 * Explicit source attribution for APMARKFED Procurement Intelligence data.
 * Never conflates bundled official CSVs, cached backend responses, or live API responses.
 */
enum class ProcurementDataSource(val labelEn: String, val labelTe: String, val isOfficial: Boolean) {
    LIVE_API(
        labelEn = "Live Shared Backend API",
        labelTe = "లైవ్ షేర్డ్ బ్యాకెండ్ API",
        isOfficial = true
    ),
    CACHED_API(
        labelEn = "Cached Backend Snapshot (Offline)",
        labelTe = "కాష్ చేసిన బ్యాకెండ్ డేటా (ఆఫ్‌లైన్)",
        isOfficial = true
    ),
    BUNDLED_OFFICIAL_CSV(
        labelEn = "Official APMARKFED CSV (Bundled)",
        labelTe = "అధికారిక APMARKFED CSV (యాప్‌లో)",
        isOfficial = true
    ),
    ADMIN_IMPORTED_CSV(
        labelEn = "Admin Imported CSV",
        labelTe = "అడ్మిన్ దిగుమతి చేసిన CSV",
        isOfficial = true
    )
}

enum class ProcurementSeasonGroup(val labelEn: String, val labelTe: String) {
    ALL("All Seasons", "అన్ని సీజన్లు"),
    KHARIF("Kharif", "ఖరీఫ్"),
    RABI("Rabi", "రబీ")
}

enum class RbkSortOption(val key: String, val labelEn: String, val labelTe: String) {
    QTY_DESC("qty_desc", "Highest Qty", "అధిక పరిమాణం"),
    FARMERS_DESC("farmers_desc", "Most Farmers", "అధిక రైతులు"),
    AMOUNT_DESC("amount_desc", "Highest Amount", "అధిక మొత్తం"),
    NAME_ASC("name_asc", "RBK A–Z", "RBK పేరు A–Z")
}

/**
 * Deduplicated row from Seasonwiseprocurementdetails2023.csv (97 unique records).
 * Farmer count represents summed row-level participations (a farmer selling multiple
 * commodities or seasons may appear in more than one row).
 */
@JsonClass(generateAdapter = true)
data class ProcurementSeasonRecord(
    val district: String,
    val commodity: String,
    val season: String,
    val seasonGroup: String,
    val qtyMts: Double,
    val farmerParticipations: Long,
    val amountRs: Double?
) {
    val dedupKey: String
        get() = "${district.trim().uppercase()}|${commodity.trim().uppercase()}|${season.trim().uppercase()}"
}

/**
 * Deduplicated row from RBKWisefarmerdata.csv (2,170 records).
 * Blank mandal values are explicitly normalized to "UNSPECIFIED".
 */
@JsonClass(generateAdapter = true)
data class ProcurementRbkRecord(
    val district: String,
    val mandal: String,
    val rbk: String,
    val qtyMts: Double,
    val farmerParticipations: Long,
    val amountRs: Double?,
    val season: String,
    val seasonGroup: String
) {
    val dedupKey: String
        get() = "${district.trim().uppercase()}|${mandal.trim().uppercase()}|${rbk.trim().uppercase()}|${season.trim().uppercase()}|${"%.2f".format(java.util.Locale.US, qtyMts)}|$farmerParticipations|${amountRs?.let { "%.2f".format(java.util.Locale.US, it) } ?: "NA"}"
}

@JsonClass(generateAdapter = true)
data class ProcurementOverview(
    val seasonWiseQtyMts: Double = 0.0,
    val seasonWiseFarmerParticipations: Long = 0L,
    val seasonWiseAmountRs: Double? = null,
    val seasonWiseRecordCount: Int = 0,
    val seasonWiseDistrictCount: Int = 0,
    val commodityCount: Int = 0,
    val seasonCount: Int = 0,
    val rbkQtyMts: Double = 0.0,
    val rbkFarmerParticipations: Long = 0L,
    val rbkAmountRs: Double? = null,
    val rbkRecordCount: Int = 0,
    val rbkDistrictCount: Int = 0,
    val mandalCount: Int = 0,
    val uniqueRbkCount: Int = 0,
    val reportingPeriod: String = "",
    val rbkReportingPeriod: String = "",
    val duplicatesRemoved: Int = 0,
    val blankMandalRowsNormalized: Int = 0
)

@JsonClass(generateAdapter = true)
data class SeasonAggregate(
    val season: String,
    val seasonGroup: String,
    val qtyMts: Double,
    val farmerParticipations: Long,
    val amountRs: Double?,
    val recordCount: Int,
    val districtCount: Int,
    val commodityCount: Int
)

@JsonClass(generateAdapter = true)
data class DistrictAggregate(
    val rank: Int,
    val district: String,
    val qtyMts: Double,
    val farmerParticipations: Long,
    val amountRs: Double?,
    val commodityCount: Int,
    val seasonCount: Int,
    val rbkCount: Int = 0,
    val mandalCount: Int = 0,
    val sharePct: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class MandalAggregate(
    val district: String,
    val mandal: String,
    val rbkCount: Int,
    val recordCount: Int,
    val qtyMts: Double,
    val farmerParticipations: Long,
    val amountRs: Double?,
    val seasons: List<String>
)

@JsonClass(generateAdapter = true)
data class CommodityAggregate(
    val rank: Int,
    val commodity: String,
    val qtyMts: Double,
    val farmerParticipations: Long,
    val amountRs: Double?,
    val districtCount: Int,
    val seasonCount: Int,
    val kharifQtyMts: Double,
    val rabiQtyMts: Double,
    val sharePct: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class ProcurementReportSummary(
    val title: String,
    val generatedAtIso: String,
    val reportingPeriod: String,
    val dataSource: String,
    val overview: ProcurementOverview,
    val topDistricts: List<DistrictAggregate>,
    val topCommodities: List<CommodityAggregate>,
    val seasonalTotals: List<SeasonAggregate>,
    val aggregationNotes: List<String>
)

/**
 * Retrofit response DTOs matching shared backend /api/procurement/ endpoints.
 */
@JsonClass(generateAdapter = true)
data class ProcurementOverviewResponseDto(
    val overview: ProcurementOverview? = null,
    val lastSyncEpochMs: Long? = null,
    val source: String? = null
)

@JsonClass(generateAdapter = true)
data class ProcurementSeasonalResponseDto(
    val records: List<ProcurementSeasonRecord> = emptyList(),
    val aggregates: List<SeasonAggregate> = emptyList(),
    val duplicatesRemoved: Int = 0
)

@JsonClass(generateAdapter = true)
data class ProcurementDistrictsResponseDto(
    val districts: List<DistrictAggregate> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProcurementRbksResponseDto(
    val items: List<ProcurementRbkRecord> = emptyList(),
    val totalCount: Int = 0,
    val page: Int = 1,
    val pageSize: Int = 30
)

@JsonClass(generateAdapter = true)
data class ProcurementMandalsResponseDto(
    val mandals: List<MandalAggregate> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProcurementCommoditiesResponseDto(
    val commodities: List<CommodityAggregate> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProcurementReportsResponseDto(
    val report: ProcurementReportSummary? = null
)

/**
 * Disk-cache envelope serialized via Moshi to app-private filesDir.
 * Excluded from Android cloud backups and device-to-device transfers.
 */
@JsonClass(generateAdapter = true)
data class ProcurementCacheEnvelope(
    val sourceName: String,
    val lastSyncEpochMs: Long,
    val duplicatesRemoved: Int,
    val blankMandalRowsNormalized: Int,
    val seasonRecords: List<ProcurementSeasonRecord>,
    val rbkRecords: List<ProcurementRbkRecord>
)

/**
 * Full in-memory snapshot for the APMARKFED Procurement Intelligence module.
 * Keeps season-wise (17 districts, 6 seasons) and RBK-wise (12 districts, 3 seasons)
 * strictly separate so totals are never double-counted.
 */
data class ProcurementDataset(
    val source: ProcurementDataSource,
    val lastSyncEpochMs: Long,
    val isOfflineFallback: Boolean,
    val seasonRecords: List<ProcurementSeasonRecord>,
    val rbkRecords: List<ProcurementRbkRecord>,
    val overview: ProcurementOverview,
    val seasonAggregates: List<SeasonAggregate>,
    val districtAggregates: List<DistrictAggregate>,
    val mandalAggregates: List<MandalAggregate>,
    val commodityAggregates: List<CommodityAggregate>
) {
    val kharifSeasonQtyMts: Double
        get() = seasonRecords.filter { it.seasonGroup == "KHARIF" }.sumOf { it.qtyMts }

    val rabiSeasonQtyMts: Double
        get() = seasonRecords.filter { it.seasonGroup == "RABI" }.sumOf { it.qtyMts }

    val kharifFarmerParticipations: Long
        get() = seasonRecords.filter { it.seasonGroup == "KHARIF" }.sumOf { it.farmerParticipations }

    val rabiFarmerParticipations: Long
        get() = seasonRecords.filter { it.seasonGroup == "RABI" }.sumOf { it.farmerParticipations }
}
