package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.OutputStreamWriter

enum class CsvExportScope(val label: String, val detail: String) {
    SELECTED_PAIR(
        "Selected Crop & Mandi",
        "~2,180 daily rows (2021-01-01 to today)"
    ),
    ALL_CROPS_FOR_MANDI(
        "All 14 Crops (This Mandi)",
        "~30,500 daily rows across all 14 commodities"
    ),
    ALL_MANDIS_IN_STATE_FOR_CROP(
        "All State Mandis (This Crop)",
        "All AP or Telangana mandi yards for selected crop"
    )
}

object CsvExporter {
    private const val START_DATE_2021 = "2021-01-01"
    private const val HEADER =
        "date,year,month,day,state,district,mandi,commodity,category,min_price_rs_q,max_price_rs_q,modal_price_rs_q,arrivals_tonnes,rainfall_mm,temp_c,price_source,weather_source"

    fun suggestedFileName(
        scope: CsvExportScope,
        state: TargetState,
        district: ApDistrict,
        mandi: String,
        crop: CommodityInfo
    ): String {
        val safeCrop = crop.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val safeMandi = mandi.lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val safeState = state.shortCode.lowercase()
        val endYear = AgriReferenceData.todayIso().take(4)
        return when (scope) {
            CsvExportScope.SELECTED_PAIR ->
                "agrimarket_${safeState}_${safeMandi}_${safeCrop}_2021_${endYear}.csv"
            CsvExportScope.ALL_CROPS_FOR_MANDI ->
                "agrimarket_${safeState}_${safeMandi}_all_14_crops_2021_${endYear}.csv"
            CsvExportScope.ALL_MANDIS_IN_STATE_FOR_CROP ->
                "agrimarket_${safeState}_all_mandis_${safeCrop}_2021_${endYear}.csv"
        }
    }

    /**
     * Streams a day-by-day 2021–2026 CSV directly to the user-selected Uri via SAF.
     * Transparently stamps price_source (REFERENCE_5Y_SERIES or MANUAL_USER) and
     * weather_source (OPEN_METEO_ARCHIVE or SEASONAL_BASELINE) on every row.
     */
    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        scope: CsvExportScope,
        state: TargetState,
        district: ApDistrict,
        mandi: String,
        crop: CommodityInfo,
        userObservations: List<MarketObservation>,
        archiveWeatherByDate: Map<String, DailyArchiveWeather>,
        liveAgmarknetRecords: List<AgmarknetPriceRecord> = emptyList()
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val todayEpoch = System.currentTimeMillis() / 86_400_000L
            val startEpoch = AnalyticsEngine.parseIsoToEpochDay(START_DATE_2021)
            val daysBack = (todayEpoch - startEpoch).toInt().coerceIn(365, 2200)

            val pairs: List<Triple<ApDistrict, String, CommodityInfo>> = when (scope) {
                CsvExportScope.SELECTED_PAIR -> listOf(Triple(district, mandi, crop))
                CsvExportScope.ALL_CROPS_FOR_MANDI -> AgriReferenceData.commodities.map { c ->
                    Triple(district, mandi, c)
                }
                CsvExportScope.ALL_MANDIS_IN_STATE_FOR_CROP ->
                    AgriReferenceData.districtsForState(state).flatMap { d ->
                        d.mandis.map { m -> Triple(d, m, crop) }
                    }
            }

            var rowsWritten = 0
            val out = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open destination file for writing."))

            out.use { stream ->
                BufferedWriter(OutputStreamWriter(stream, Charsets.UTF_8), 32 * 1024).use { writer ->
                    writer.write(HEADER)
                    writer.newLine()

                    for ((d, m, c) in pairs) {
                        val useArchive = if (d.name == district.name) archiveWeatherByDate else emptyMap()
                        val series = AgriReferenceData.buildFiveYearSeries(
                            crop = c,
                            district = d,
                            mandiName = m,
                            userObservations = userObservations,
                            archiveWeatherByDate = useArchive,
                            liveAgmarknetRecords = liveAgmarknetRecords,
                            daysBack = daysBack
                        )
                        for (pt in series) {
                            if (pt.date < START_DATE_2021) continue
                            val year = pt.date.take(4)
                            val month = pt.date.substring(5, 7)
                            val day = pt.date.substring(8, 10)
                            val weatherSrc = if (useArchive.containsKey(pt.date)) {
                                "OPEN_METEO_ARCHIVE"
                            } else {
                                "SEASONAL_BASELINE"
                            }
                            writer.write(
                                buildString(160) {
                                    append(pt.date).append(',')
                                    append(year).append(',')
                                    append(month).append(',')
                                    append(day).append(',')
                                    append(csvCell(pt.state)).append(',')
                                    append(csvCell(pt.district)).append(',')
                                    append(csvCell(pt.market)).append(',')
                                    append(csvCell(pt.crop)).append(',')
                                    append(csvCell(c.category)).append(',')
                                    append("%.2f".format(java.util.Locale.US, pt.minPrice)).append(',')
                                    append("%.2f".format(java.util.Locale.US, pt.maxPrice)).append(',')
                                    append("%.2f".format(java.util.Locale.US, pt.modalPrice)).append(',')
                                    append("%.2f".format(java.util.Locale.US, pt.arrivalsTonnes)).append(',')
                                    append("%.2f".format(java.util.Locale.US, pt.rainfallMm)).append(',')
                                    append("%.2f".format(java.util.Locale.US, pt.tempC)).append(',')
                                    append(csvCell(pt.source)).append(',')
                                    append(weatherSrc)
                                }
                            )
                            writer.newLine()
                            rowsWritten++
                        }
                    }
                    writer.flush()
                }
            }
            Result.success(rowsWritten)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun csvCell(raw: String): String {
        return if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }
}
