package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// -------------------------------------------------------------------------
// Feature 1: Official AGMARKNET / data.gov.in CSV Importer (Zero-Permission)
// -------------------------------------------------------------------------

data class CsvImportSummary(
    val records: List<AgmarknetPriceRecord>,
    val skippedRows: Int,
    val sourceFileName: String,
    val duplicateRows: Int = 0,
    val missingValues: Int = 0,
    val sourceType: DataSourceType = DataSourceType.OFFICIAL_CSV
)

object CsvImporter {
    private const val CACHE_FILE = "imported_agmarknet.csv"

    suspend fun importFromUri(context: Context, uri: Uri, displayName: String = "imported.csv"): Result<CsvImportSummary> =
        withContext(Dispatchers.IO) {
            try {
                val rawText = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@withContext Result.failure(IllegalStateException("Could not open CSV file."))

                if (rawText.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Selected CSV file is empty."))
                }

                // Cap cached file size at 6 MB so app-internal storage remains light and fast
                val trimmedBytes = rawText.toByteArray(Charsets.UTF_8)
                if (trimmedBytes.size > 6 * 1024 * 1024) {
                    return@withContext Result.failure(IllegalStateException("CSV exceeds 6 MB limit. Filter by state or year first."))
                }

                val parsed = parseCsv(rawText, displayName)
                if (parsed.records.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("No valid mandi price rows found. Ensure headers include date, commodity/crop, district, and modal price.")
                    )
                }

                // Save locally for automatic reload across app restarts
                File(context.filesDir, CACHE_FILE).writeText(rawText, Charsets.UTF_8)
                Result.success(parsed)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun loadCached(context: Context): List<AgmarknetPriceRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(context.filesDir, CACHE_FILE)
            if (!file.exists()) return@withContext emptyList()
            parseCsv(file.readText(Charsets.UTF_8), CACHE_FILE).records
        }.getOrDefault(emptyList())
    }

    suspend fun clearCached(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(context.filesDir, CACHE_FILE)
            if (file.exists()) file.delete()
        }
    }

    fun parseCsv(rawCsv: String, sourceFileName: String): CsvImportSummary {
        val lines = rawCsv.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.size < 2) return CsvImportSummary(emptyList(), 0, sourceFileName)

        val headers = splitCsvLine(lines.first()).map {
            it.trim().trimStart('\uFEFF').lowercase(Locale.US)
                .replace(" ", "_")
                .replace("(", "")
                .replace(")", "")
                .replace("₹", "")
                .replace("/", "_")
                .replace("__", "_")
        }

        fun colIndex(vararg aliases: String): Int {
            for (alias in aliases) {
                val exact = headers.indexOf(alias)
                if (exact >= 0) return exact
            }
            for (alias in aliases) {
                val partial = headers.indexOfFirst { it.contains(alias) }
                if (partial >= 0) return partial
            }
            return -1
        }

        val idxDate = colIndex("arrival_date", "date", "reported_date", "price_date")
        val idxState = colIndex("state", "statename", "state_name")
        val idxDistrict = colIndex("district", "districtname", "district_name")
        val idxMarket = colIndex("market", "mandi", "market_name", "mandi_name")
        val idxCommodity = colIndex("commodity", "crop", "commodity_name")
        val idxVariety = colIndex("variety")
        val idxGrade = colIndex("grade")
        val idxMin = colIndex("min_price", "min_rs_q", "min_price_rs", "min")
        val idxMax = colIndex("max_price", "max_rs_q", "max_price_rs", "max")
        val idxModal = colIndex("modal_price", "modal_rs_q", "modal_price_rs", "modal", "price")
        val idxArrivals = colIndex("arrivals", "arrival_qty", "arrivals_tonnes", "arrival_tonnes", "quantity")

        if (idxDate < 0 || idxCommodity < 0 || idxModal < 0) {
            return CsvImportSummary(emptyList(), lines.size - 1, sourceFileName)
        }

        val out = ArrayList<AgmarknetPriceRecord>(lines.size.coerceAtMost(10_000))
        val seenKeys = HashSet<String>()
        var skipped = 0
        var duplicates = 0
        var missingVals = 0

        for (i in 1 until lines.size) {
            val cols = splitCsvLine(lines[i])
            if (cols.size <= maxOf(idxDate, idxCommodity, idxModal)) {
                skipped++
                missingVals++
                continue
            }
            val rawDate = cols.getOrNull(idxDate).orEmpty().trim()
            val isoDate = normalizeDate(rawDate)
            val commodity = cols.getOrNull(idxCommodity).orEmpty().trim()
            val modal = cleanNumber(cols.getOrNull(idxModal))
            if (isoDate == null || commodity.isBlank() || modal == null || modal <= 0.0 || modal > 500_000.0) {
                skipped++
                missingVals++
                continue
            }
            val minParsed = cleanNumber(idxMin.takeIf { it >= 0 }?.let { cols.getOrNull(it) })
            val maxParsed = cleanNumber(idxMax.takeIf { it >= 0 }?.let { cols.getOrNull(it) })
            if (minParsed == null) missingVals++
            if (maxParsed == null) missingVals++
            val safeMin = (minParsed ?: modal).coerceAtLeast(0.0).coerceAtMost(modal)
            val safeMax = (maxParsed ?: modal).coerceAtLeast(modal).coerceAtMost(500_000.0)

            val arrivalsParsed = cleanNumber(idxArrivals.takeIf { it >= 0 }?.let { cols.getOrNull(it) })
                ?.takeIf { it > 0.0 }
            if (idxArrivals >= 0 && arrivalsParsed == null) missingVals++

            val state = idxState.takeIf { it >= 0 }?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                .ifBlank { "Andhra Pradesh" }
            val district = idxDistrict.takeIf { it >= 0 }?.let { cols.getOrNull(it)?.trim() }.orEmpty()
            val market = idxMarket.takeIf { it >= 0 }?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                .ifBlank { district }
            val variety = idxVariety.takeIf { it >= 0 }?.let { cols.getOrNull(it)?.trim() }.orEmpty()
            val grade = idxGrade.takeIf { it >= 0 }?.let { cols.getOrNull(it)?.trim() }.orEmpty()

            val dedupKey = "$isoDate|${district.lowercase(Locale.US)}|${market.lowercase(Locale.US)}|${commodity.lowercase(Locale.US)}"
            if (!seenKeys.add(dedupKey)) {
                duplicates++
                continue
            }

            out.add(
                AgmarknetPriceRecord(
                    dateIso = isoDate,
                    state = state,
                    district = district,
                    market = market,
                    commodity = commodity,
                    variety = variety,
                    grade = grade,
                    minPrice = safeMin,
                    maxPrice = safeMax,
                    modalPrice = modal,
                    arrivalsTonnes = arrivalsParsed,
                    sourceType = DataSourceType.OFFICIAL_CSV
                )
            )
            if (out.size >= 15_000) break
        }
        return CsvImportSummary(out, skipped, sourceFileName, duplicates, missingVals, DataSourceType.OFFICIAL_CSV)
    }

    private fun cleanNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace(",", "").replace("₹", "").replace("Rs.", "", ignoreCase = true).trim()
        return cleaned.toDoubleOrNull()
    }

    private fun normalizeDate(raw: String): String? {
        val s = raw.trim()
        if (s.matches(Regex("^\\d{4}-\\d{2}-\\d{2}.*"))) return s.take(10)
        // dd/MM/yyyy or dd-MM-yyyy
        val parts = s.split("/", "-")
        if (parts.size == 3 && parts[2].length == 4) {
            val d = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val y = parts[2].toIntOrNull() ?: return null
            if (y in 2000..2100 && m in 1..12 && d in 1..31) {
                return "%04d-%02d-%02d".format(Locale.US, y, m, d)
            }
        }
        // dd-MMM-yyyy (AGMARKNET portal export format e.g. 14-Dec-2025)
        if (parts.size == 3 && parts[1].length >= 3 && parts[2].length == 4) {
            val d = parts[0].toIntOrNull() ?: return null
            val m = monthFromText(parts[1]) ?: return null
            val y = parts[2].toIntOrNull() ?: return null
            if (y in 2000..2100 && d in 1..31) {
                return "%04d-%02d-%02d".format(Locale.US, y, m, d)
            }
        }
        return null
    }

    private fun monthFromText(token: String): Int? = when (token.lowercase(Locale.US).take(3)) {
        "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4; "may" -> 5; "jun" -> 6
        "jul" -> 7; "aug" -> 8; "sep" -> 9; "oct" -> 10; "nov" -> 11; "dec" -> 12
        else -> null
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = ArrayList<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    sb.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(sb.toString())
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
            i++
        }
        result.add(sb.toString())
        return result
    }
}

// -------------------------------------------------------------------------
// Feature 2: Indicative GoI MSP Comparison & Below-MSP Risk Warning
// -------------------------------------------------------------------------

data class MspEntry(
    val cropName: String,
    val mspPerQuintal: Double,
    val seasonLabel: String,
    val sourceNote: String = "Indicative 2025–26/2026–27 GoI MSP — verify latest rate at cacp.dacnet.nic.in"
)

data class MspComparison(
    val entry: MspEntry,
    val modalPrice: Double,
    val diffPerQuintal: Double,
    val diffPct: Double,
    val isBelowMsp: Boolean
)

object MspReference {
    private val entries = listOf(
        MspEntry("Paddy", 2369.0, "Kharif (Common)"),
        MspEntry("Maize", 2400.0, "Kharif / Rabi"),
        MspEntry("Cotton", 7710.0, "Kharif (Medium Staple)"),
        MspEntry("Red Gram (Tur)", 8000.0, "Kharif"),
        MspEntry("Bengal Gram", 5650.0, "Rabi"),
        MspEntry("Groundnut", 7263.0, "Kharif"),
        MspEntry("Black Gram", 7800.0, "Kharif / Rabi"),
        MspEntry("Green Gram", 8768.0, "Kharif")
    )

    fun mspFor(cropName: String): MspEntry? =
        entries.firstOrNull { it.cropName.equals(cropName, ignoreCase = true) }

    fun compareWithMsp(modalPrice: Double, cropName: String): MspComparison? {
        val entry = mspFor(cropName) ?: return null
        val diff = modalPrice - entry.mspPerQuintal
        val pct = if (entry.mspPerQuintal > 0.0) (diff / entry.mspPerQuintal) * 100.0 else 0.0
        return MspComparison(
            entry = entry,
            modalPrice = modalPrice,
            diffPerQuintal = diff,
            diffPct = pct,
            isBelowMsp = modalPrice < entry.mspPerQuintal
        )
    }
}

// -------------------------------------------------------------------------
// Feature 3: Transport-Adjusted "Best Mandi to Sell" Ranker
// -------------------------------------------------------------------------

data class BestMandiOption(
    val state: TargetState,
    val district: ApDistrict,
    val mandiName: String,
    val modalPrice: Double,
    val distanceKm: Double,
    val transportCostTotal: Double,
    val commissionTotal: Double,
    val netProceedsTotal: Double,
    val netPerQuintal: Double,
    val isCurrentMandi: Boolean
)

object BestMandiFinder {
    fun rankBestMandis(
        originDistrict: ApDistrict,
        currentMandi: String,
        crop: CommodityInfo,
        quantityQuintals: Double,
        transportRatePerKmPerQ: Double,
        commissionPct: Double,
        userObservations: List<MarketObservation>,
        liveAgmarknetRecords: List<AgmarknetPriceRecord>,
        importedCsvRecords: List<AgmarknetPriceRecord>,
        includeBothStates: Boolean = true
    ): List<BestMandiOption> {
        val safeQty = quantityQuintals.coerceAtLeast(1.0)
        val safeRate = transportRatePerKmPerQ.coerceAtLeast(0.0)
        val safeComm = commissionPct.coerceIn(0.0, 20.0)
        val candidateDistricts = if (includeBothStates) {
            AgriReferenceData.districts
        } else {
            AgriReferenceData.districtsForState(originDistrict.state)
        }

        val options = ArrayList<BestMandiOption>()
        for (dist in candidateDistricts) {
            val km = haversineKm(originDistrict.latitude, originDistrict.longitude, dist.latitude, dist.longitude)
            val yard = dist.primaryMarket
            val series = AgriReferenceData.buildFiveYearSeries(
                crop = crop,
                district = dist,
                mandiName = yard,
                userObservations = userObservations,
                liveAgmarknetRecords = liveAgmarknetRecords,
                importedCsvRecords = importedCsvRecords,
                daysBack = 60
            )
            val modal = series.lastOrNull()?.modalPrice ?: crop.baseModalPrice
            val gross = modal * safeQty
            val commAmt = gross * (safeComm / 100.0)
            val transportAmt = km * safeRate * safeQty
            val net = gross - commAmt - transportAmt
            options.add(
                BestMandiOption(
                    state = dist.state,
                    district = dist,
                    mandiName = yard,
                    modalPrice = modal,
                    distanceKm = km,
                    transportCostTotal = transportAmt,
                    commissionTotal = commAmt,
                    netProceedsTotal = net,
                    netPerQuintal = net / safeQty,
                    isCurrentMandi = dist.name == originDistrict.name && yard == currentMandi
                )
            )
        }
        return options.sortedByDescending { it.netPerQuintal }.take(8)
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        if (lat1 == lat2 && lon1 == lon2) return 0.0
        val earthR = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthR * c
    }
}

// -------------------------------------------------------------------------
// Feature 6: Smart Rain, MSP, Peak & Custom Price Alert Evaluator
// -------------------------------------------------------------------------

data class SmartAlertItem(
    val id: String,
    val title: String,
    val detail: String,
    val category: String, // "RAIN", "MSP", "PEAK", "WATCH", "STALE_DATA", "DATA_QUALITY"
    val isUrgent: Boolean,
    val commodity: String = "",
    val district: String = "",
    val market: String = "",
    val observationDate: String = "",
    val sourceType: DataSourceType = DataSourceType.UNKNOWN_SOURCE
)

object SmartAlertEvaluator {
    fun evaluate(
        crop: CommodityInfo,
        district: ApDistrict,
        series: List<PriceSeriesPoint>,
        mspComparison: MspComparison?,
        weather: DistrictWeather?,
        userAlerts: List<PriceAlert>
    ): List<SmartAlertItem> {
        val out = mutableListOf<SmartAlertItem>()
        val latestPt = series.lastOrNull()
        val latest = latestPt?.modalPrice ?: 0.0
        val obsDate = latestPt?.date.orEmpty()
        val obsMarket = latestPt?.market ?: district.primaryMarket
        val obsSource = latestPt?.sourceType ?: DataSourceType.UNKNOWN_SOURCE

        // 1. Heavy rain risk from live Open-Meteo 7-day forecast
        val heavyRainDay = weather?.dailyForecast?.firstOrNull { it.rainMm >= 15.0 }
        if (heavyRainDay != null) {
            out.add(
                SmartAlertItem(
                    id = "smart_rain_${heavyRainDay.date}",
                    title = "Heavy Rain Warning (${heavyRainDay.date})",
                    detail = "${"%.1f".format(heavyRainDay.rainMm)} mm expected in ${district.name}. Cover harvested ${crop.name} and plan drying/transport early.",
                    category = "RAIN",
                    isUrgent = heavyRainDay.rainMm >= 30.0,
                    commodity = crop.name,
                    district = district.name,
                    market = obsMarket,
                    observationDate = heavyRainDay.date,
                    sourceType = DataSourceType.WEATHER_API
                )
            )
        }

        // 2. Below-MSP price alert
        if (mspComparison != null && mspComparison.isBelowMsp) {
            out.add(
                SmartAlertItem(
                    id = "smart_msp_${crop.name}",
                    title = "Trading Below MSP (${crop.name})",
                    detail = "Modal ₹${"%.0f".format(mspComparison.modalPrice)}/q is ₹${"%.0f".format(-mspComparison.diffPerQuintal)}/q below indicative MSP ₹${"%.0f".format(mspComparison.entry.mspPerQuintal)}/q. Consider government procurement centres.",
                    category = "MSP",
                    isUrgent = true,
                    commodity = crop.name,
                    district = district.name,
                    market = obsMarket,
                    observationDate = obsDate,
                    sourceType = obsSource
                )
            )
        }

        // 3. Near 5-year peak opportunity (>= 90th percentile)
        if (series.size >= 90 && latest > 0.0) {
            val sorted = series.map { it.modalPrice }.sorted()
            val p90 = sorted[(sorted.size * 0.90).toInt().coerceAtMost(sorted.lastIndex)]
            if (latest >= p90) {
                out.add(
                    SmartAlertItem(
                        id = "smart_peak_${crop.name}",
                        title = "Near 5-Year Peak Price",
                        detail = "₹${"%.0f".format(latest)}/q is in the top 10% of 5Y prices (90th pct ₹${"%.0f".format(p90)}/q). Good window to compare direct selling.",
                        category = "PEAK",
                        isUrgent = false,
                        commodity = crop.name,
                        district = district.name,
                        market = obsMarket,
                        observationDate = obsDate,
                        sourceType = obsSource
                    )
                )
            }
        }

        // 4. Stale / missing official data warning
        val latestOfficial = series.filter { it.sourceType.isOfficial }.maxByOrNull { it.date }
        if (latestOfficial == null) {
            out.add(
                SmartAlertItem(
                    id = "smart_quality_demo_${crop.name}",
                    title = "Synthetic Baseline Active",
                    detail = "No live AGMARKNET or imported CSV/XLSX rows match ${crop.name} in ${district.name}. Configure DATA_GOV_API_KEY or import official data.",
                    category = "DATA_QUALITY",
                    isUrgent = false,
                    commodity = crop.name,
                    district = district.name,
                    market = obsMarket,
                    observationDate = obsDate,
                    sourceType = DataSourceType.SYNTHETIC_DEMO
                )
            )
        } else {
            val offAgeDays = ((System.currentTimeMillis() / 86_400_000L) -
                AnalyticsEngine.parseIsoToEpochDay(latestOfficial.date)).coerceAtLeast(0L)
            if (offAgeDays > 3L) {
                out.add(
                    SmartAlertItem(
                        id = "smart_stale_${crop.name}_${latestOfficial.date}",
                        title = "Official Feed Stale (${offAgeDays}d old)",
                        detail = "Latest official ${crop.name} record for ${district.name} is dated ${latestOfficial.date}. Sync AGMARKNET or upload a newer CSV/XLSX.",
                        category = "STALE_DATA",
                        isUrgent = offAgeDays > 14L,
                        commodity = crop.name,
                        district = district.name,
                        market = latestOfficial.market,
                        observationDate = latestOfficial.date,
                        sourceType = latestOfficial.sourceType
                    )
                )
            }
            if (!latestOfficial.arrivalsAvailable) {
                out.add(
                    SmartAlertItem(
                        id = "smart_no_arr_${crop.name}_${latestOfficial.date}",
                        title = "Arrival Data Unavailable",
                        detail = "Official record dated ${latestOfficial.date} omitted arrival tonnage; app does not fabricate arrival counts.",
                        category = "DATA_QUALITY",
                        isUrgent = false,
                        commodity = crop.name,
                        district = district.name,
                        market = latestOfficial.market,
                        observationDate = latestOfficial.date,
                        sourceType = latestOfficial.sourceType
                    )
                )
            }
        }

        // 5. Custom Firestore PriceAlert threshold triggers
        userAlerts.filter { it.active }.forEach { al ->
            val cropMatch = al.crop.equals(crop.name, ignoreCase = true)
            val distMatch = al.district.equals(district.name, ignoreCase = true)
            if (cropMatch && distMatch && latest > 0.0) {
                val triggered = (al.condition == "ABOVE" && latest >= al.thresholdPrice) ||
                    (al.condition == "BELOW" && latest <= al.thresholdPrice)
                if (triggered) {
                    out.add(
                        SmartAlertItem(
                            id = "smart_watch_${al.id}",
                            title = "Watch Triggered: ${al.crop} ${al.condition} ₹${"%.0f".format(al.thresholdPrice)}",
                            detail = "Current modal price ₹${"%.0f".format(latest)}/q in ${al.district} met your saved alert rule.",
                            category = "WATCH",
                            isUrgent = al.condition == "BELOW",
                            commodity = al.crop,
                            district = al.district,
                            market = obsMarket,
                            observationDate = obsDate,
                            sourceType = obsSource
                        )
                    )
                }
            }
        }
        return out
    }
}

// -------------------------------------------------------------------------
// Feature 7: WhatsApp-Ready Share Formatter & Android Share Sheet Launcher
// -------------------------------------------------------------------------

object ShareFormatter {
    fun forecastSummaryText(
        state: TargetState,
        district: ApDistrict,
        mandi: String,
        crop: CommodityInfo,
        latestPrice: Double,
        horizonDays: Int,
        trend: String,
        endPred: Double,
        expectedChangePct: Double,
        mspComparison: MspComparison?
    ): String = buildString {
        appendLine("🌾 AgriMarket AI — Market Forecast")
        appendLine("${crop.name} (${crop.teluguName})")
        appendLine("📍 $mandi, ${district.name} (${state.shortCode})")
        appendLine("• Latest Modal: ₹${"%.0f".format(latestPrice)}/q")
        appendLine("• ${horizonDays}D Forecast: ₹${"%.0f".format(endPred)}/q (${"%+.1f".format(expectedChangePct)}%, $trend)")
        if (mspComparison != null) {
            val tag = if (mspComparison.isBelowMsp) "BELOW MSP" else "ABOVE MSP"
            appendLine("• MSP Ref: ₹${"%.0f".format(mspComparison.entry.mspPerQuintal)}/q ($tag)")
        }
        appendLine()
        append("Note: Verify final mandi rates before sale. Shared from AgriMarket AI.")
    }

    fun profitReportText(
        cropName: String,
        districtName: String,
        qtyQuintals: Double,
        mandiNet: Double,
        mandiProfit: Double,
        directNet: Double,
        directProfit: Double
    ): String = buildString {
        val diff = directProfit - mandiProfit
        appendLine("📊 AgriMarket AI — Profit Comparison")
        appendLine("Crop: $cropName • $districtName • ${"%.1f".format(qtyQuintals)} q")
        appendLine("• Intermediary Mandi: Net ₹${"%.0f".format(mandiNet)} | Profit ₹${"%.0f".format(mandiProfit)}")
        appendLine("• Direct to Buyer: Net ₹${"%.0f".format(directNet)} | Profit ₹${"%.0f".format(directProfit)}")
        appendLine(
            if (diff >= 0) "✅ Direct selling earns +₹${"%.0f".format(diff)} more after estimated costs."
            else "ℹ️ Local mandi nets +₹${"%.0f".format(-diff)} more after direct transport."
        )
    }

    fun listingCardText(listing: ProduceListing): String = buildString {
        appendLine("🚜 Direct Farm Produce Available")
        appendLine("Crop: ${listing.crop} (Grade ${listing.grade})")
        appendLine("Location: ${listing.district}")
        appendLine("Quantity: ${"%.1f".format(listing.quantityQuintals)} quintals")
        appendLine("Asking Price: ₹${"%.0f".format(listing.expectedPrice)}/q")
        if (listing.notes.isNotBlank()) appendLine("Note: ${listing.notes}")
        append("Status: ${listing.status.uppercase(Locale.US)} • Shared via AgriMarket AI")
    }

    fun launchShareSheet(context: Context, title: String, body: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(sendIntent, title))
    }
}
