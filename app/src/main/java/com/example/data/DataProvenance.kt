package com.example.data

enum class DataSourceType(val label: String, val isOfficial: Boolean) {
    OFFICIAL_API("Official API", true),
    OFFICIAL_CSV("Official CSV/XLSX", true),
    USER_IMPORTED("User Imported", false),
    WEATHER_API("Weather API", true),
    SYNTHETIC_DEMO("Synthetic Demo", false),
    UNKNOWN_SOURCE("Unknown Source", false);

    companion object {
        fun fromTag(raw: String): DataSourceType = when (raw.uppercase()) {
            "DATA_GOV_AGMARKNET", "AGMARKNET", "OFFICIAL_API", "DATA_GOV" -> OFFICIAL_API
            "CSV_IMPORT", "XLSX_IMPORT", "OFFICIAL_CSV", "OFFICIAL_XLSX" -> OFFICIAL_CSV
            "OPEN_METEO", "OPEN_METEO_ARCHIVE", "WEATHER_API" -> WEATHER_API
            "REFERENCE_5Y_SERIES", "SYNTHETIC_DEMO", "DEMO", "SIMULATED" -> SYNTHETIC_DEMO
            "MANUAL_USER", "USER_IMPORTED" -> USER_IMPORTED
            else -> UNKNOWN_SOURCE
        }
    }
}

data class DataQualityReport(
    val totalObservations: Int,
    val officialObservations: Int,
    val syntheticObservations: Int,
    val unknownObservations: Int,
    val missingArrivalsCount: Int,
    val missingPriceCount: Int,
    val duplicateKeyCount: Int,
    val earliestDate: String,
    val latestDate: String,
    val distinctDistricts: Int,
    val distinctCommodities: Int,
    val weatherCoveredDays: Int,
    val sourceDistribution: Map<DataSourceType, Int>,
    val hasFiveYearOfficialHistory: Boolean,
    val freshnessLabel: String,
    val qualitySummary: String,
    val userImportedObservations: Int = 0
)

object DataQualityAnalyzer {
    fun analyze(
        series: List<PriceSeriesPoint>,
        csvDuplicates: Int = 0,
        csvMissingValues: Int = 0,
        weatherCoveredDays: Int = 0
    ): DataQualityReport {
        if (series.isEmpty()) {
            return DataQualityReport(
                totalObservations = 0,
                officialObservations = 0,
                syntheticObservations = 0,
                unknownObservations = 0,
                missingArrivalsCount = 0,
                missingPriceCount = 0,
                duplicateKeyCount = csvDuplicates,
                earliestDate = "—",
                latestDate = "—",
                distinctDistricts = 0,
                distinctCommodities = 0,
                weatherCoveredDays = weatherCoveredDays,
                sourceDistribution = emptyMap(),
                hasFiveYearOfficialHistory = false,
                freshnessLabel = "No observations",
                qualitySummary = "No observations loaded."
            )
        }

        val dist = linkedMapOf<DataSourceType, Int>()
        var official = 0
        var userImported = 0
        var synthetic = 0
        var unknown = 0
        var missingArrivals = 0
        var missingPrice = 0
        val officialDates = mutableSetOf<String>()
        val seenKeys = HashSet<String>(series.size)
        var dupes = csvDuplicates

        for (pt in series) {
            val st = pt.sourceType
            dist[st] = (dist[st] ?: 0) + 1
            when {
                st.isOfficial -> {
                    official++
                    officialDates.add(pt.date)
                }
                st == DataSourceType.USER_IMPORTED -> userImported++
                st == DataSourceType.SYNTHETIC_DEMO -> synthetic++
                else -> unknown++
            }
            if (!pt.arrivalsAvailable || pt.arrivalsTonnes <= 0.0) missingArrivals++
            if (pt.modalPrice <= 0.0 || pt.minPrice < 0.0 || pt.maxPrice < pt.minPrice) missingPrice++
            val key = "${pt.date}|${pt.district.lowercase()}|${pt.market.lowercase()}|${pt.crop.lowercase()}"
            if (!seenKeys.add(key)) dupes++
        }

        val sortedDates = series.map { it.date }.sorted()
        val earliest = sortedDates.first()
        val latest = sortedDates.last()
        val distinctDistricts = series.map { it.district.lowercase() }.distinct().size
        val distinctCrops = series.map { it.crop.lowercase() }.distinct().size

        val has5YOfficial = if (officialDates.size >= 1400) {
            val minOff = AnalyticsEngine.parseIsoToEpochDay(officialDates.min())
            val maxOff = AnalyticsEngine.parseIsoToEpochDay(officialDates.max())
            (maxOff - minOff) >= 1800L
        } else false

        val ageDays = ((System.currentTimeMillis() / 86_400_000L) - AnalyticsEngine.parseIsoToEpochDay(latest))
            .coerceAtLeast(0L)
        val latestOfficialDate = series.filter { it.sourceType.isOfficial }.maxOfOrNull { it.date }
        val freshness = when {
            latestOfficialDate != null -> {
                val offAge = ((System.currentTimeMillis() / 86_400_000L) -
                    AnalyticsEngine.parseIsoToEpochDay(latestOfficialDate)).coerceAtLeast(0L)
                if (offAge <= 1L) "Fresh official ($latestOfficialDate)"
                else "Official ${offAge}d old ($latestOfficialDate)"
            }
            synthetic > 0 -> "Synthetic baseline only (last $latest, ${ageDays}d ago)"
            else -> "Last obs $latest (${ageDays}d ago)"
        }

        val summary = buildString {
            append("$official official")
            if (userImported > 0) append(", $userImported user imported")
            append(", $synthetic synthetic demo")
            if (missingArrivals > 0) append(", $missingArrivals missing arrivals")
            if (csvMissingValues > 0) append(", $csvMissingValues import missing")
            if (dupes > 0) append(", $dupes duplicates")
            if (!has5YOfficial) append(" • 5Y official history NOT yet verified")
        }

        return DataQualityReport(
            totalObservations = series.size,
            officialObservations = official,
            syntheticObservations = synthetic,
            unknownObservations = unknown,
            missingArrivalsCount = missingArrivals,
            missingPriceCount = missingPrice,
            duplicateKeyCount = dupes,
            earliestDate = earliest,
            latestDate = latest,
            distinctDistricts = distinctDistricts,
            distinctCommodities = distinctCrops,
            weatherCoveredDays = weatherCoveredDays,
            sourceDistribution = dist,
            hasFiveYearOfficialHistory = has5YOfficial,
            freshnessLabel = freshness,
            qualitySummary = summary,
            userImportedObservations = userImported
        )
    }
}
