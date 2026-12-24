package com.example.data.procurement

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Retrofit contract matching the shared backend APMARKFED procurement endpoints.
 * Base URL is supplied securely at build time via BuildConfig.PROCUREMENT_API_BASE_URL
 * (or injected directly in tests via ProcurementRepository constructor).
 */
interface ProcurementApiService {
    @GET("api/procurement/overview")
    suspend fun getOverview(): ProcurementOverviewResponseDto

    @GET("api/procurement/seasonal")
    suspend fun getSeasonal(): ProcurementSeasonalResponseDto

    @GET("api/procurement/districts")
    suspend fun getDistricts(
        @Query("commodity") commodity: String? = null,
        @Query("seasonGroup") seasonGroup: String? = null
    ): ProcurementDistrictsResponseDto

    @GET("api/procurement/rbks")
    suspend fun getRbks(
        @Query("district") district: String? = null,
        @Query("mandal") mandal: String? = null,
        @Query("search") search: String? = null,
        @Query("sort") sort: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 1000
    ): ProcurementRbksResponseDto

    @GET("api/procurement/mandals")
    suspend fun getMandals(
        @Query("district") district: String? = null
    ): ProcurementMandalsResponseDto

    @GET("api/procurement/commodities")
    suspend fun getCommodities(): ProcurementCommoditiesResponseDto

    @GET("api/procurement/reports")
    suspend fun getReports(): ProcurementReportsResponseDto
}

/**
 * App-private disk cache (excluded from Android cloud backup & device transfer via
 * backup_rules.xml / data_extraction_rules.xml <exclude domain="file" path="." />).
 */
object ProcurementDiskCache {
    private const val CACHE_FILE_NAME = "procurement_cache.json"

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(ProcurementCacheEnvelope::class.java)

    fun save(context: Context, dataset: ProcurementDataset) {
        runCatching {
            val file = File(context.applicationContext.filesDir, CACHE_FILE_NAME)
            val tmp = File(context.applicationContext.filesDir, "$CACHE_FILE_NAME.tmp")
            val env = ProcurementCacheEnvelope(
                sourceName = dataset.source.name,
                lastSyncEpochMs = dataset.lastSyncEpochMs,
                duplicatesRemoved = dataset.overview.duplicatesRemoved,
                blankMandalRowsNormalized = dataset.overview.blankMandalRowsNormalized,
                seasonRecords = dataset.seasonRecords,
                rbkRecords = dataset.rbkRecords
            )
            tmp.writeText(adapter.toJson(env), Charsets.UTF_8)
            if (tmp.exists()) {
                tmp.renameTo(file)
            }
        }
    }

    fun load(context: Context): ProcurementDataset? = runCatching {
        val file = File(context.applicationContext.filesDir, CACHE_FILE_NAME)
        if (!file.exists() || file.length() == 0L) return null
        val env = adapter.fromJson(file.readText(Charsets.UTF_8)) ?: return null
        val source = runCatching { ProcurementDataSource.valueOf(env.sourceName) }
            .getOrDefault(ProcurementDataSource.CACHED_API)
        ProcurementCsvParser.buildDataset(
            seasonRecords = env.seasonRecords,
            rbkRecords = env.rbkRecords,
            source = source,
            lastSyncEpochMs = env.lastSyncEpochMs,
            isOfflineFallback = true,
            duplicatesRemoved = env.duplicatesRemoved,
            blankMandalRowsNormalized = env.blankMandalRowsNormalized
        )
    }.getOrNull()

    fun clear(context: Context) {
        runCatching {
            File(context.applicationContext.filesDir, CACHE_FILE_NAME).delete()
        }
    }
}

/**
 * Generates PDF reports and CSV exports for APMARKFED Procurement Intelligence.
 * Exports only aggregate/official procurement data — zero farmer PII.
 */
object ProcurementExporter {

    fun writeCsvToUri(context: Context, uri: Uri, csvContent: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csvContent.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: throw IOException("Unable to open destination file.")
    }

    fun buildReportSummary(dataset: ProcurementDataset): ProcurementReportSummary {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return ProcurementReportSummary(
            title = "APMARKFED Procurement Intelligence Report",
            generatedAtIso = isoFmt.format(Date(System.currentTimeMillis())),
            reportingPeriod = dataset.overview.reportingPeriod,
            dataSource = dataset.source.labelEn,
            overview = dataset.overview,
            topDistricts = dataset.districtAggregates.take(10),
            topCommodities = dataset.commodityAggregates.take(10),
            seasonalTotals = dataset.seasonAggregates,
            aggregationNotes = listOf(
                "Both attached season-wise CSVs were verified and deduplicated (${dataset.overview.duplicatesRemoved} exact duplicates removed).",
                "Season-wise (${dataset.overview.seasonWiseDistrictCount} districts, ${dataset.overview.seasonCount} seasons) and RBK-wise (${dataset.overview.rbkDistrictCount} districts, ${dataset.overview.rbkReportingPeriod}) are separate reporting cuts and are never added together.",
                "Farmer counts represent summed row-level participations (a farmer selling across multiple commodities or seasons may be counted in multiple rows).",
                "Blank mandal values (${dataset.overview.blankMandalRowsNormalized} RBK rows) are normalized to UNSPECIFIED."
            )
        )
    }

    fun writePdfReportToUri(context: Context, uri: Uri, dataset: ProcurementDataset): Result<Unit> = runCatching {
        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            val titlePaint = Paint().apply {
                color = Color.rgb(20, 69, 47)
                textSize = 18f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = Color.rgb(78, 92, 83)
                textSize = 10f
                isAntiAlias = true
            }
            val headingPaint = Paint().apply {
                color = Color.rgb(20, 69, 47)
                textSize = 12f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(21, 31, 25)
                textSize = 9.5f
                isAntiAlias = true
            }
            val ov = dataset.overview
            val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)

            var y = 48f
            canvas.drawText("APMARKFED Procurement Intelligence Report", 40f, y, titlePaint)
            y += 18f
            canvas.drawText("Source: ${dataset.source.labelEn}  |  Generated: ${dateFmt.format(Date())}", 40f, y, subPaint)
            y += 14f
            canvas.drawText("Season-wise Period: ${ov.reportingPeriod}  |  RBK-wise Period: ${ov.rbkReportingPeriod}", 40f, y, subPaint)
            y += 26f

            canvas.drawText("1. Season-wise Summary (${ov.seasonWiseRecordCount} unique records; ${ov.duplicatesRemoved} duplicates removed)", 40f, y, headingPaint)
            y += 16f
            canvas.drawText("Total Qty: ${ProcurementCsvParser.formatQtyExact(ov.seasonWiseQtyMts)} MTs  |  Amount: ${ProcurementCsvParser.formatRupeesCompact(ov.seasonWiseAmountRs)}", 40f, y, bodyPaint)
            y += 14f
            canvas.drawText("Farmer Participations (row sum): ${ProcurementCsvParser.formatCount(ov.seasonWiseFarmerParticipations)}  |  Districts: ${ov.seasonWiseDistrictCount}  |  Commodities: ${ov.commodityCount}", 40f, y, bodyPaint)
            y += 14f
            canvas.drawText("Kharif: ${ProcurementCsvParser.formatQty(dataset.kharifSeasonQtyMts)} MTs  |  Rabi: ${ProcurementCsvParser.formatQty(dataset.rabiSeasonQtyMts)} MTs", 40f, y, bodyPaint)
            y += 24f

            canvas.drawText("2. RBK-wise Summary (Separate Subset — Do Not Sum With Above)", 40f, y, headingPaint)
            y += 16f
            canvas.drawText("Total Qty: ${ProcurementCsvParser.formatQtyExact(ov.rbkQtyMts)} MTs  |  Amount: ${ProcurementCsvParser.formatRupeesCompact(ov.rbkAmountRs)}", 40f, y, bodyPaint)
            y += 14f
            canvas.drawText("Farmer-RBK Participations: ${ProcurementCsvParser.formatCount(ov.rbkFarmerParticipations)}  |  Districts: ${ov.rbkDistrictCount}  |  Mandals: ${ov.mandalCount}  |  RBKs: ${ov.uniqueRbkCount}", 40f, y, bodyPaint)
            y += 24f

            canvas.drawText("3. Top 10 Districts (by Season-wise Qty)", 40f, y, headingPaint)
            y += 15f
            dataset.districtAggregates.take(10).forEach { d ->
                canvas.drawText(
                    "#${d.rank} ${d.district}: ${ProcurementCsvParser.formatQty(d.qtyMts)} MTs (${"%.1f".format(Locale.US, d.sharePct)}%) • ${ProcurementCsvParser.formatCount(d.farmerParticipations)} participations",
                    44f,
                    y,
                    bodyPaint
                )
                y += 13f
            }
            y += 14f

            canvas.drawText("4. Top 10 Commodities (by Season-wise Qty)", 40f, y, headingPaint)
            y += 15f
            dataset.commodityAggregates.take(10).forEach { c ->
                canvas.drawText(
                    "#${c.rank} ${c.commodity}: ${ProcurementCsvParser.formatQty(c.qtyMts)} MTs (Kharif ${ProcurementCsvParser.formatQty(c.kharifQtyMts)} / Rabi ${ProcurementCsvParser.formatQty(c.rabiQtyMts)})",
                    44f,
                    y,
                    bodyPaint
                )
                y += 13f
            }
            y += 16f

            canvas.drawText("Aggregation & Data Quality Notes:", 40f, y, headingPaint)
            y += 14f
            val notes = listOf(
                "• Season-wise and RBK-wise datasets represent different reporting cuts; never add them together.",
                "• Farmer counts sum row participations because unique farmer IDs are not in the source CSVs.",
                "• ${ov.blankMandalRowsNormalized} RBK rows had blank Mandal names and were labeled UNSPECIFIED.",
                "• Zero personal farmer contact details or PII are stored or exported by this report."
            )
            notes.forEach { n ->
                canvas.drawText(n, 44f, y, subPaint)
                y += 13f
            }

            doc.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                doc.writeTo(out)
                out.flush()
            } ?: throw IOException("Unable to open PDF output stream.")
        } finally {
            doc.close()
        }
    }
}

data class ProcurementLoadResult(
    val dataset: ProcurementDataset,
    val statusNote: String? = null
)

/**
 * Coordinates live shared backend API sync (when PROCUREMENT_API_BASE_URL is configured),
 * app-private offline disk cache, and bundled deduplicated official APMARKFED CSVs.
 */
class ProcurementRepository(
    private val configuredBaseUrl: String = resolveBuildConfigBaseUrl(),
    private val httpClient: OkHttpClient = defaultClient(),
    private val maxRetries: Int = 2,
    private val retryBaseDelayMs: Long = 300L
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun isRemoteApiConfigured(): Boolean {
        val clean = configuredBaseUrl.trim()
        return clean.startsWith("https://", true) || clean.startsWith("http://", true)
    }

    private fun normalizedBaseUrl(): String {
        val clean = configuredBaseUrl.trim()
        return if (clean.endsWith("/")) clean else "$clean/"
    }

    private fun createApi(): ProcurementApiService {
        return Retrofit.Builder()
            .baseUrl(normalizedBaseUrl())
            .client(httpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ProcurementApiService::class.java)
    }

    suspend fun loadInitial(context: Context): ProcurementLoadResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val cached = ProcurementDiskCache.load(appCtx)
        if (cached != null && cached.seasonRecords.isNotEmpty()) {
            return@withContext ProcurementLoadResult(
                dataset = cached,
                statusNote = if (isRemoteApiConfigured()) "Loaded cached snapshot; tap refresh to sync." else "Loaded local snapshot."
            )
        }
        val bundled = loadBundledOfficialCsvs(appCtx)
        ProcurementDiskCache.save(appCtx, bundled)
        ProcurementLoadResult(
            dataset = bundled,
            statusNote = if (isRemoteApiConfigured()) {
                "Bundled official CSV shown until live API sync completes."
            } else {
                "Using bundled official APMARKFED CSVs (configure PROCUREMENT_API_BASE_URL for live shared backend)."
            }
        )
    }

    suspend fun refresh(context: Context, forceRemote: Boolean = true): ProcurementLoadResult =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            if (forceRemote && isRemoteApiConfigured()) {
                val remoteResult = fetchFromSharedBackend()
                remoteResult.onSuccess { ds ->
                    ProcurementDiskCache.save(appCtx, ds)
                    return@withContext ProcurementLoadResult(
                        dataset = ds,
                        statusNote = "Synced live from shared backend API."
                    )
                }.onFailure { err ->
                    val fallback = ProcurementDiskCache.load(appCtx)?.copy(isOfflineFallback = true)
                        ?: loadBundledOfficialCsvs(appCtx).copy(isOfflineFallback = true)
                    val safeSource = if (fallback.source == ProcurementDataSource.LIVE_API) {
                        fallback.copy(source = ProcurementDataSource.CACHED_API, isOfflineFallback = true)
                    } else fallback
                    return@withContext ProcurementLoadResult(
                        dataset = safeSource,
                        statusNote = "Offline fallback (${err.localizedMessage ?: "backend unreachable"}). Showing ${safeSource.source.labelEn}."
                    )
                }
            }
            val bundled = loadBundledOfficialCsvs(appCtx)
            ProcurementDiskCache.save(appCtx, bundled)
            ProcurementLoadResult(
                dataset = bundled,
                statusNote = if (isRemoteApiConfigured()) {
                    "Refreshed from bundled official CSVs."
                } else {
                    "Verified bundled APMARKFED CSVs (${bundled.overview.duplicatesRemoved} duplicate rows removed). Set PROCUREMENT_API_BASE_URL to connect a shared backend."
                }
            )
        }

    suspend fun fetchFromSharedBackend(): Result<ProcurementDataset> = withContext(Dispatchers.IO) {
        if (!isRemoteApiConfigured()) {
            return@withContext Result.failure(IllegalStateException("PROCUREMENT_API_BASE_URL is not configured"))
        }
        val api = createApi()
        executeWithRetry {
            val overviewResp = api.getOverview()
            val seasonalResp = api.getSeasonal()
            val rbkResp = api.getRbks(page = 1, pageSize = 5000)

            val seasonDedup = ProcurementCsvParser.deduplicateSeasonRecords(seasonalResp.records)
            val syncMs = overviewResp.lastSyncEpochMs ?: System.currentTimeMillis()
            val ds = ProcurementCsvParser.buildDataset(
                seasonRecords = seasonDedup.records,
                rbkRecords = rbkResp.items,
                source = ProcurementDataSource.LIVE_API,
                lastSyncEpochMs = syncMs,
                isOfflineFallback = false,
                duplicatesRemoved = seasonalResp.duplicatesRemoved + seasonDedup.duplicatesRemoved,
                blankMandalRowsNormalized = rbkResp.items.count { it.mandal == ProcurementCsvParser.UNSPECIFIED_MANDAL }
            )
            ds
        }
    }

    fun loadBundledOfficialCsvs(context: Context): ProcurementDataset {
        val assets = context.applicationContext.assets
        val season1 = readAssetText(assets, "procurement/seasonwise_procurement.csv")
        val season2 = readAssetText(assets, "procurement/seasonwise_procurement_alt.csv")
        val rbkText = readAssetText(assets, "procurement/rbk_wise_farmer_data.csv")

        val mergedSeasons = ProcurementCsvParser.mergeAndDeduplicateSeasonWise(season1, season2)
        val parsedRbks = ProcurementCsvParser.parseRbkWiseCsv(rbkText)

        return ProcurementCsvParser.buildDataset(
            seasonRecords = mergedSeasons.records,
            rbkRecords = parsedRbks.records,
            source = ProcurementDataSource.BUNDLED_OFFICIAL_CSV,
            lastSyncEpochMs = System.currentTimeMillis(),
            isOfflineFallback = false,
            duplicatesRemoved = mergedSeasons.duplicatesRemoved,
            blankMandalRowsNormalized = parsedRbks.blankMandalRowsNormalized
        )
    }

    fun parseAndMergeAdminImport(
        existing: ProcurementDataset,
        seasonCsvText: String?,
        rbkCsvText: String?
    ): ProcurementDataset {
        val seasonMerge = if (!seasonCsvText.isNullOrBlank()) {
            val newRows = ProcurementCsvParser.parseSeasonWiseCsv(seasonCsvText)
            ProcurementCsvParser.deduplicateSeasonRecords(existing.seasonRecords + newRows)
        } else {
            SeasonMergeResult(existing.seasonRecords, existing.seasonRecords.size, 0)
        }
        val rbkMerge = if (!rbkCsvText.isNullOrBlank()) {
            val parsed = ProcurementCsvParser.parseRbkWiseCsv(rbkCsvText)
            val combined = (existing.rbkRecords + parsed.records).distinctBy { it.dedupKey }
            RbkParseResult(
                records = combined,
                rawRowsSeen = existing.rbkRecords.size + parsed.rawRowsSeen,
                duplicatesRemoved = parsed.duplicatesRemoved,
                blankMandalRowsNormalized = combined.count { it.mandal == ProcurementCsvParser.UNSPECIFIED_MANDAL }
            )
        } else {
            RbkParseResult(
                records = existing.rbkRecords,
                rawRowsSeen = existing.rbkRecords.size,
                duplicatesRemoved = 0,
                blankMandalRowsNormalized = existing.overview.blankMandalRowsNormalized
            )
        }
        return ProcurementCsvParser.buildDataset(
            seasonRecords = seasonMerge.records,
            rbkRecords = rbkMerge.records,
            source = ProcurementDataSource.ADMIN_IMPORTED_CSV,
            lastSyncEpochMs = System.currentTimeMillis(),
            isOfflineFallback = false,
            duplicatesRemoved = existing.overview.duplicatesRemoved + seasonMerge.duplicatesRemoved + rbkMerge.duplicatesRemoved,
            blankMandalRowsNormalized = rbkMerge.blankMandalRowsNormalized
        )
    }

    private suspend fun <T> executeWithRetry(block: suspend () -> T): Result<T> {
        var lastError: Throwable? = null
        for (attempt in 0..maxRetries) {
            try {
                return Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                lastError = e
                val retryable = e.code() == 429 || e.code() in 500..599
                if (!retryable || attempt == maxRetries) break
                delay(retryBaseDelayMs * (1L shl attempt))
            } catch (e: IOException) {
                lastError = e
                if (attempt == maxRetries) break
                delay(retryBaseDelayMs * (1L shl attempt))
            } catch (e: Exception) {
                lastError = e
                break
            }
        }
        return Result.failure(lastError ?: IOException("Procurement API request failed"))
    }

    private fun readAssetText(assets: android.content.res.AssetManager, path: String): String =
        assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

    companion object {
        fun resolveBuildConfigBaseUrl(): String = runCatching {
            val field = BuildConfig::class.java.getField("PROCUREMENT_API_BASE_URL")
            val raw = (field.get(null) as? String).orEmpty().trim()
            if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else ""
        }.getOrDefault("")

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}
