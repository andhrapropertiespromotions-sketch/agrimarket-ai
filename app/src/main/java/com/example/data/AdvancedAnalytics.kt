package com.example.data

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

data class TechnicalPoint(
    val date: String,
    val price: Double,
    val sma7: Double,
    val sma30: Double,
    val upperBand: Double,
    val lowerBand: Double,
    val rsi14: Double
)

data class LagCorrelationPoint(
    val lagDays: Int,
    val arrivalCorr: Double,
    val rainCorr: Double
)

data class HistogramBin(
    val rangeStart: Double,
    val rangeEnd: Double,
    val count: Int,
    val containsCurrent: Boolean
)

data class SeasonalityCell(
    val year: Int,
    val month: Int,
    val avgPrice: Double,
    val normalized: Float // 0f (min) .. 1f (max)
)

data class QuantAnalyticsSnapshot(
    val technicalSeries: List<TechnicalPoint>,
    val latestRsi14: Double,
    val rsiLabel: String,
    val sma7Latest: Double,
    val sma30Latest: Double,
    val momentumSignal: String, // "BULLISH", "BEARISH", "NEUTRAL"
    val bollingerPercentB: Double,
    val annualizedVolPct: Double,
    val maxDrawdownPct: Double,
    val var95DailyPct: Double,
    val p10Price: Double,
    val p90Price: Double,
    val rewardRiskRatio: Double,
    val lagCorrelations: List<LagCorrelationPoint>,
    val histogram: List<HistogramBin>,
    val heatmapCells: List<SeasonalityCell>,
    val heatmapYears: List<Int>,
    val heatmapMin: Double,
    val heatmapMax: Double,
    val corrMatrix: List<List<Double>> // [Price, Arrivals, Rain, Temp]
)

object AdvancedAnalyticsEngine {

    fun compute(series: List<PriceSeriesPoint>): QuantAnalyticsSnapshot {
        if (series.size < 30) {
            return QuantAnalyticsSnapshot(
                technicalSeries = emptyList(),
                latestRsi14 = 50.0,
                rsiLabel = "NEUTRAL",
                sma7Latest = 0.0,
                sma30Latest = 0.0,
                momentumSignal = "NEUTRAL",
                bollingerPercentB = 0.5,
                annualizedVolPct = 0.0,
                maxDrawdownPct = 0.0,
                var95DailyPct = 0.0,
                p10Price = 0.0,
                p90Price = 0.0,
                rewardRiskRatio = 0.0,
                lagCorrelations = emptyList(),
                histogram = emptyList(),
                heatmapCells = emptyList(),
                heatmapYears = emptyList(),
                heatmapMin = 0.0,
                heatmapMax = 0.0,
                corrMatrix = List(4) { List(4) { 0.0 } }
            )
        }

        val prices = series.map { it.modalPrice }
        val n = prices.size

        // Rolling SMA-7, SMA-30, Bollinger (20, 2σ), RSI-14
        val tech = ArrayList<TechnicalPoint>(n)
        var avgGain = 0.0
        var avgLoss = 0.0

        for (i in 0 until n) {
            val s7Start = (i - 6).coerceAtLeast(0)
            val s7 = prices.subList(s7Start, i + 1).average()

            val s30Start = (i - 29).coerceAtLeast(0)
            val s30 = prices.subList(s30Start, i + 1).average()

            val bbStart = (i - 19).coerceAtLeast(0)
            val bbSlice = prices.subList(bbStart, i + 1)
            val bbMean = bbSlice.average()
            val bbVar = if (bbSlice.size > 1) bbSlice.sumOf { (it - bbMean).pow(2) } / bbSlice.size else 0.0
            val bbStd = sqrt(bbVar)

            val rsi = if (i == 0) {
                50.0
            } else {
                val change = prices[i] - prices[i - 1]
                val gain = change.coerceAtLeast(0.0)
                val loss = (-change).coerceAtLeast(0.0)
                if (i <= 14) {
                    avgGain += gain / 14.0
                    avgLoss += loss / 14.0
                } else {
                    avgGain = (avgGain * 13.0 + gain) / 14.0
                    avgLoss = (avgLoss * 13.0 + loss) / 14.0
                }
                if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + (avgGain / avgLoss)))
            }

            tech.add(
                TechnicalPoint(
                    date = series[i].date,
                    price = prices[i],
                    sma7 = s7,
                    sma30 = s30,
                    upperBand = bbMean + 2.0 * bbStd,
                    lowerBand = (bbMean - 2.0 * bbStd).coerceAtLeast(0.0),
                    rsi14 = rsi.coerceIn(0.0, 100.0)
                )
            )
        }

        val lastTech = tech.last()
        val rsiLabel = when {
            lastTech.rsi14 >= 70.0 -> "OVERBOUGHT"
            lastTech.rsi14 <= 30.0 -> "OVERSOLD"
            else -> "NEUTRAL"
        }
        val momentum = when {
            lastTech.sma7 > lastTech.sma30 * 1.015 -> "BULLISH"
            lastTech.sma7 < lastTech.sma30 * 0.985 -> "BEARISH"
            else -> "NEUTRAL"
        }
        val bandSpan = (lastTech.upperBand - lastTech.lowerBand).coerceAtLeast(1.0)
        val pctB = ((lastTech.price - lastTech.lowerBand) / bandSpan).coerceIn(0.0, 1.5)

        // Daily returns risk metrics
        val returns = ArrayList<Double>(n - 1)
        for (i in 1 until n) {
            if (prices[i - 1] > 0.0) {
                returns.add((prices[i] - prices[i - 1]) / prices[i - 1])
            }
        }
        val meanRet = if (returns.isNotEmpty()) returns.average() else 0.0
        val varRet = if (returns.size > 1) returns.sumOf { (it - meanRet).pow(2) } / (returns.size - 1) else 0.0
        val dailyStd = sqrt(varRet)
        val annualizedVol = dailyStd * sqrt(252.0) * 100.0
        val sortedRet = returns.sorted()
        val var95 = if (sortedRet.isNotEmpty()) {
            sortedRet[(sortedRet.size * 0.05).toInt().coerceAtLeast(0)] * 100.0
        } else 0.0
        val rewardRisk = if (dailyStd > 0.0) (meanRet / dailyStd) * sqrt(252.0) else 0.0

        // Max Drawdown
        var peak = prices.first()
        var maxDd = 0.0
        for (p in prices) {
            if (p > peak) peak = p
            val dd = if (peak > 0.0) (peak - p) / peak else 0.0
            if (dd > maxDd) maxDd = dd
        }

        // Percentiles
        val sortedPrices = prices.sorted()
        val p10 = sortedPrices[(sortedPrices.size * 0.10).toInt().coerceAtLeast(0)]
        val p90 = sortedPrices[(sortedPrices.size * 0.90).toInt().coerceAtMost(sortedPrices.lastIndex)]

        // Lag Correlations (0, 3, 7, 14, 21, 30 days)
        val arrivals = series.map { it.arrivalsTonnes }
        val rains = series.map { it.rainfallMm }
        val temps = series.map { it.tempC }
        val lags = listOf(0, 3, 7, 14, 21, 30).mapNotNull { lag ->
            if (lag >= n - 5) return@mapNotNull null
            val shiftedPrice = prices.subList(lag, n)
            val lagArr = arrivals.subList(0, n - lag)
            val lagRain = rains.subList(0, n - lag)
            LagCorrelationPoint(
                lagDays = lag,
                arrivalCorr = AnalyticsEngine.pearsonCorrelation(lagArr, shiftedPrice),
                rainCorr = AnalyticsEngine.pearsonCorrelation(lagRain, shiftedPrice)
            )
        }

        // 10-bin Price Distribution Histogram
        val minP = sortedPrices.first()
        val maxP = sortedPrices.last()
        val binWidth = ((maxP - minP) / 10.0).coerceAtLeast(1.0)
        val counts = IntArray(10)
        for (p in prices) {
            val idx = ((p - minP) / binWidth).toInt().coerceIn(0, 9)
            counts[idx]++
        }
        val latestPrice = prices.last()
        val currentBin = ((latestPrice - minP) / binWidth).toInt().coerceIn(0, 9)
        val histogram = (0 until 10).map { b ->
            HistogramBin(
                rangeStart = minP + b * binWidth,
                rangeEnd = minP + (b + 1) * binWidth,
                count = counts[b],
                containsCurrent = b == currentBin
            )
        }

        // Power BI–style Year × Month Seasonality Heatmap Matrix
        val byYear = series.groupBy { it.date.take(4).toIntOrNull() ?: 2026 }.toSortedMap()
        val yearsList = byYear.keys.toList()
        val rawCells = mutableListOf<Triple<Int, Int, Double>>()
        for ((yr, pts) in byYear) {
            val byMo = pts.groupBy { it.date.substring(5, 7).toIntOrNull() ?: 1 }
            for (m in 1..12) {
                val mp = byMo[m] ?: continue
                rawCells.add(Triple(yr, m, mp.map { it.modalPrice }.average()))
            }
        }
        val hmMin = rawCells.minOfOrNull { it.third } ?: 0.0
        val hmMax = rawCells.maxOfOrNull { it.third } ?: 1.0
        val hmSpan = (hmMax - hmMin).coerceAtLeast(1.0)
        val hmCells = rawCells.map { (y, m, avg) ->
            SeasonalityCell(y, m, avg, ((avg - hmMin) / hmSpan).toFloat().coerceIn(0f, 1f))
        }

        // 4×4 Pearson Correlation Matrix [Price, Arrivals, Rain, Temp]
        val vectors = listOf(prices, arrivals, rains, temps)
        val matrix = vectors.map { a ->
            vectors.map { b ->
                AnalyticsEngine.pearsonCorrelation(a, b)
            }
        }

        return QuantAnalyticsSnapshot(
            technicalSeries = tech.takeLast(90),
            latestRsi14 = lastTech.rsi14,
            rsiLabel = rsiLabel,
            sma7Latest = lastTech.sma7,
            sma30Latest = lastTech.sma30,
            momentumSignal = momentum,
            bollingerPercentB = pctB,
            annualizedVolPct = annualizedVol,
            maxDrawdownPct = maxDd * 100.0,
            var95DailyPct = var95,
            p10Price = p10,
            p90Price = p90,
            rewardRiskRatio = rewardRisk,
            lagCorrelations = lags,
            histogram = histogram,
            heatmapCells = hmCells,
            heatmapYears = yearsList,
            heatmapMin = hmMin,
            heatmapMax = hmMax,
            corrMatrix = matrix
        )
    }

    /** Formats a clean risk interpretation string for executive summary cards. */
    fun riskGrade(annualizedVolPct: Double): String = when {
        abs(annualizedVolPct) < 22.0 -> "LOW RISK"
        abs(annualizedVolPct) < 42.0 -> "MODERATE"
        else -> "HIGH VOL"
    }
}
