package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.AgriNotificationHelper
import com.example.core.NotificationPrefs
import com.example.core.NotificationPrefsStore
import com.example.data.AdvancedAnalyticsEngine
import com.example.data.AgmarknetPriceRecord
import com.example.data.AgriReferenceData
import com.example.data.DailyArchiveWeather
import com.example.data.DailyWeatherItem
import com.example.data.DataGovRepository
import com.example.data.DataQualityAnalyzer
import com.example.data.DataSourceType
import com.example.data.DistrictWeather
import com.example.data.GeminiAiService
import com.example.data.OpenMeteoDiskCache
import com.example.data.OpenMeteoRepository
import com.example.data.PriceSeriesPoint
import com.example.data.SmartAlertItem
import com.example.data.TargetState
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenMeteoAndHardeningTest {

    private fun startServer(handler: (path: String, attempt: Int) -> Pair<Int, String>): Pair<HttpServer, AtomicInteger> {
        val hits = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            val attempt = hits.incrementAndGet()
            val (code, body) = handler(ex.requestURI.path, attempt)
            val bytes = body.toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(code, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        return server to hits
    }

    @Test
    fun openMeteo_forecastParsesRetriesOn503AndHandlesMalformedJson(): Unit = runBlocking {
        val forecastJson = """
            {
              "latitude": 16.3,
              "longitude": 80.43,
              "current": {
                "time": "2026-12-24T09:00",
                "temperature_2m": 31.5,
                "relative_humidity_2m": 64,
                "precipitation": 2.4,
                "wind_speed_10m": 11.2
              },
              "daily": {
                "time": ["2026-12-24", "2026-12-25"],
                "temperature_2m_max": [33.0, 32.0],
                "temperature_2m_min": [22.5, 21.8],
                "precipitation_sum": [1.5, 0.0]
              }
            }
        """.trimIndent()
        val (server, hits) = startServer { _, attempt ->
            if (attempt == 1) 503 to """{"error":"busy"}""" else 200 to forecastJson
        }
        try {
            val base = "http://127.0.0.1:${server.address.port}/"
            val repo = OpenMeteoRepository(
                forecastBaseUrl = base,
                archiveBaseUrl = base,
                maxRetries = 2,
                retryBaseDelayMs = 1L
            )
            val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
            val res = repo.fetchDistrictWeather(district)
            assertTrue("Expected retry success, got ${res.exceptionOrNull()}", res.isSuccess)
            assertEquals(2, hits.get())
            val w = res.getOrThrow()
            assertEquals(31.5, w.tempC, 1e-6)
            assertEquals(64, w.humidityPct)
            assertEquals(2.4, w.precipitationMm, 1e-6)
            assertEquals(2, w.dailyForecast.size)
            assertFalse(w.fromCache)
        } finally {
            server.stop(0)
        }

        val (badServer, _) = startServer { _, _ -> 200 to "{invalid-json" }
        try {
            val badBase = "http://127.0.0.1:${badServer.address.port}/"
            val badRepo = OpenMeteoRepository(badBase, badBase, maxRetries = 1, retryBaseDelayMs = 1L)
            val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
            val fail = badRepo.fetchDistrictWeather(district)
            assertTrue("Malformed JSON must return failure", fail.isFailure)
        } finally {
            badServer.stop(0)
        }
    }

    @Test
    fun openMeteo_archiveParsesHistoricalSeries(): Unit = runBlocking {
        val archiveJson = """
            {
              "latitude": 16.3,
              "longitude": 80.43,
              "daily": {
                "time": ["2025-12-01", "2025-12-02", "2025-12-03"],
                "temperature_2m_mean": [26.4, null, 25.1],
                "precipitation_sum": [0.0, 4.2, 1.1]
              }
            }
        """.trimIndent()
        val (server, _) = startServer { _, _ -> 200 to archiveJson }
        try {
            val base = "http://127.0.0.1:${server.address.port}/"
            val repo = OpenMeteoRepository(base, base, maxRetries = 1, retryBaseDelayMs = 1L)
            val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
            val res = repo.fetchFiveYearArchiveWeather(district)
            assertTrue(res.isSuccess)
            val map = res.getOrThrow()
            // Null mean temperature row must be skipped cleanly
            assertEquals(2, map.size)
            assertEquals(26.4, map["2025-12-01"]?.tempMeanC ?: -1.0, 1e-6)
            assertEquals(1.1, map["2025-12-03"]?.rainMm ?: -1.0, 1e-6)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun openMeteoDiskCache_roundTripsForecastAndArchive(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        OpenMeteoDiskCache.clearAll(ctx)
        val ts = 1_766_000_000_000L
        val weather = DistrictWeather(
            districtName = "Guntur",
            tempC = 29.5,
            humidityPct = 70,
            windKmh = 9.0,
            precipitationMm = 3.2,
            observedAt = "2026-12-24T08:00",
            dailyForecast = listOf(DailyWeatherItem("2026-12-24", 32.0, 21.0, 3.2)),
            source = "Open-Meteo Live API",
            fromCache = false,
            fetchedAtEpochMs = ts
        )
        OpenMeteoDiskCache.saveForecast(ctx, weather)
        val loaded = OpenMeteoDiskCache.loadForecast(ctx, "Guntur")
        assertNotNull(loaded)
        assertTrue(loaded!!.fromCache)
        assertEquals(ts, loaded.fetchedAtEpochMs)
        assertEquals(29.5, loaded.tempC, 1e-6)
        assertEquals(1, loaded.dailyForecast.size)

        val arch = mapOf(
            "2025-12-01" to DailyArchiveWeather("2025-12-01", 26.2, 0.5),
            "2025-12-02" to DailyArchiveWeather("2025-12-02", 25.8, 2.0)
        )
        OpenMeteoDiskCache.saveArchive(ctx, "Guntur", arch)
        val loadedArch = OpenMeteoDiskCache.loadArchive(ctx, "Guntur")
        assertNotNull(loadedArch)
        assertEquals(2, loadedArch!!.size)
        assertEquals(2.0, loadedArch["2025-12-02"]?.rainMm ?: -1.0, 1e-6)

        OpenMeteoDiskCache.clearAll(ctx)
        assertNull(OpenMeteoDiskCache.loadForecast(ctx, "Guntur"))
        assertNull(OpenMeteoDiskCache.loadArchive(ctx, "Guntur"))
    }

    @Test
    fun provenanceAndFilters_separateUserImportedFromOfficialApi() {
        assertEquals(DataSourceType.USER_IMPORTED, DataSourceType.fromTag("MANUAL_USER"))
        assertFalse(DataSourceType.USER_IMPORTED.isOfficial)
        assertEquals(DataSourceType.OFFICIAL_API, DataSourceType.fromTag("DATA_GOV_AGMARKNET"))
        assertTrue(DataSourceType.OFFICIAL_API.isOfficial)
        assertEquals(DataSourceType.OFFICIAL_CSV, DataSourceType.fromTag("XLSX_IMPORT"))
        assertEquals(DataSourceType.SYNTHETIC_DEMO, DataSourceType.fromTag("REFERENCE_5Y_SERIES"))

        val points = listOf(
            PriceSeriesPoint("2025-12-10", "Andhra Pradesh", "Guntur", "Guntur", "Tomato", 1800.0, 2200.0, 2000.0, 12.0, 0.0, 28.0, "DATA_GOV_AGMARKNET"),
            PriceSeriesPoint("2025-12-11", "Andhra Pradesh", "Guntur", "Guntur", "Tomato", 1900.0, 2300.0, 2100.0, 10.0, 0.0, 28.0, "MANUAL_USER"),
            PriceSeriesPoint("2025-12-12", "Andhra Pradesh", "Guntur", "Guntur", "Tomato", 1950.0, 2250.0, 2050.0, 0.0, 0.0, 28.0, "REFERENCE_5Y_SERIES")
        )
        val report = DataQualityAnalyzer.analyze(points)
        assertEquals(1, report.officialObservations)
        assertEquals(1, report.userImportedObservations)
        assertEquals(1, report.syntheticObservations)
        assertTrue(report.qualitySummary.contains("user imported"))

        val rows = listOf(
            AgmarknetPriceRecord("2025-12-10", "Andhra Pradesh", "Guntur", "Guntur", "Tomato", "", "", 1800.0, 2200.0, 2000.0, null),
            AgmarknetPriceRecord("2025-12-12", "Telangana", "Warangal", "Enamula", "Dry Chilli", "", "", 14000.0, 15500.0, 15000.0, 20.0),
            AgmarknetPriceRecord("2025-12-15", "Andhra Pradesh", "Kurnool", "Kurnool", "Onion", "", "", 1700.0, 2300.0, 2100.0, null)
        )
        assertEquals(2, DataGovRepository.filterRecords(rows, state = TargetState.ANDHRA_PRADESH).size)
        assertEquals(1, DataGovRepository.filterRecords(rows, state = TargetState.TELANGANA, commodityFilter = "chilli").size)
        assertEquals(1, DataGovRepository.filterRecords(rows, marketFilter = "kurnool").size)
        assertEquals(2, DataGovRepository.filterRecords(rows, fromDateIso = "2025-12-11", toDateIso = "2025-12-15").size)
    }

    @Test
    fun advancedAnalytics_computesValidBollingerRsiVarAndDrawdown() {
        val empty = AdvancedAnalyticsEngine.compute(emptyList())
        assertEquals("NEUTRAL", empty.rsiLabel)
        assertTrue(empty.technicalSeries.isEmpty())

        val crop = AgriReferenceData.commodities.first()
        val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
        val series = AgriReferenceData.buildFiveYearSeries(crop, district, district.primaryMarket, daysBack = 120)
        val snap = AdvancedAnalyticsEngine.compute(series)

        assertTrue(snap.technicalSeries.isNotEmpty())
        val last = snap.technicalSeries.last()
        assertTrue("Bollinger upper must be >= lower", last.upperBand >= last.lowerBand)
        assertTrue("RSI must be within 0..100", snap.latestRsi14 in 0.0..100.0)
        assertTrue("Max drawdown must be non-negative", snap.maxDrawdownPct >= 0.0)
        assertTrue("VaR95 must be finite", snap.var95DailyPct.isFinite())
        assertTrue("p90 must be >= p10", snap.p90Price >= snap.p10Price)
        assertEquals(4, snap.corrMatrix.size)
    }

    @Test
    fun notificationDedupAndPreferences_suppressesDuplicatesAndMutedCategories() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        NotificationPrefsStore.clearDedupHistory(ctx)
        NotificationPrefsStore.save(ctx, NotificationPrefs(priceAlertsEnabled = true, rainAlertsEnabled = true, syncNoticesEnabled = true))

        val priceAlert = SmartAlertItem("price_1", "MSP Alert", "Below MSP", "MSP", true, commodity = "Paddy", district = "Guntur")
        val rainAlert = SmartAlertItem("rain_1", "Heavy Rain", "40mm forecast", "RAIN", true, commodity = "Tomato", district = "Guntur")

        val t0 = 1_766_000_000_000L
        assertTrue(AgriNotificationHelper.shouldDeliverAlert(ctx, priceAlert, cooldownMs = 3_600_000L, nowMs = t0))
        NotificationPrefsStore.markSent(ctx, priceAlert.id, nowMs = t0)
        assertFalse(
            "Same alert within cooldown must be deduplicated",
            AgriNotificationHelper.shouldDeliverAlert(ctx, priceAlert, cooldownMs = 3_600_000L, nowMs = t0 + 60_000L)
        )
        assertTrue(
            "Same alert after cooldown should be deliverable again",
            AgriNotificationHelper.shouldDeliverAlert(ctx, priceAlert, cooldownMs = 3_600_000L, nowMs = t0 + 3_700_000L)
        )

        NotificationPrefsStore.save(ctx, NotificationPrefs(priceAlertsEnabled = true, rainAlertsEnabled = false, syncNoticesEnabled = true))
        assertFalse(
            "Muted rain alerts must be suppressed",
            AgriNotificationHelper.shouldDeliverAlert(ctx, rainAlert, cooldownMs = 3_600_000L, nowMs = t0)
        )
        assertTrue(
            "Price alerts remain enabled",
            AgriNotificationHelper.shouldDeliverAlert(ctx, SmartAlertItem("price_2", "Watch", "Target hit", "WATCH", false), cooldownMs = 3_600_000L, nowMs = t0)
        )
        NotificationPrefsStore.clearDedupHistory(ctx)
    }

    @Test
    fun geminiSanitizer_stripsUnsafeTagsAndAppendsAdvisoryWhenMissing() {
        val dirty = "Tomato holds steady <script>alert(1)</script> at Guntur.<iframe src='evil'></iframe>"
        val clean = GeminiAiService.sanitizeAdvisoryOutput(dirty, addDisclaimerIfMissing = true)
        assertFalse(clean.contains("<script", ignoreCase = true))
        assertFalse(clean.contains("<iframe", ignoreCase = true))
        assertTrue(clean.contains("Advisory note:"))
    }
}
