package com.example

import com.example.core.SecurityShieldManager
import com.example.data.AgmarknetPriceRecord
import com.example.data.AgriReferenceData
import com.example.data.DataSourceType
import com.example.data.PowerBiExportScope
import com.example.data.PowerBiExporter
import com.example.data.TargetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndPowerBiTest {

    @Test
    fun isSafePowerBiUrl_allowsOnlyHttpsApiPowerBiHost() {
        assertTrue(SecurityShieldManager.isSafePowerBiUrl("https://api.powerbi.com/beta/123/datasets/abc/rows?key=xyz"))

        val rejected = listOf(
            "",
            "http://api.powerbi.com/beta/123/rows",
            "https://localhost/api",
            "https://127.0.0.1/secret",
            "https://169.254.169.254/latest/meta-data",
            "https://user:pass@api.powerbi.com/rows",
            "https://api.powerbi.com.evil.example/rows",
            "javascript:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "https://evil.example/<script>"
        )
        rejected.forEach { url ->
            assertFalse("Expected URL to be rejected: $url", SecurityShieldManager.isSafePowerBiUrl(url))
        }
    }

    @Test
    fun powerBiSuggestedZipName_formatsScopeCorrectly() {
        val crop = AgriReferenceData.commodities.first { it.name == "Dry Chilli" }
        val name = PowerBiExporter.suggestedZipName(
            scope = PowerBiExportScope.SELECTED_PAIR,
            state = TargetState.ANDHRA_PRADESH,
            mandi = "Guntur Mirchi Yard",
            crop = crop
        )
        assertTrue(name.startsWith("AgriMarket_PowerBI_AP_guntur_mirchi_yard_dry_chilli_"))
        assertTrue(name.endsWith(".zip"))
    }

    @Test
    fun dataSourceTypeFromTag_mapsAllKnownSourcesAndDefaultsUnknown() {
        assertEquals(DataSourceType.OFFICIAL_API, DataSourceType.fromTag("DATA_GOV_AGMARKNET"))
        assertEquals(DataSourceType.OFFICIAL_CSV, DataSourceType.fromTag("XLSX_IMPORT"))
        assertEquals(DataSourceType.WEATHER_API, DataSourceType.fromTag("OPEN_METEO_ARCHIVE"))
        assertEquals(DataSourceType.SYNTHETIC_DEMO, DataSourceType.fromTag("REFERENCE_5Y_SERIES"))
        assertEquals(DataSourceType.UNKNOWN_SOURCE, DataSourceType.fromTag("RANDOM_SCRAPER"))
    }

    @Test
    fun buildFiveYearSeries_neverSubstitutesBaseArrivalsForLiveOrCsvRecords() {
        val crop = AgriReferenceData.commodities.first { it.name == "Tomato" }
        val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
        val today = AgriReferenceData.todayIso()

        val liveRecordNoArrivals = AgmarknetPriceRecord(
            dateIso = today,
            state = district.state.displayName,
            district = district.name,
            market = district.primaryMarket,
            commodity = crop.name,
            variety = "Hybrid",
            grade = "FAQ",
            minPrice = 1900.0,
            maxPrice = 2400.0,
            modalPrice = 2150.0,
            arrivalsTonnes = null,
            sourceType = DataSourceType.OFFICIAL_API
        )

        val series = AgriReferenceData.buildFiveYearSeries(
            crop = crop,
            district = district,
            mandiName = district.primaryMarket,
            userObservations = emptyList(),
            archiveWeatherByDate = emptyMap(),
            liveAgmarknetRecords = listOf(liveRecordNoArrivals),
            importedCsvRecords = emptyList(),
            daysBack = 14
        )

        val todayPoint = series.first { it.date == today }
        assertEquals(DataSourceType.OFFICIAL_API, todayPoint.sourceType)
        assertFalse("Missing official arrival must NOT be flagged available", todayPoint.arrivalsAvailable)
        assertEquals("Missing official arrival must stay 0.0, never baseArrivalsTonnes", 0.0, todayPoint.arrivalsTonnes, 1e-6)
        assertEquals(2150.0, todayPoint.modalPrice, 1e-6)
    }
}
