package com.example

import com.example.data.AgriReferenceData
import com.example.data.MlDeepLearningEngine
import com.example.data.TargetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MlDeepLearningEngineTest {

    @Test
    fun trainAndEvaluate_guardsInsufficientHistory() {
        val crop = AgriReferenceData.commodities.first()
        val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
        val shortSeries = AgriReferenceData.buildFiveYearSeries(
            crop = crop,
            district = district,
            mandiName = district.primaryMarket,
            userObservations = emptyList(),
            archiveWeatherByDate = emptyMap(),
            liveAgmarknetRecords = emptyList(),
            importedCsvRecords = emptyList(),
            daysBack = 30
        )

        val result = MlDeepLearningEngine.trainAndEvaluate(shortSeries.take(30), horizonDays = 7)
        assertTrue(result.leaderboard.isEmpty())
        assertEquals("Insufficient Data", result.currentRegimeName)
    }

    @Test
    fun trainAndEvaluate_usesChronologicalThreeWaySplitAndReportsRequiredBaselines() {
        val crop = AgriReferenceData.commodities.first()
        val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
        val series = AgriReferenceData.buildFiveYearSeries(
            crop = crop,
            district = district,
            mandiName = district.primaryMarket,
            userObservations = emptyList(),
            archiveWeatherByDate = emptyMap(),
            liveAgmarknetRecords = emptyList(),
            importedCsvRecords = emptyList(),
            daysBack = 180
        )

        val result = MlDeepLearningEngine.trainAndEvaluate(series, horizonDays = 7)

        assertTrue("Expected train rows > 0", result.trainRows > 0)
        assertTrue("Expected validation rows > 0", result.validationRows > 0)
        assertTrue("Expected test rows > 0", result.testRows > 0)

        // Supervised windows start at index 7 targeting i+1 -> totalRowsUsed - 8 samples
        val expectedSamples = result.totalRowsUsed - 8
        assertEquals(expectedSamples, result.trainRows + result.validationRows + result.testRows)

        // Required Naive baseline + Val-fit Meta Ensemble present
        assertTrue(result.leaderboard.any { it.name.contains("Naive", ignoreCase = true) && it.family == "Baseline" })
        assertTrue(result.leaderboard.any { it.family == "Ensemble" })
        assertTrue(result.leaderboard.all { it.mae.isFinite() && it.rmse.isFinite() && it.mapePct.isFinite() && it.mapePct >= 0.0 })
        assertEquals(1, result.leaderboard.count { it.isBest })

        // Loss curves and validation permutation importance are finite and non-empty
        assertTrue(result.mlpLossCurve.isNotEmpty() && result.mlpLossCurve.all { it.isFinite() })
        assertTrue(result.gruLossCurve.isNotEmpty() && result.gruLossCurve.all { it.isFinite() })
        assertTrue(result.permImportance.isNotEmpty())
        assertTrue(result.permImportance.all { it.normalizedPct.isFinite() && it.normalizedPct >= 0.0 })
        assertTrue(result.splitNote.contains("65% Train / 15% Val / 20% Test"))
    }
}
