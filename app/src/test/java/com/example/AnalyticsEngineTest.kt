package com.example

import com.example.data.AnalyticsEngine
import com.example.data.DataSourceType
import com.example.data.IsolationForestDetector
import com.example.data.PriceSeriesPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AnalyticsEngineTest {

    private fun sampleSeries(
        count: Int,
        arrivalsAvailable: Boolean = true,
        basePrice: Double = 2200.0
    ): List<PriceSeriesPoint> = (0 until count).map { i ->
        val day = (i % 28) + 1
        val month = ((i / 28) % 12) + 1
        val year = 2025 + (i / 336)
        val price = basePrice + (i % 7) * 15.0 + if (i == count / 2) 0.0 else 0.0
        PriceSeriesPoint(
            date = "%04d-%02d-%02d".format(year, month, day),
            state = "Andhra Pradesh",
            district = "Guntur",
            market = "Guntur Mirchi Yard",
            crop = "Tomato",
            minPrice = price - 100.0,
            maxPrice = price + 100.0,
            modalPrice = price,
            arrivalsTonnes = if (arrivalsAvailable) 80.0 + (i % 5) * 6.0 else 0.0,
            rainfallMm = if (i % 6 == 0) 8.5 else 0.0,
            tempC = 28.0 + (i % 4),
            source = if (arrivalsAvailable) "REFERENCE_5Y_SERIES" else "DATA_GOV_AGMARKNET",
            sourceType = if (arrivalsAvailable) DataSourceType.SYNTHETIC_DEMO else DataSourceType.OFFICIAL_API,
            arrivalsAvailable = arrivalsAvailable
        )
    }

    @Test
    fun descriptiveStats_computesCentralTendencySpreadAndShape() {
        val values = listOf(10.0, 20.0, 20.0, 30.0, 40.0, 50.0, 200.0)
        val stats = AnalyticsEngine.descriptiveStats(values)

        assertEquals(7, stats.count)
        assertEquals(52.857, stats.mean, 0.01)
        assertEquals(30.0, stats.median, 0.01)
        assertEquals(20.0, stats.mode, 0.01)
        assertEquals(10.0, stats.min, 0.01)
        assertEquals(200.0, stats.max, 0.01)
        assertTrue(stats.variance > 0.0)
        assertTrue(stats.stdDev > 0.0)
        assertTrue(stats.iqr > 0.0)
        assertTrue(stats.skewness > 1.0) // right-skewed outlier
        assertTrue(stats.kurtosis > 0.0) // heavy tail
    }

    @Test
    fun spearmanAndSafeMape_handleMonotonicAndZeroActuals() {
        val x = listOf(1.0, 2.0, 3.0, 4.0, 5.0)
        val yExp = listOf(1.0, 4.0, 9.0, 16.0, 25.0)
        val yDesc = listOf(50.0, 40.0, 30.0, 20.0, 10.0)

        assertEquals(1.0, AnalyticsEngine.spearmanCorrelation(x, yExp), 1e-6)
        assertEquals(-1.0, AnalyticsEngine.spearmanCorrelation(x, yDesc), 1e-6)

        val mape = AnalyticsEngine.safeMape(
            actual = listOf(0.0, 100.0, 200.0),
            predicted = listOf(50.0, 110.0, 180.0)
        )
        // Average of |10/100|=10% and |20/200|=10% ignoring 0 actual
        assertEquals(10.0, mape, 1e-6)
        assertEquals(0.0, AnalyticsEngine.safeMape(listOf(0.0, 0.0), listOf(5.0, 10.0)), 1e-6)
    }

    @Test
    fun acfPacfAndSeasonalDecompose_produceValidShapes() {
        val seasonalValues = (0 until 42).map { i ->
            2000.0 + i * 5.0 + when (i % 7) {
                0 -> 120.0
                3 -> -110.0
                else -> 10.0
            }
        }
        val acfVals = AnalyticsEngine.acf(seasonalValues, maxLag = 10)
        val pacfVals = AnalyticsEngine.pacf(seasonalValues, maxLag = 10)

        assertEquals(10, acfVals.size)
        assertEquals(10, pacfVals.size)
        assertTrue(acfVals.all { it.isFinite() && it in -1.0..1.0 })
        assertTrue(pacfVals.all { it.isFinite() && it in -1.0..1.0 })

        val decomp = AnalyticsEngine.seasonalDecompose(seasonalValues, period = 7)
        assertEquals(7, decomp.period)
        assertEquals(seasonalValues.size, decomp.trend.size)
        assertEquals(seasonalValues.size, decomp.seasonal.size)
        assertEquals(seasonalValues.size, decomp.residual.size)
        // Reconstructed sum matches original series
        seasonalValues.indices.forEach { i ->
            val recon = decomp.trend[i] + decomp.seasonal[i] + decomp.residual[i]
            assertEquals(seasonalValues[i], recon, 1e-6)
        }
    }

    @Test
    fun robustZScoreAndIsolationForest_flagInjectedPriceShock() {
        val base = sampleSeries(60, arrivalsAvailable = true, basePrice = 2000.0).toMutableList()
        val spikeDate = base[35].date
        base[35] = base[35].copy(
            modalPrice = 5200.0,
            minPrice = 4900.0,
            maxPrice = 5500.0,
            arrivalsTonnes = 5.0
        )

        val robustFlags = AnalyticsEngine.robustZScoreAnomalies(base, threshold = 3.5)
        assertTrue("Expected robust MAD Z-score to flag injected spike", robustFlags.any { it.date == spikeDate })

        val isoFlags = IsolationForestDetector.detect(base, numTrees = 32, sampleSize = 32, scoreThreshold = 0.58)
        assertTrue("Expected Isolation Forest to flag injected shock", isoFlags.any { it.date == spikeDate })
        assertTrue(isoFlags.all { it.anomalyScore.isFinite() && it.anomalyScore in 0.0..1.0 })
    }

    @Test
    fun supplyDemandAnalysis_returnsUnavailableWhenArrivalsMissing() {
        val noArrivals = sampleSeries(25, arrivalsAvailable = false)
        val res = AnalyticsEngine.supplyDemandAnalysis(noArrivals)

        assertEquals("UNAVAILABLE", res.quadrant)
        assertEquals("Arrival Data Unavailable", res.signalTitle)
        assertEquals(0.0, res.supplyIndex, 1e-6)
    }

    @Test
    fun supplyDemandAnalysis_detectsOversupplyWhenArrivalsHighAndPricesFall() {
        val base = sampleSeries(28, arrivalsAvailable = true, basePrice = 2400.0).mapIndexed { i, pt ->
            if (i >= 21) pt.copy(modalPrice = 2100.0, arrivalsTonnes = 180.0)
            else pt.copy(modalPrice = 2400.0, arrivalsTonnes = 80.0)
        }
        val res = AnalyticsEngine.supplyDemandAnalysis(base)

        assertEquals("OVERSUPPLY", res.quadrant)
        assertTrue(res.supplyIndex > 1.12)
        assertTrue(res.priceTrendPct < -1.5)
    }

    @Test
    fun forecastBundle_includesNaiveBaselineAndMetadata() {
        val series = sampleSeries(45, arrivalsAvailable = true, basePrice = 2300.0)
        val fc = AnalyticsEngine.generateForecast(series, horizonDays = 7)

        assertEquals(7, fc.points.size)
        assertTrue(fc.benchmarks.any { it.modelName.contains("Naive", ignoreCase = true) })
        assertTrue(fc.modelName.isNotBlank())
        assertTrue(fc.historyStartDate.isNotBlank())
        assertTrue(fc.historyEndDate.isNotBlank())
        assertTrue(abs(fc.expectedChangePct).isFinite())
        assertTrue(fc.horizonValidated)
    }
}
