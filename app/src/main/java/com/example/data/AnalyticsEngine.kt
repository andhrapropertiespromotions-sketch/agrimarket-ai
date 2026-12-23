package com.example.data

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

data class DescriptiveStats(
    val count: Int,
    val mean: Double,
    val median: Double,
    val stdDev: Double,
    val variance: Double,
    val min: Double,
    val max: Double,
    val q1: Double,
    val q3: Double,
    val iqr: Double,
    val coeffOfVariationPct: Double,
    val skewness: Double,
    val mode: Double = 0.0,
    val kurtosis: Double = 0.0
)

data class RegressionResult(
    val slope: Double,
    val intercept: Double,
    val rSquared: Double,
    val pearsonR: Double
)

data class AnomalyPoint(
    val date: String,
    val price: Double,
    val zScore: Double,
    val severity: String,
    val reason: String
)

data class SupplyDemandSummary(
    val supplyIndex: Double,
    val recentArrivalsAvg: Double,
    val baselineArrivalsAvg: Double,
    val priceTrendPct: Double,
    val signalTitle: String,
    val signalDetail: String,
    val quadrant: String
)

data class ForecastPoint(
    val dayOffset: Int,
    val date: String,
    val predicted: Double,
    val lowerBound: Double,
    val upperBound: Double
)

data class ModelBenchmark(
    val modelName: String,
    val role: String,
    val mae: Double,
    val rmse: Double,
    val smapePct: Double,
    val intervalCoveragePct: Double?
)

data class ForecastBundle(
    val horizonDays: Int,
    val points: List<ForecastPoint>,
    val benchmarks: List<ModelBenchmark>,
    val trendDirection: String,
    val expectedChangePct: Double,
    val methodologyNote: String,
    val modelName: String = "Holt Damped Trend",
    val modelVersion: String = "1.1-ondevice",
    val trainedAtDate: String = "",
    val historyStartDate: String = "",
    val historyEndDate: String = "",
    val horizonValidated: Boolean = true
)

data class SeasonalDecomposition(
    val trend: List<Double>,
    val seasonal: List<Double>,
    val residual: List<Double>,
    val period: Int
)

data class IsolationAnomaly(
    val date: String,
    val price: Double,
    val arrivalsTonnes: Double,
    val anomalyScore: Double,
    val reason: String
)

data class ProfitBreakdown(
    val gross: Double,
    val commissionAmount: Double,
    val marketFee: Double,
    val transport: Double,
    val packing: Double,
    val storage: Double,
    val netIncome: Double,
    val profit: Double
)

data class StoreOrSellResult(
    val sellNowValue: Double,
    val storeLaterValue: Double,
    val netGain: Double,
    val recommendation: String
)

data class SoilFinding(
    val parameter: String,
    val measured: Double,
    val rangeLabel: String,
    val status: String,
    val note: String
)

data class SoilRuleEvaluation(
    val findings: List<SoilFinding>,
    val retestRecommended: Boolean,
    val ageDays: Long
)

object AnalyticsEngine {

    fun descriptiveStats(values: List<Double>): DescriptiveStats {
        if (values.isEmpty()) {
            return DescriptiveStats(0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val sorted = values.sorted()
        val n = sorted.size
        val mean = sorted.average()
        val median = percentile(sorted, 50.0)
        val variance = if (n > 1) sorted.sumOf { (it - mean).pow(2) } / (n - 1) else 0.0
        val std = sqrt(variance)
        val q1 = percentile(sorted, 25.0)
        val q3 = percentile(sorted, 75.0)
        val iqr = q3 - q1
        val cv = if (mean != 0.0) (std / abs(mean)) * 100.0 else 0.0
        val skew = if (n >= 3 && std > 0.0) {
            sorted.sumOf { ((it - mean) / std).pow(3) } * n / ((n - 1) * (n - 2))
        } else 0.0
        val kurtosis = if (n >= 4 && std > 0.0) {
            val m4 = sorted.sumOf { ((it - mean) / std).pow(4) } / n
            m4 - 3.0 // excess kurtosis (0 for normal)
        } else 0.0
        val mode = sorted
            .groupingBy { (it * 10.0).toLong() / 10.0 }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: median
        return DescriptiveStats(
            count = n,
            mean = mean,
            median = median,
            stdDev = std,
            variance = variance,
            min = sorted.first(),
            max = sorted.last(),
            q1 = q1,
            q3 = q3,
            iqr = iqr,
            coeffOfVariationPct = cv,
            skewness = skew,
            mode = mode,
            kurtosis = kurtosis
        )
    }

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.isEmpty()) return 0.0
        if (sorted.size == 1) return sorted.first()
        val idx = (p / 100.0) * (sorted.size - 1)
        val lo = idx.toInt()
        val hi = (lo + 1).coerceAtMost(sorted.lastIndex)
        val frac = idx - lo
        return sorted[lo] + frac * (sorted[hi] - sorted[lo])
    }

    fun pearsonCorrelation(xs: List<Double>, ys: List<Double>): Double {
        val n = minOf(xs.size, ys.size)
        if (n < 3) return 0.0
        val mx = xs.take(n).average()
        val my = ys.take(n).average()
        var num = 0.0
        var dx2 = 0.0
        var dy2 = 0.0
        for (i in 0 until n) {
            val dx = xs[i] - mx
            val dy = ys[i] - my
            num += dx * dy
            dx2 += dx * dx
            dy2 += dy * dy
        }
        val denom = sqrt(dx2 * dy2)
        return if (denom == 0.0) 0.0 else (num / denom).coerceIn(-1.0, 1.0)
    }

    fun linearRegression(xs: List<Double>, ys: List<Double>): RegressionResult {
        val n = minOf(xs.size, ys.size)
        if (n < 3) return RegressionResult(0.0, 0.0, 0.0, 0.0)
        val mx = xs.take(n).average()
        val my = ys.take(n).average()
        var num = 0.0
        var denom = 0.0
        for (i in 0 until n) {
            val dx = xs[i] - mx
            num += dx * (ys[i] - my)
            denom += dx * dx
        }
        val slope = if (denom == 0.0) 0.0 else num / denom
        val intercept = my - slope * mx
        val r = pearsonCorrelation(xs, ys)
        return RegressionResult(slope, intercept, r * r, r)
    }

    fun spearmanCorrelation(xs: List<Double>, ys: List<Double>): Double {
        val n = minOf(xs.size, ys.size)
        if (n < 3) return 0.0
        fun averageRanks(vals: List<Double>): List<Double> {
            val indexed = vals.mapIndexed { idx, v -> idx to v }.sortedBy { it.second }
            val ranks = DoubleArray(vals.size)
            var i = 0
            while (i < indexed.size) {
                var j = i
                while (j + 1 < indexed.size && indexed[j + 1].second == indexed[i].second) j++
                val avgRank = (i + j) / 2.0 + 1.0
                for (k in i..j) ranks[indexed[k].first] = avgRank
                i = j + 1
            }
            return ranks.toList()
        }
        return pearsonCorrelation(averageRanks(xs.take(n)), averageRanks(ys.take(n)))
    }

    fun safeMape(actual: List<Double>, predicted: List<Double>): Double {
        val n = minOf(actual.size, predicted.size)
        var sum = 0.0
        var count = 0
        for (i in 0 until n) {
            val a = actual[i]
            if (abs(a) < 1e-6) continue
            sum += abs((a - predicted[i]) / a)
            count++
        }
        return if (count == 0) 0.0 else (sum / count) * 100.0
    }

    fun acf(values: List<Double>, maxLag: Int = 14): List<Double> {
        if (values.size < 4) return emptyList()
        val mean = values.average()
        val denom = values.sumOf { (it - mean) * (it - mean) }
        if (denom <= 1e-9) return List(maxLag.coerceAtLeast(0)) { 0.0 }
        val limit = maxLag.coerceIn(1, values.size - 2)
        return (1..limit).map { lag ->
            var num = 0.0
            for (t in lag until values.size) {
                num += (values[t] - mean) * (values[t - lag] - mean)
            }
            (num / denom).coerceIn(-1.0, 1.0)
        }
    }

    /** Durbin-Levinson partial autocorrelation function (PACF) up to maxLag. */
    fun pacf(values: List<Double>, maxLag: Int = 10): List<Double> {
        val r = acf(values, maxLag)
        if (r.isEmpty()) return emptyList()
        val kMax = r.size
        val phi = Array(kMax + 1) { DoubleArray(kMax + 1) }
        val out = MutableList(kMax) { 0.0 }
        phi[1][1] = r[0]
        out[0] = r[0].coerceIn(-1.0, 1.0)
        for (k in 2..kMax) {
            var num = r[k - 1]
            var den = 1.0
            for (j in 1 until k) {
                num -= phi[k - 1][j] * r[k - 1 - j]
                den -= phi[k - 1][j] * r[j - 1]
            }
            val pk = if (abs(den) > 1e-9) (num / den).coerceIn(-1.0, 1.0) else 0.0
            phi[k][k] = pk
            for (j in 1 until k) {
                phi[k][j] = phi[k - 1][j] - pk * phi[k - 1][k - j]
            }
            out[k - 1] = pk
        }
        return out
    }

    /** Additive seasonal decomposition using centered moving average trend. */
    fun seasonalDecompose(values: List<Double>, period: Int = 7): SeasonalDecomposition {
        val p = period.coerceAtLeast(2)
        val n = values.size
        if (n < p * 2) return SeasonalDecomposition(values, List(n) { 0.0 }, List(n) { 0.0 }, p)
        val half = p / 2
        val trend = MutableList(n) { i ->
            val lo = (i - half).coerceAtLeast(0)
            val hi = (i + half).coerceAtMost(n - 1)
            values.subList(lo, hi + 1).average()
        }
        val detrended = DoubleArray(n) { i -> values[i] - trend[i] }
        val seasonMeans = DoubleArray(p)
        for (s in 0 until p) {
            var sum = 0.0
            var cnt = 0
            var idx = s
            while (idx < n) {
                sum += detrended[idx]
                cnt++
                idx += p
            }
            seasonMeans[s] = if (cnt > 0) sum / cnt else 0.0
        }
        val grandMean = seasonMeans.average()
        for (s in 0 until p) seasonMeans[s] -= grandMean
        val seasonal = List(n) { i -> seasonMeans[i % p] }
        val residual = List(n) { i -> values[i] - trend[i] - seasonal[i] }
        return SeasonalDecomposition(trend, seasonal, residual, p)
    }

    /** Robust MAD-based Modified Z-Score anomaly detector (threshold 3.5 per Iglewicz & Hoaglin). */
    fun robustZScoreAnomalies(series: List<PriceSeriesPoint>, threshold: Double = 3.5): List<AnomalyPoint> {
        if (series.size < 8) return emptyList()
        val prices = series.map { it.modalPrice }
        val sorted = prices.sorted()
        val median = percentile(sorted, 50.0)
        val absDevs = prices.map { abs(it - median) }.sorted()
        val mad = percentile(absDevs, 50.0)
        if (mad <= 1e-6) return emptyList()
        return series.mapNotNull { pt ->
            val modZ = 0.6745 * (pt.modalPrice - median) / mad
            if (abs(modZ) >= threshold) {
                AnomalyPoint(
                    date = pt.date,
                    price = pt.modalPrice,
                    zScore = modZ,
                    severity = if (abs(modZ) >= 4.5) "PRICE_SHOCK" else "UNUSUAL",
                    reason = "Robust MAD modified Z-score ${"%.2f".format(modZ)} vs median ₹${"%.0f".format(median)}"
                )
            } else null
        }.reversed()
    }

    fun detectAnomalies(series: List<PriceSeriesPoint>): List<AnomalyPoint> {
        if (series.size < 8) return emptyList()
        val prices = series.map { it.modalPrice }
        val stats = descriptiveStats(prices)
        val iqrLow = stats.q1 - 1.5 * stats.iqr
        val iqrHigh = stats.q3 + 1.5 * stats.iqr

        return series.mapNotNull { point ->
            val z = if (stats.stdDev > 0.0) (point.modalPrice - stats.mean) / stats.stdDev else 0.0
            val iqrFlag = point.modalPrice < iqrLow || point.modalPrice > iqrHigh
            when {
                abs(z) >= 2.2 -> AnomalyPoint(
                    date = point.date,
                    price = point.modalPrice,
                    zScore = z,
                    severity = "PRICE_SHOCK",
                    reason = if (z > 0) "Sharp upward spike (|z|=${"%.2f".format(abs(z))}) vs series mean ₹${"%.0f".format(stats.mean)}"
                    else "Sharp downward drop (|z|=${"%.2f".format(abs(z))}) vs series mean ₹${"%.0f".format(stats.mean)}"
                )
                abs(z) >= 1.65 || iqrFlag -> AnomalyPoint(
                    date = point.date,
                    price = point.modalPrice,
                    zScore = z,
                    severity = "UNUSUAL",
                    reason = "Outside IQR fence (₹${"%.0f".format(iqrLow)}–₹${"%.0f".format(iqrHigh)})"
                )
                else -> null
            }
        }.reversed()
    }

    fun supplyDemandAnalysis(series: List<PriceSeriesPoint>): SupplyDemandSummary {
        if (series.size < 14) {
            return SupplyDemandSummary(
                supplyIndex = 1.0,
                recentArrivalsAvg = 0.0,
                baselineArrivalsAvg = 0.0,
                priceTrendPct = 0.0,
                signalTitle = "Insufficient Data",
                signalDetail = "At least 14 observations are required to compute the supply index.",
                quadrant = "NEUTRAL"
            )
        }
        val recent = series.takeLast(7)
        val baseline = series.dropLast(7)
        val recentWithArr = recent.filter { it.arrivalsAvailable && it.arrivalsTonnes > 0.0 }
        val baseWithArr = baseline.filter { it.arrivalsAvailable && it.arrivalsTonnes > 0.0 }
        val recentPrice = recent.map { it.modalPrice }.average()
        val priorPrice = baseline.takeLast(7).map { it.modalPrice }.average().coerceAtLeast(1.0)
        val priceTrendPct = ((recentPrice - priorPrice) / priorPrice) * 100.0

        if (recentWithArr.isEmpty() || baseWithArr.size < 7) {
            return SupplyDemandSummary(
                supplyIndex = 0.0,
                recentArrivalsAvg = 0.0,
                baselineArrivalsAvg = 0.0,
                priceTrendPct = priceTrendPct,
                signalTitle = "Arrival Data Unavailable",
                signalDetail = "Recent official records omit arrival tonnage; app does not fabricate supply volumes.",
                quadrant = "UNAVAILABLE"
            )
        }

        val recentArr = recentWithArr.map { it.arrivalsTonnes }.average()
        val baseArr = baseWithArr.map { it.arrivalsTonnes }.average().coerceAtLeast(1.0)
        val supplyIndex = recentArr / baseArr

        val highSupply = supplyIndex > 1.12
        val lowSupply = supplyIndex < 0.88
        val rising = priceTrendPct >= 1.5
        val falling = priceTrendPct <= -1.5

        return when {
            highSupply && falling -> SupplyDemandSummary(
                supplyIndex, recentArr, baseArr, priceTrendPct,
                "Oversupply Risk",
                "High arrivals with falling prices. Consider short-term storage or direct industry buyers.",
                "OVERSUPPLY"
            )
            lowSupply && rising -> SupplyDemandSummary(
                supplyIndex, recentArr, baseArr, priceTrendPct,
                "Tight Supply",
                "Lower arrivals pushing prices upward. Compare selling now vs holding briefly.",
                "TIGHT_SUPPLY"
            )
            highSupply && rising -> SupplyDemandSummary(
                supplyIndex, recentArr, baseArr, priceTrendPct,
                "Strong Demand",
                "Prices remain firm despite elevated arrivals — healthy buyer absorption.",
                "STRONG_DEMAND"
            )
            lowSupply && falling -> SupplyDemandSummary(
                supplyIndex, recentArr, baseArr, priceTrendPct,
                "Weak Demand",
                "Soft prices even on lighter arrivals. Compare neighboring districts before selling.",
                "WEAK_DEMAND"
            )
            else -> SupplyDemandSummary(
                supplyIndex, recentArr, baseArr, priceTrendPct,
                "Balanced Market",
                "Arrivals (Index ${"%.2f".format(supplyIndex)}) and modal prices are within normal bounds.",
                "BALANCED"
            )
        }
    }

    /**
     * Time-ordered walk-forward forecast with damped Holt exponential smoothing and empirical residual intervals.
     * Strictly compares against a Naive (last-price) baseline and 7-day Moving Average on the holdout window.
     */
    fun generateForecast(series: List<PriceSeriesPoint>, horizonDays: Int = 7): ForecastBundle {
        val prices = series.map { it.modalPrice }
        if (prices.size < 14) {
            return ForecastBundle(
                horizonDays = horizonDays,
                points = emptyList(),
                benchmarks = emptyList(),
                trendDirection = "UNKNOWN",
                expectedChangePct = 0.0,
                methodologyNote = "Insufficient history (<14 observations) to produce a validated forecast."
            )
        }

        // Fit simple damped trend exponential smoothing (alpha=0.42, beta=0.14, phi=0.84)
        val alpha = 0.42
        val beta = 0.14
        val phi = 0.84
        var level = prices.first()
        var trend = (prices.getOrElse(3) { level } - level) / 3.0

        val oneStepErrors = mutableListOf<Double>()
        val naiveErrors = mutableListOf<Double>()
        val maErrors = mutableListOf<Double>()
        val holdoutStart = (prices.size * 0.72).toInt().coerceAtLeast(7)

        var covered = 0
        var evalCount = 0

        for (i in 1 until prices.size) {
            val predOne = level + phi * trend
            val actual = prices[i]
            val err = actual - predOne
            if (i >= holdoutStart) {
                oneStepErrors.add(err)
                naiveErrors.add(actual - prices[i - 1])
                val maPred = prices.subList((i - 7).coerceAtLeast(0), i).average()
                maErrors.add(actual - maPred)
                val band = (oneStepErrors.map { abs(it) }.average()).coerceAtLeast(actual * 0.04) * 1.65
                if (actual in (predOne - band)..(predOne + band)) covered++
                evalCount++
            }
            val prevLevel = level
            level = alpha * actual + (1 - alpha) * (level + phi * trend)
            trend = beta * (level - prevLevel) + (1 - beta) * phi * trend
        }

        val residualStd = if (oneStepErrors.size > 2) {
            sqrt(oneStepErrors.sumOf { it * it } / oneStepErrors.size)
        } else prices.last() * 0.05

        val lastDateEpoch = parseIsoToEpochDay(series.last().date)
        val forecastPoints = (1..horizonDays).map { h ->
            var dampingSum = 0.0
            var phiPow = phi
            repeat(h) {
                dampingSum += phiPow
                phiPow *= phi
            }
            val pred = (level + dampingSum * trend).coerceAtLeast(100.0)
            val width = 1.28 * residualStd * sqrt(h.toDouble() * 0.75)
            ForecastPoint(
                dayOffset = h,
                date = AgriReferenceData.formatEpochDay(lastDateEpoch + h),
                predicted = pred,
                lowerBound = (pred - width).coerceAtLeast(100.0),
                upperBound = pred + width
            )
        }

        fun mae(errs: List<Double>): Double = if (errs.isEmpty()) 0.0 else errs.map { abs(it) }.average()
        fun rmse(errs: List<Double>): Double = if (errs.isEmpty()) 0.0 else sqrt(errs.map { it * it }.average())
        fun smape(errs: List<Double>): Double {
            if (errs.isEmpty()) return 0.0
            var sum = 0.0
            for (k in errs.indices) {
                val actual = prices[holdoutStart + k]
                val pred = actual - errs[k]
                val denom = (abs(actual) + abs(pred)) / 2.0
                if (denom > 0.0) sum += abs(errs[k]) / denom
            }
            return (sum / errs.size) * 100.0
        }

        val coveragePct = if (evalCount > 0) (covered.toDouble() / evalCount) * 100.0 else null
        val benchmarks = listOf(
            ModelBenchmark("Holt Damped Trend", "Active Forecaster", mae(oneStepErrors), rmse(oneStepErrors), smape(oneStepErrors), coveragePct),
            ModelBenchmark("7-Day Moving Avg", "Statistical Baseline", mae(maErrors), rmse(maErrors), smape(maErrors), null),
            ModelBenchmark("Naive (Last Price)", "Required Benchmark", mae(naiveErrors), rmse(naiveErrors), smape(naiveErrors), null)
        )

        val endPrice = forecastPoints.last().predicted
        val latestPrice = prices.last()
        val changePct = ((endPrice - latestPrice) / latestPrice) * 100.0
        val direction = when {
            changePct > 1.5 -> "UPWARD"
            changePct < -1.5 -> "DOWNWARD"
            else -> "SIDEWAYS"
        }

        val horizonTag = if (horizonDays >= 30) "Experimental 30-day horizon — uncertainty widens substantially."
        else if (horizonDays >= 15) "Medium 15-day horizon — monitor arrival shocks."
        else "7-day walk-forward damped trend estimate with 80% empirical band."

        return ForecastBundle(
            horizonDays = horizonDays,
            points = forecastPoints,
            benchmarks = benchmarks,
            trendDirection = direction,
            expectedChangePct = changePct,
            methodologyNote = "$horizonTag Estimates do not guarantee future prices.",
            modelName = "Holt Damped Trend",
            modelVersion = "1.1-ondevice",
            trainedAtDate = AgriReferenceData.todayIso(),
            historyStartDate = series.first().date,
            historyEndDate = series.last().date,
            horizonValidated = horizonDays <= 15
        )
    }

    fun calculateProfit(
        pricePerQuintal: Double,
        quantityQuintals: Double,
        commissionPct: Double,
        marketFee: Double,
        transport: Double,
        packing: Double,
        storage: Double,
        cultivationCost: Double
    ): ProfitBreakdown {
        val gross = pricePerQuintal * quantityQuintals
        val commissionAmt = gross * (commissionPct / 100.0)
        val netIncome = gross - commissionAmt - marketFee - transport - packing - storage
        val profit = netIncome - cultivationCost
        return ProfitBreakdown(gross, commissionAmt, marketFee, transport, packing, storage, netIncome, profit)
    }

    fun calculateStoreOrSell(
        todayPrice: Double,
        todayQty: Double,
        expectedLaterPrice: Double,
        spoilagePct: Double,
        storageCost: Double,
        extraTransport: Double
    ): StoreOrSellResult {
        val remainingQty = todayQty * (1.0 - (spoilagePct.coerceIn(0.0, 50.0) / 100.0))
        val sellNow = todayPrice * todayQty
        val storeLater = expectedLaterPrice * remainingQty - storageCost - extraTransport
        val gain = storeLater - sellNow
        val rec = when {
            gain > sellNow * 0.03 -> "Short-term storage looks advantageous (+₹${"%.0f".format(gain)} est. gain)"
            gain < -sellNow * 0.02 -> "Selling now preserves higher value vs storing (₹${"%.0f".format(gain)} est. diff)"
            else -> "Marginal difference — weigh price shock risk and buyer liquidity"
        }
        return StoreOrSellResult(sellNow, storeLater, gain, rec)
    }

    fun evaluateSoilReport(
        crop: CommodityInfo,
        nitrogen: Double,
        phosphorus: Double,
        potassium: Double,
        ph: Double,
        ec: Double,
        moisturePct: Double,
        testDateIso: String
    ): SoilRuleEvaluation {
        val r = crop.soilRanges
        val findings = listOf(
            checkRange("Nitrogen (N)", nitrogen, r.nMin, r.nMax, "kg/ha", "Low N often causes yellowing of older leaves.", "Excess N drives leafy growth & pest risk."),
            checkRange("Phosphorus (P)", phosphorus, r.pMin, r.pMax, "kg/ha", "Low P slows root development & flowering.", "High P can lock out micronutrients like zinc."),
            checkRange("Potassium (K)", potassium, r.kMin, r.kMax, "kg/ha", "Low K causes scorched leaf margins & weak fruit.", "High K may compete with calcium/magnesium uptake."),
            checkRange("Soil pH", ph, r.phMin, r.phMax, "pH", "Acidic soil reduces nutrient availability.", "Alkaline soil reduces iron/zinc uptake."),
            if (ec > r.ecMax) SoilFinding("EC (Salinity)", ec, "≤ ${r.ecMax} dS/m", "HIGH", "Elevated salinity stresses roots; check irrigation water.")
            else SoilFinding("EC (Salinity)", ec, "≤ ${r.ecMax} dS/m", "OPTIMAL", "Salinity is within safe crop tolerance."),
            checkRange("Moisture", moisturePct, r.moistureMin, r.moistureMax, "%", "Water stress risk — schedule drip irrigation.", "Over-irrigation risk — ensure drainage to curb root rot.")
        )
        val ageDays = (System.currentTimeMillis() / 86_400_000L) - parseIsoToEpochDay(testDateIso)
        return SoilRuleEvaluation(
            findings = findings,
            retestRecommended = ageDays > 730,
            ageDays = ageDays.coerceAtLeast(0L)
        )
    }

    private fun checkRange(
        param: String, value: Double, min: Double, max: Double, unit: String, lowNote: String, highNote: String
    ): SoilFinding {
        val label = "${"%.1f".format(min)}–${"%.1f".format(max)} $unit"
        return when {
            value < min -> SoilFinding(param, value, label, "LOW", lowNote)
            value > max -> SoilFinding(param, value, label, "HIGH", highNote)
            else -> SoilFinding(param, value, label, "OPTIMAL", "Within indicative target range.")
        }
    }

    fun calculateMatchScore(
        priceRatio: Double,
        distanceScore: Double,
        quantityFit: Double,
        buyerHistory: Double
    ): Double = (
        0.4 * priceRatio.coerceIn(0.0, 1.0) +
            0.3 * distanceScore.coerceIn(0.0, 1.0) +
            0.2 * quantityFit.coerceIn(0.0, 1.0) +
            0.1 * buyerHistory.coerceIn(0.0, 1.0)
        ) * 100.0

    fun parseIsoToEpochDay(iso: String): Long {
        return try {
            val parts = iso.split("-")
            if (parts.size != 3) return System.currentTimeMillis() / 86_400_000L
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            cal.clear()
            cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
            cal.timeInMillis / 86_400_000L
        } catch (_: Exception) {
            System.currentTimeMillis() / 86_400_000L
        }
    }
}

/**
 * Compact pure-Kotlin Isolation Forest (Liu, Ting & Zhou 2008) over [price, dailyReturnPct, rainfall/arrivals]
 * to flag multivariate market outliers without relying on normality assumptions.
 */
object IsolationForestDetector {
    private sealed class IsoNode {
        data class Leaf(val size: Int) : IsoNode()
        data class Split(val feature: Int, val value: Double, val left: IsoNode, val right: IsoNode) : IsoNode()
    }

    fun detect(
        series: List<PriceSeriesPoint>,
        numTrees: Int = 32,
        sampleSize: Int = 64,
        scoreThreshold: Double = 0.62,
        seed: Int = 2026
    ): List<IsolationAnomaly> {
        if (series.size < 20) return emptyList()
        val features = ArrayList<DoubleArray>(series.size - 1)
        for (i in 1 until series.size) {
            val prev = series[i - 1].modalPrice.coerceAtLeast(1.0)
            val ret = ((series[i].modalPrice - prev) / prev) * 100.0
            val volFeature = if (series[i].arrivalsAvailable) series[i].arrivalsTonnes else series[i].rainfallMm
            features.add(doubleArrayOf(series[i].modalPrice, ret, volFeature))
        }
        val psi = sampleSize.coerceIn(16, features.size)
        val maxDepth = kotlin.math.ceil(kotlin.math.log2(psi.toDouble())).toInt().coerceAtLeast(1)
        val rng = kotlin.random.Random(seed)
        val trees = List(numTrees.coerceIn(8, 64)) {
            val sub = List(psi) { features[rng.nextInt(features.size)] }
            buildTree(sub, 0, maxDepth, rng)
        }
        val cPsi = avgPathLength(psi.toDouble())
        val out = mutableListOf<IsolationAnomaly>()
        for (i in features.indices) {
            val avgDepth = trees.sumOf { pathLength(features[i], it, 0) } / trees.size
            val score = 2.0.pow(-avgDepth / cPsi.coerceAtLeast(1e-6))
            if (score >= scoreThreshold) {
                val pt = series[i + 1]
                val ret = features[i][1]
                out.add(
                    IsolationAnomaly(
                        date = pt.date,
                        price = pt.modalPrice,
                        arrivalsTonnes = if (pt.arrivalsAvailable) pt.arrivalsTonnes else 0.0,
                        anomalyScore = score,
                        reason = "Isolation Forest score ${"%.2f".format(score)} (daily move ${"%+.1f".format(ret)}%)"
                    )
                )
            }
        }
        return out.sortedByDescending { it.anomalyScore }
    }

    private fun buildTree(rows: List<DoubleArray>, depth: Int, maxDepth: Int, rng: kotlin.random.Random): IsoNode {
        if (depth >= maxDepth || rows.size <= 1) return IsoNode.Leaf(rows.size)
        val f = rng.nextInt(rows.first().size)
        var minV = Double.MAX_VALUE
        var maxV = -Double.MAX_VALUE
        for (r in rows) {
            val v = r[f]
            if (v < minV) minV = v
            if (v > maxV) maxV = v
        }
        if (maxV - minV <= 1e-9) return IsoNode.Leaf(rows.size)
        val splitVal = minV + rng.nextDouble() * (maxV - minV)
        val left = rows.filter { it[f] < splitVal }
        val right = rows.filter { it[f] >= splitVal }
        if (left.isEmpty() || right.isEmpty()) return IsoNode.Leaf(rows.size)
        return IsoNode.Split(f, splitVal, buildTree(left, depth + 1, maxDepth, rng), buildTree(right, depth + 1, maxDepth, rng))
    }

    private fun pathLength(x: DoubleArray, node: IsoNode, depth: Int): Double = when (node) {
        is IsoNode.Leaf -> depth + avgPathLength(node.size.toDouble())
        is IsoNode.Split -> if (x[node.feature] < node.value) pathLength(x, node.left, depth + 1) else pathLength(x, node.right, depth + 1)
    }

    private fun avgPathLength(n: Double): Double = when {
        n <= 1.0 -> 0.0
        n == 2.0 -> 1.0
        else -> 2.0 * (kotlin.math.ln(n - 1.0) + 0.5772156649) - (2.0 * (n - 1.0) / n)
    }
}

