package com.example

import com.example.data.AgriReferenceData
import com.example.data.CsvImporter
import com.example.data.DataQualityAnalyzer
import com.example.data.DataSourceType
import com.example.data.PriceSeriesPoint
import com.example.data.SmartAlertEvaluator
import com.example.data.TargetState
import com.example.data.XlsxExporter
import com.example.data.XlsxImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataIngestionAndQualityTest {

    @Test
    fun csvImporter_deduplicatesTracksMissingAndLeavesNullArrivalsUnfabricated() {
        val rawCsv = """
            Arrival Date,State,District,Market,Commodity,Min Price,Max Price,Modal Price,Arrivals
            14-Dec-2025,Andhra Pradesh,Guntur,Guntur Mirchi Yard,Tomato,1800,2400,2100,95.5
            14-Dec-2025,Andhra Pradesh,Guntur,Guntur Mirchi Yard,Tomato,1800,2400,2100,95.5
            2025-12-15,Andhra Pradesh,Guntur,Guntur Mirchi Yard,Tomato,1900,2500,2200,
            bad-date,Andhra Pradesh,Guntur,Guntur Mirchi Yard,Tomato,1000,1200,1100,20
        """.trimIndent()

        val summary = CsvImporter.parseCsv(rawCsv, "agmarknet_sample.csv")

        assertEquals(2, summary.records.size)
        assertEquals(1, summary.duplicateRows)
        assertEquals(1, summary.skippedRows)
        assertTrue(summary.missingValues >= 2)
        assertEquals(DataSourceType.OFFICIAL_CSV, summary.sourceType)
        assertEquals(95.5, summary.records[0].arrivalsTonnes ?: -1.0, 1e-6)
        assertNull("Missing arrival cell must stay null", summary.records[1].arrivalsTonnes)
    }

    @Test
    fun xlsxExporterAndImporter_roundTripPreservesRowsAndMissingArrivals() {
        val rows = listOf(
            PriceSeriesPoint(
                date = "2025-12-10",
                state = "Andhra Pradesh",
                district = "Guntur",
                market = "Guntur Mirchi Yard",
                crop = "Dry Chilli",
                minPrice = 15200.0,
                maxPrice = 17800.0,
                modalPrice = 16500.0,
                arrivalsTonnes = 42.5,
                rainfallMm = 0.0,
                tempC = 29.0,
                source = "DATA_GOV_AGMARKNET",
                sourceType = DataSourceType.OFFICIAL_API,
                arrivalsAvailable = true
            ),
            PriceSeriesPoint(
                date = "2025-12-11",
                state = "Andhra Pradesh",
                district = "Guntur",
                market = "Guntur Mirchi Yard",
                crop = "Dry Chilli",
                minPrice = 15400.0,
                maxPrice = 18000.0,
                modalPrice = 16700.0,
                arrivalsTonnes = 0.0,
                rainfallMm = 0.0,
                tempC = 28.5,
                source = "DATA_GOV_AGMARKNET",
                sourceType = DataSourceType.OFFICIAL_API,
                arrivalsAvailable = false
            )
        )

        val xlsxBytes = XlsxExporter.buildMinimalXlsx(rows)
        assertTrue(xlsxBytes.isNotEmpty())

        val parsed = XlsxImporter.parseXlsx(ByteArrayInputStream(xlsxBytes), "roundtrip.xlsx")
        assertEquals(2, parsed.records.size)
        assertEquals("2025-12-10", parsed.records[0].dateIso)
        assertEquals(16500.0, parsed.records[0].modalPrice, 0.01)
        assertEquals(42.5, parsed.records[0].arrivalsTonnes ?: -1.0, 0.01)
        assertNull("Exported 'N/A' arrival must import back as null", parsed.records[1].arrivalsTonnes)
    }

    @Test
    fun dataQualityAnalyzer_accuratelyLabelsDemoVsOfficialData() {
        val crop = AgriReferenceData.commodities.first()
        val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
        val demoSeries = AgriReferenceData.buildFiveYearSeries(
            crop = crop,
            district = district,
            mandiName = district.primaryMarket,
            userObservations = emptyList(),
            archiveWeatherByDate = emptyMap(),
            liveAgmarknetRecords = emptyList(),
            importedCsvRecords = emptyList(),
            daysBack = 40
        )

        val report = DataQualityAnalyzer.analyze(demoSeries, csvDuplicates = 2, csvMissingValues = 3, weatherCoveredDays = 10)
        assertEquals(demoSeries.size, report.totalObservations)
        assertEquals(0, report.officialObservations)
        assertEquals(demoSeries.size, report.syntheticObservations)
        assertFalse(report.hasFiveYearOfficialHistory)
        assertEquals(2, report.duplicateKeyCount)
        assertEquals(10, report.weatherCoveredDays)
        assertTrue(report.freshnessLabel.contains("Synthetic", ignoreCase = true))
    }

    @Test
    fun smartAlertEvaluator_emitsStaleAndDataQualityWarnings() {
        val crop = AgriReferenceData.commodities.first()
        val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()

        // Synthetic-only series -> DATA_QUALITY warning
        val demoSeries = listOf(
            PriceSeriesPoint(
                date = "2026-01-01",
                state = district.state.displayName,
                district = district.name,
                market = district.primaryMarket,
                crop = crop.name,
                minPrice = 1800.0,
                maxPrice = 2400.0,
                modalPrice = 2100.0,
                arrivalsTonnes = 80.0,
                rainfallMm = 0.0,
                tempC = 28.0,
                source = "REFERENCE_5Y_SERIES",
                sourceType = DataSourceType.SYNTHETIC_DEMO,
                arrivalsAvailable = true
            )
        )
        val demoAlerts = SmartAlertEvaluator.evaluate(crop, district, demoSeries, null, null, emptyList())
        assertTrue(demoAlerts.any { it.category == "DATA_QUALITY" && it.title.contains("Synthetic", ignoreCase = true) })

        // Old official record without arrivals -> STALE_DATA + DATA_QUALITY
        val staleOfficialSeries = listOf(
            demoSeries.first().copy(
                date = "2025-01-01",
                arrivalsTonnes = 0.0,
                source = "DATA_GOV_AGMARKNET",
                sourceType = DataSourceType.OFFICIAL_API,
                arrivalsAvailable = false
            )
        )
        val staleAlerts = SmartAlertEvaluator.evaluate(crop, district, staleOfficialSeries, null, null, emptyList())
        assertTrue(staleAlerts.any { it.category == "STALE_DATA" })
        assertTrue(staleAlerts.any { it.category == "DATA_QUALITY" && it.title.contains("Arrival Data Unavailable") })
    }
}
