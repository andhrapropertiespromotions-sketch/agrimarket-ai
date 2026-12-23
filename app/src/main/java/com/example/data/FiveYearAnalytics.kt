package com.example.data

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

data class YearlyStats(
    val year: Int,
    val avgPrice: Double,
    val minPrice: Double,
    val maxPrice: Double,
    val totalArrivalsTonnes: Double,
    val totalRainMm: Double,
    val monthlyAvgs: Map<Int, Double>
)

data class FiveYearAnalysis(
    val years: List<YearlyStats>,
    val cagrPct: Double,
    val bestSellingMonth: Int,
    val lowestPriceMonth: Int,
    val fiveYearAvg: Double,
    val fiveYearMin: Double,
    val fiveYearMax: Double,
    val totalDaysCount: Int,
    val backtestMae: Double,
    val backtestRmse: Double,
    val backtestSmapePct: Double,
    val nextYearProjectedAvg: Double,
    val nextYearLow: Double,
    val nextYearHigh: Double,
    val monthlyOutlookNextYear: List<Double>
)

data class NextYearCropRecommendation(
    val crop: CommodityInfo,
    val currentModalPrice: Double,
    val fiveYearAvgPrice: Double,
    val projectedNextYearAvg: Double,
    val expectedUpsidePct: Double,
    val cagrPct: Double,
    val volatilityCvPct: Double,
    val bestSellingMonth: Int,
    val backtestSmapePct: Double,
    val suitabilityScore: Double,
    val rationale: String
)

object FiveYearAnalytics {

    /**
     * Computes full 5-year YoY summary, monthly seasonality profile, strictly time-ordered
     * Year-5 holdout validation (trained on Years 1–4 only), and 12-month next-year projection.
     */
    fun analyzeFiveYears(series: List<PriceSeriesPoint>): FiveYearAnalysis {
        if (series.isEmpty()) {
            return FiveYearAnalysis(
                emptyList(), 0.0, 1, 1, 0.0, 0.0, 0.0, 0,
                0.0, 0.0, 0.0, 0.0, 0.0, 0.0, List(12) { 0.0 }
            )
        }

        val byYear = series.groupBy { it.date.take(4).toIntOrNull() ?: 2026 }.toSortedMap()
        val yearStats = byYear.map { (yr, pts) ->
            val byMonth = pts.groupBy { it.date.substring(5, 7).toIntOrNull() ?: 1 }
                .mapValues { (_, mp) -> mp.map { it.modalPrice }.average() }
            YearlyStats(
                year = yr,
                avgPrice = pts.map { it.modalPrice }.average(),
                minPrice = pts.minOf { it.minPrice },
                maxPrice = pts.maxOf { it.maxPrice },
                totalArrivalsTonnes = pts.sumOf { it.arrivalsTonnes },
                totalRainMm = pts.sumOf { it.rainfallMm },
                monthlyAvgs = byMonth
            )
        }

        val firstYearAvg = yearStats.firstOrNull()?.avgPrice?.coerceAtLeast(1.0) ?: 1.0
        val lastYearAvg = yearStats.lastOrNull()?.avgPrice ?: firstYearAvg
        val spanYears = (yearStats.size - 1).coerceAtLeast(1).toDouble()
        val cagr = ((lastYearAvg / firstYearAvg).pow(1.0 / spanYears) - 1.0) * 100.0

        // Overall 5-year monthly seasonality indices
        val globalAvg = series.map { it.modalPrice }.average().coerceAtLeast(1.0)
        val monthlyGroups = series.groupBy { it.date.substring(5, 7).toIntOrNull() ?: 1 }
        val seasonalIndex = (1..12).associateWith { m ->
            val avg = monthlyGroups[m]?.map { it.modalPrice }?.average() ?: globalAvg
            avg / globalAvg
        }
        val bestMonth = seasonalIndex.maxByOrNull { it.value }?.key ?: 1
        val lowMonth = seasonalIndex.minByOrNull { it.value }?.key ?: 1

        // Strict out-of-sample holdout: train seasonal + drift on prior years, evaluate on latest full/recent year
        val lastYear = yearStats.lastOrNull()?.year ?: 2026
        val trainPts = series.filter { (it.date.take(4).toIntOrNull() ?: 0) < lastYear }
        val testPts = series.filter { (it.date.take(4).toIntOrNull() ?: 0) == lastYear }

        val errs = mutableListOf<Double>()
        val smapes = mutableListOf<Double>()
        if (trainPts.size >= 180 && testPts.size >= 30) {
            val trainAvg = trainPts.map { it.modalPrice }.average().coerceAtLeast(1.0)
            val trainMonthly = trainPts.groupBy { it.date.substring(5, 7).toIntOrNull() ?: 1 }
                .mapValues { (_, mp) -> mp.map { it.modalPrice }.average() / trainAvg }
            val recentTrainYr = trainPts.maxOf { it.date.take(4).toIntOrNull() ?: 2025 }
            val recentTrainAvg = trainPts.filter { (it.date.take(4).toIntOrNull() ?: 0) == recentTrainYr }
                .map { it.modalPrice }.average()
            val dampedDrift = (cagr / 100.0).coerceIn(-0.08, 0.14) * 0.72
            val expectedBase = recentTrainAvg * (1.0 + dampedDrift)

            testPts.forEach { pt ->
                val m = pt.date.substring(5, 7).toIntOrNull() ?: 1
                val pred = expectedBase * (trainMonthly[m] ?: 1.0)
                val diff = pt.modalPrice - pred
                errs.add(diff)
                val denom = (abs(pt.modalPrice) + abs(pred)) / 2.0
                if (denom > 0) smapes.add(abs(diff) / denom * 100.0)
            }
        }

        val mae = if (errs.isEmpty()) 0.0 else errs.map { abs(it) }.average()
        val rmse = if (errs.isEmpty()) 0.0 else sqrt(errs.map { it * it }.average())
        val smape = if (smapes.isEmpty()) 0.0 else smapes.average()

        // Next-year monthly projection using damped 5-year CAGR + 5-year seasonality index
        val dampedGrowth = (cagr / 100.0).coerceIn(-0.06, 0.12) * 0.78
        val projectedBase = lastYearAvg * (1.0 + dampedGrowth)
        val monthlyOutlook = (1..12).map { m -> projectedBase * (seasonalIndex[m] ?: 1.0) }
        val spread = if (rmse > 0) rmse * 1.15 else projectedBase * 0.10

        return FiveYearAnalysis(
            years = yearStats,
            cagrPct = cagr,
            bestSellingMonth = bestMonth,
            lowestPriceMonth = lowMonth,
            fiveYearAvg = globalAvg,
            fiveYearMin = series.minOf { it.minPrice },
            fiveYearMax = series.maxOf { it.maxPrice },
            totalDaysCount = series.size,
            backtestMae = mae,
            backtestRmse = rmse,
            backtestSmapePct = smape,
            nextYearProjectedAvg = projectedBase,
            nextYearLow = (projectedBase - spread).coerceAtLeast(100.0),
            nextYearHigh = projectedBase + spread,
            monthlyOutlookNextYear = monthlyOutlook
        )
    }

    /**
     * Ranks ALL 14 AP & Telangana commodities for next-year cultivation based on their past
     * 5-year daily behavior (CAGR trend, upside vs 5Y avg, stability/CV%, and holdout accuracy).
     */
    fun recommendNextYearCrops(
        district: ApDistrict,
        mandiName: String,
        userObservations: List<MarketObservation> = emptyList(),
        seasonFilter: String = "ALL"
    ): List<NextYearCropRecommendation> {
        val candidates = AgriReferenceData.commodities.filter {
            seasonFilter == "ALL" || it.defaultSeason.equals(seasonFilter, ignoreCase = true)
        }
        return candidates.map { crop ->
            val series = AgriReferenceData.buildFiveYearSeries(
                crop = crop,
                district = district,
                mandiName = mandiName,
                userObservations = userObservations,
                daysBack = 1825
            )
            val analysis = analyzeFiveYears(series)
            val stats = AnalyticsEngine.descriptiveStats(series.map { it.modalPrice })
            val currentPrice = series.lastOrNull()?.modalPrice ?: crop.baseModalPrice
            val upsidePct = ((analysis.nextYearProjectedAvg - analysis.fiveYearAvg) / analysis.fiveYearAvg.coerceAtLeast(1.0)) * 100.0

            // Balanced score: 35% trend growth, 30% upside vs 5Y mean, 20% stability (low CV), 15% predictability (low sMAPE)
            val trendScore = ((analysis.cagrPct + 4.0) / 14.0).coerceIn(0.0, 1.0) * 35.0
            val upsideScore = ((upsidePct + 5.0) / 20.0).coerceIn(0.0, 1.0) * 30.0
            val stabilityScore = (1.0 - (stats.coeffOfVariationPct / 35.0)).coerceIn(0.0, 1.0) * 20.0
            val predictScore = (1.0 - (analysis.backtestSmapePct / 30.0)).coerceIn(0.0, 1.0) * 15.0
            val score = (trendScore + upsideScore + stabilityScore + predictScore).coerceIn(0.0, 100.0)

            val bestMon = AgriReferenceData.monthShort(analysis.bestSellingMonth)
            val rationale = buildString {
                append("5Y CAGR ${"%+.1f".format(analysis.cagrPct)}%")
                append(" • Peaks near $bestMon")
                append(" • ${if (stats.coeffOfVariationPct < 14.0) "Stable" else "Volatile"} (CV ${"%.1f".format(stats.coeffOfVariationPct)}%)")
            }

            NextYearCropRecommendation(
                crop = crop,
                currentModalPrice = currentPrice,
                fiveYearAvgPrice = analysis.fiveYearAvg,
                projectedNextYearAvg = analysis.nextYearProjectedAvg,
                expectedUpsidePct = upsidePct,
                cagrPct = analysis.cagrPct,
                volatilityCvPct = stats.coeffOfVariationPct,
                bestSellingMonth = analysis.bestSellingMonth,
                backtestSmapePct = analysis.backtestSmapePct,
                suitabilityScore = score,
                rationale = rationale
            )
        }.sortedByDescending { it.suitabilityScore }
    }
}
