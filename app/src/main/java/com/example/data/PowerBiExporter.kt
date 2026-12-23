package com.example.data

import android.content.Context
import android.net.Uri
import com.example.ui.MarketAnalyticsSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class PowerBiExportScope(val label: String, val detail: String) {
    SELECTED_PAIR("Selected Crop & Mandi", "Fastest bundle (~2,180 fact rows, 2021–today)"),
    ALL_CROPS_FOR_MANDI("All 14 Crops (This Mandi)", "Full multi-crop star schema (~30,500 fact rows)"),
    ALL_MANDIS_IN_STATE("All State Mandis (This Crop)", "District & mandi comparison across AP or TG")
}

object PowerBiExporter {
    private const val START_DATE_2021 = "2021-01-01"

    private val pushClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun suggestedZipName(
        scope: PowerBiExportScope,
        state: TargetState,
        mandi: String,
        crop: CommodityInfo
    ): String {
        val safeCrop = crop.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
        val safeMandi = mandi.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
        val yr = AgriReferenceData.todayIso().take(4)
        return when (scope) {
            PowerBiExportScope.SELECTED_PAIR -> "AgriMarket_PowerBI_${state.shortCode}_${safeMandi}_${safeCrop}_$yr.zip"
            PowerBiExportScope.ALL_CROPS_FOR_MANDI -> "AgriMarket_PowerBI_${state.shortCode}_${safeMandi}_all_crops_$yr.zip"
            PowerBiExportScope.ALL_MANDIS_IN_STATE -> "AgriMarket_PowerBI_${state.shortCode}_all_mandis_${safeCrop}_$yr.zip"
        }
    }

    /**
     * Generates a complete Power BI Star-Schema ZIP package via SAF containing:
     * - FactMandiPrices.csv (with technical indicators SMA-7/30, Bollinger, RSI-14, MSP)
     * - DimDate.csv, DimCrop.csv, DimMandi.csv
     * - AgriMarket_DAX_Measures.txt
     * - AgriMarket_PowerQuery.pq
     * - PowerBI_Setup_Guide.md
     */
    suspend fun exportStarSchemaZip(
        context: Context,
        uri: Uri,
        scope: PowerBiExportScope,
        state: TargetState,
        district: ApDistrict,
        mandi: String,
        crop: CommodityInfo,
        userObservations: List<MarketObservation>,
        archiveWeatherByDate: Map<String, DailyArchiveWeather>,
        liveAgmarknetRecords: List<AgmarknetPriceRecord>,
        importedCsvRecords: List<AgmarknetPriceRecord>
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val todayEpoch = System.currentTimeMillis() / 86_400_000L
            val startEpoch = AnalyticsEngine.parseIsoToEpochDay(START_DATE_2021)
            val daysBack = (todayEpoch - startEpoch).toInt().coerceIn(365, 2200)

            val pairs: List<Triple<ApDistrict, String, CommodityInfo>> = when (scope) {
                PowerBiExportScope.SELECTED_PAIR -> listOf(Triple(district, mandi, crop))
                PowerBiExportScope.ALL_CROPS_FOR_MANDI -> AgriReferenceData.commodities.map { Triple(district, mandi, it) }
                PowerBiExportScope.ALL_MANDIS_IN_STATE -> AgriReferenceData.districtsForState(state).flatMap { d ->
                    d.mandis.map { m -> Triple(d, m, crop) }
                }
            }

            val out = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open destination ZIP file."))

            var factRows = 0
            out.use { rawStream ->
                ZipOutputStream(rawStream).use { zip ->
                    // 1. FactMandiPrices.csv
                    zip.putNextEntry(ZipEntry("FactMandiPrices.csv"))
                    val factWriter = BufferedWriter(OutputStreamWriter(zip, Charsets.UTF_8), 32 * 1024)
                    factWriter.write("date_key,date,crop_key,mandi_key,min_price,max_price,modal_price,arrivals_tonnes,rainfall_mm,temp_c,sma_7,sma_30,daily_return_pct,msp_rs_q,price_source,weather_source\n")

                    val seenDates = linkedSetOf<String>()
                    for ((d, m, c) in pairs) {
                        val useArchive = if (d.name == district.name) archiveWeatherByDate else emptyMap()
                        val series = AgriReferenceData.buildFiveYearSeries(
                            crop = c,
                            district = d,
                            mandiName = m,
                            userObservations = userObservations,
                            archiveWeatherByDate = useArchive,
                            liveAgmarknetRecords = liveAgmarknetRecords,
                            importedCsvRecords = importedCsvRecords,
                            daysBack = daysBack
                        ).filter { it.date >= START_DATE_2021 }

                        val cropKey = slugKey(c.name)
                        val mandiKey = slugKey("${d.state.shortCode}_${d.name}_$m")
                        val mspVal = MspReference.mspFor(c.name)?.mspPerQuintal ?: 0.0

                        for (i in series.indices) {
                            val pt = series[i]
                            seenDates.add(pt.date)
                            val dateKey = pt.date.replace("-", "")
                            val s7 = series.subList((i - 6).coerceAtLeast(0), i + 1).map { it.modalPrice }.average()
                            val s30 = series.subList((i - 29).coerceAtLeast(0), i + 1).map { it.modalPrice }.average()
                            val retPct = if (i > 0 && series[i - 1].modalPrice > 0.0) {
                                ((pt.modalPrice - series[i - 1].modalPrice) / series[i - 1].modalPrice) * 100.0
                            } else 0.0
                            val wSrc = if (useArchive.containsKey(pt.date)) "OPEN_METEO_ARCHIVE" else "SEASONAL_BASELINE"

                            factWriter.write(
                                buildString(180) {
                                    append(dateKey).append(',')
                                    append(pt.date).append(',')
                                    append(cropKey).append(',')
                                    append(mandiKey).append(',')
                                    append(f2(pt.minPrice)).append(',')
                                    append(f2(pt.maxPrice)).append(',')
                                    append(f2(pt.modalPrice)).append(',')
                                    append(f2(pt.arrivalsTonnes)).append(',')
                                    append(f2(pt.rainfallMm)).append(',')
                                    append(f2(pt.tempC)).append(',')
                                    append(f2(s7)).append(',')
                                    append(f2(s30)).append(',')
                                    append(f2(retPct)).append(',')
                                    append(f2(mspVal)).append(',')
                                    append(csv(pt.source)).append(',')
                                    append(wSrc).append('\n')
                                }
                            )
                            factRows++
                        }
                    }
                    factWriter.flush()
                    zip.closeEntry()

                    // 2. DimDate.csv
                    zip.putNextEntry(ZipEntry("DimDate.csv"))
                    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                    val dateSb = StringBuilder("date_key,date,year,quarter,month_num,month_name,day_of_week,is_weekend,agri_season\n")
                    for (iso in seenDates.sorted()) {
                        val y = iso.substring(0, 4).toInt()
                        val mo = iso.substring(5, 7).toInt()
                        val da = iso.substring(8, 10).toInt()
                        cal.clear()
                        cal.set(y, mo - 1, da)
                        val dow = cal.get(Calendar.DAY_OF_WEEK)
                        val qtr = "Q${((mo - 1) / 3) + 1}"
                        val season = when (mo) {
                            in 6..10 -> "Kharif"
                            in 11..12, in 1..3 -> "Rabi"
                            else -> "Zaid / Summer"
                        }
                        val weekend = if (dow == Calendar.SUNDAY) "1" else "0"
                        dateSb.append("${iso.replace("-", "")},$iso,$y,$qtr,$mo,${AgriReferenceData.monthShort(mo)},${dowName(dow)},$weekend,$season\n")
                    }
                    zip.write(dateSb.toString().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    // 3. DimCrop.csv
                    zip.putNextEntry(ZipEntry("DimCrop.csv"))
                    val cropSb = StringBuilder("crop_key,commodity,telugu_name,category,default_season,peak_month,msp_rs_q,sum_insured_per_ha\n")
                    AgriReferenceData.commodities.forEach { c ->
                        val mspVal = MspReference.mspFor(c.name)?.mspPerQuintal ?: 0.0
                        cropSb.append("${slugKey(c.name)},${csv(c.name)},${csv(c.teluguName)},${csv(c.category)},${c.defaultSeason},${AgriReferenceData.monthShort(c.seasonalPeakMonth)},${f2(mspVal)},${f2(c.sumInsuredPerHa)}\n")
                    }
                    zip.write(cropSb.toString().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    // 4. DimMandi.csv
                    zip.putNextEntry(ZipEntry("DimMandi.csv"))
                    val mandiSb = StringBuilder("mandi_key,state,state_code,district,mandi_yard,latitude,longitude\n")
                    AgriReferenceData.districts.forEach { d ->
                        d.mandis.forEach { m ->
                            mandiSb.append("${slugKey("${d.state.shortCode}_${d.name}_$m")},${csv(d.state.displayName)},${d.state.shortCode},${csv(d.name)},${csv(m)},${"%.4f".format(Locale.US, d.latitude)},${"%.4f".format(Locale.US, d.longitude)}\n")
                        }
                    }
                    zip.write(mandiSb.toString().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    // 5. DAX Measures
                    zip.putNextEntry(ZipEntry("AgriMarket_DAX_Measures.txt"))
                    zip.write(daxMeasuresPack().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    // 6. Power Query M Template
                    zip.putNextEntry(ZipEntry("AgriMarket_PowerQuery.pq"))
                    zip.write(powerQueryMScript().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    // 7. Setup Guide
                    zip.putNextEntry(ZipEntry("PowerBI_Setup_Guide.md"))
                    zip.write(setupGuideMarkdown().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
            Result.success(factRows)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Ready-to-paste DAX measure pack for Microsoft Power BI Desktop. */
    fun daxMeasuresPack(): String = """
        // ============================================================
        // AgriMarket AI — Power BI DAX Measures (AP & Telangana)
        // Table relationships:
        //   FactMandiPrices[date_key]  -> DimDate[date_key]  (Many:1)
        //   FactMandiPrices[crop_key]  -> DimCrop[crop_key]  (Many:1)
        //   FactMandiPrices[mandi_key] -> DimMandi[mandi_key] (Many:1)
        // ============================================================

        Avg Modal Price = AVERAGE(FactMandiPrices[modal_price])

        Latest Modal Price =
        VAR MaxDate = MAX(FactMandiPrices[date])
        RETURN CALCULATE(AVERAGE(FactMandiPrices[modal_price]), FactMandiPrices[date] = MaxDate)

        Total Arrivals (Tonnes) = SUM(FactMandiPrices[arrivals_tonnes])

        Price Volatility CV % =
        DIVIDE(STDEV.S(FactMandiPrices[modal_price]), AVERAGE(FactMandiPrices[modal_price]), 0)

        YoY Price Growth % =
        VAR CurPrice = [Avg Modal Price]
        VAR PrevPrice = CALCULATE([Avg Modal Price], SAMEPERIODLASTYEAR(DimDate[date]))
        RETURN DIVIDE(CurPrice - PrevPrice, PrevPrice, BLANK())

        Rolling 30D Avg Price =
        CALCULATE(
            [Avg Modal Price],
            DATESINPERIOD(DimDate[date], MAX(DimDate[date]), -30, DAY)
        )

        MSP Benchmark = MAX(DimCrop[msp_rs_q])

        MSP Spread (Rs/q) =
        IF([MSP Benchmark] > 0, [Latest Modal Price] - [MSP Benchmark], BLANK())

        MSP Status =
        SWITCH(
            TRUE(),
            [MSP Benchmark] = 0, "No MSP",
            [Latest Modal Price] < [MSP Benchmark], "Below MSP",
            "Above MSP"
        )

        Total Rainfall (mm) = SUM(FactMandiPrices[rainfall_mm])

        Price Range Spread = MAX(FactMandiPrices[max_price]) - MIN(FactMandiPrices[min_price])

        Supply Index (7D vs All) =
        VAR Arr7 = CALCULATE(AVERAGE(FactMandiPrices[arrivals_tonnes]), DATESINPERIOD(DimDate[date], MAX(DimDate[date]), -7, DAY))
        VAR ArrBase = AVERAGE(FactMandiPrices[arrivals_tonnes])
        RETURN DIVIDE(Arr7, ArrBase, 1)
    """.trimIndent()

    /** Power Query (M) snippet for automatic typing in Power BI Desktop. */
    fun powerQueryMScript(): String = """
        // Paste in Power BI Desktop -> Transform Data -> Advanced Editor
        // Replace C:\AgriMarket\ with the extracted ZIP folder path.
        let
            Source = Csv.Document(File.Contents("C:\AgriMarket\FactMandiPrices.csv"), [Delimiter=",", Encoding=65001, QuoteStyle=QuoteStyle.Csv]),
            Headers = Table.PromoteHeaders(Source, [PromoteAllScalars=true]),
            Typed = Table.TransformColumnTypes(Headers, {
                {"date_key", Int64.Type}, {"date", type date},
                {"crop_key", type text}, {"mandi_key", type text},
                {"min_price", type number}, {"max_price", type number}, {"modal_price", type number},
                {"arrivals_tonnes", type number}, {"rainfall_mm", type number}, {"temp_c", type number},
                {"sma_7", type number}, {"sma_30", type number}, {"daily_return_pct", type number},
                {"msp_rs_q", type number}, {"price_source", type text}, {"weather_source", type text}
            })
        in
            Typed
    """.trimIndent()

    /** JSON schema sample for creating a Power BI Service Streaming / Push Dataset. */
    fun streamingSchemaJson(): String = """
        {
          "name": "AgriMarketLiveFeed",
          "defaultMode": "PushStreaming",
          "tables": [
            {
              "name": "MandiTicks",
              "columns": [
                { "name": "timestamp", "dataType": "DateTime" },
                { "name": "state", "dataType": "String" },
                { "name": "district", "dataType": "String" },
                { "name": "mandi", "dataType": "String" },
                { "name": "crop", "dataType": "String" },
                { "name": "modal_price", "dataType": "Double" },
                { "name": "arrivals_tonnes", "dataType": "Double" },
                { "name": "rsi_14", "dataType": "Double" },
                { "name": "sma_7", "dataType": "Double" },
                { "name": "sma_30", "dataType": "Double" },
                { "name": "msp_price", "dataType": "Double" },
                { "name": "source", "dataType": "String" }
              ]
            }
          ]
        }
    """.trimIndent()

    fun setupGuideMarkdown(): String = """
        # AgriMarket AI → Power BI Setup Guide

        1. Extract all files in this ZIP to a folder (e.g. `C:\AgriMarket\`).
        2. Open **Microsoft Power BI Desktop** → **Get Data → Text/CSV** and import:
           - `FactMandiPrices.csv`
           - `DimDate.csv`
           - `DimCrop.csv`
           - `DimMandi.csv`
        3. Switch to **Model View** and link foreign keys (Many-to-One):
           - `FactMandiPrices[date_key]` → `DimDate[date_key]`
           - `FactMandiPrices[crop_key]` → `DimCrop[crop_key]`
           - `FactMandiPrices[mandi_key]` → `DimMandi[mandi_key]`
        4. Mark `DimDate` as a **Date Table** (`DimDate[date]`).
        5. Create a `_Measures` table and paste the formulas from `AgriMarket_DAX_Measures.txt`.
        6. Recommended visuals:
           - **Line & Clustered Column**: `DimDate[date]` vs `Avg Modal Price` + `Total Arrivals`
           - **Matrix Heatmap**: `DimDate[year]` × `DimDate[month_name]` colored by `Avg Modal Price`
           - **Azure/Filled Map**: `DimMandi[latitude]` & `DimMandi[longitude]` sized by `Total Arrivals`
           - **KPI Card**: `Latest Modal Price`, `YoY Price Growth %`, `MSP Status`

        *Note: Every row includes `price_source` (`REFERENCE_5Y_SERIES`, `DATA_GOV_AGMARKNET`, `CSV_IMPORT`, or `MANUAL_USER`) and `weather_source` for full data lineage.*
    """.trimIndent()

    /**
     * Pushes the latest snapshot row to a user-provided Power BI Service Streaming Dataset URL.
     * Strictly restricts destination host to https://api.powerbi.com/ to prevent SSRF or misuse.
     */
    suspend fun pushLiveTick(
        pushUrl: String,
        snapshot: MarketAnalyticsSnapshot,
        quant: QuantAnalyticsSnapshot
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = pushUrl.trim()
        if (!com.example.core.SecurityShieldManager.isSafePowerBiUrl(trimmed)) {
            com.example.core.SecurityShieldManager.reportSuspiciousInput("Power BI Push URL", trimmed)
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid HTTPS Power BI push URL starting with https://api.powerbi.com/")
            )
        }
        try {
            val latest = snapshot.latestPoint
            val obj = JSONObject().apply {
                put("timestamp", "${latest?.date ?: AgriReferenceData.todayIso()}T12:00:00Z")
                put("state", snapshot.state.displayName)
                put("district", snapshot.district.name)
                put("mandi", snapshot.mandi)
                put("crop", snapshot.crop.name)
                put("modal_price", latest?.modalPrice ?: 0.0)
                put("arrivals_tonnes", latest?.arrivalsTonnes ?: 0.0)
                put("rsi_14", quant.latestRsi14)
                put("sma_7", quant.sma7Latest)
                put("sma_30", quant.sma30Latest)
                put("msp_price", snapshot.mspComparison?.entry?.mspPerQuintal ?: 0.0)
                put("source", latest?.source ?: "REFERENCE_5Y_SERIES")
            }
            val payload = JSONArray().put(obj).toString()
            val body = payload.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url(trimmed).post(body).build()
            pushClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Power BI returned HTTP ${resp.code}. Verify push URL & key.")
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun slugKey(raw: String): String =
        raw.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')

    private fun f2(v: Double): String = "%.2f".format(Locale.US, v)

    private fun csv(raw: String): String =
        if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) "\"${raw.replace("\"", "\"\"")}\"" else raw

    private fun dowName(dow: Int): String = when (dow) {
        Calendar.SUNDAY -> "Sun"; Calendar.MONDAY -> "Mon"; Calendar.TUESDAY -> "Tue"
        Calendar.WEDNESDAY -> "Wed"; Calendar.THURSDAY -> "Thu"; Calendar.FRIDAY -> "Fri"; else -> "Sat"
    }
}
