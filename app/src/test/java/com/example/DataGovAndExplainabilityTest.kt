package com.example

import com.example.data.AgriReferenceData
import com.example.data.AnalyticsEngine
import com.example.data.DataGovRepository
import com.example.data.DataQualityAnalyzer
import com.example.data.DataSourceType
import com.example.data.ExplainabilityEngine
import com.example.data.FeatureWeight
import com.example.data.ForecastBundle
import com.example.data.ForecastPoint
import com.example.data.ModelBenchmark
import com.example.data.PriceSeriesPoint
import com.example.data.SupplyDemandSummary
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
class DataGovAndExplainabilityTest {

    private fun startMockServer(handler: (pathAndQuery: String, attempt: Int) -> Pair<Int, String>): Pair<HttpServer, AtomicInteger> {
        val counter = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            val attempt = counter.incrementAndGet()
            val query = ex.requestURI.rawQuery ?: ""
            val (code, body) = handler(query, attempt)
            val bytes = body.toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(code, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        return server to counter
    }

    private fun rowJson(
        date: String,
        district: String = "Guntur",
        market: String = "Guntur",
        commodity: String = "Dry Chilli",
        modal: Double = 14500.0,
        arrivals: String? = null
    ): String {
        val arrPart = if (arrivals != null) ",\"arrivals_tonnes\":\"$arrivals\"" else ""
        return """{"arrival_date":"$date","state":"Andhra Pradesh","district":"$district","market":"$market","commodity":"$commodity","min_price":"14000","max_price":"15000","modal_price":"$modal"$arrPart}"""
    }

    @Test
    fun parseOfficialDateToIso_supportsKnownFormatsAndRejectsInvalid() {
        assertEquals("2025-12-14", DataGovRepository.parseOfficialDateToIso("2025-12-14"))
        assertEquals("2025-12-14", DataGovRepository.parseOfficialDateToIso("14/12/2025"))
        assertEquals("2025-12-14", DataGovRepository.parseOfficialDateToIso("14-12-2025"))
        assertEquals("2025-12-14", DataGovRepository.parseOfficialDateToIso("14-Dec-2025"))
        assertNull(DataGovRepository.parseOfficialDateToIso(""))
        assertNull(DataGovRepository.parseOfficialDateToIso("not-a-date"))
        assertNull(DataGovRepository.parseOfficialDateToIso("99/13/2025"))
        assertNull(DataGovRepository.parseOfficialDateToIso("14-Foo-2025"))
    }

    @Test
    fun fetchAgmarknetBatch_paginatesSkipsInvalidDedupsAndPreservesNullArrivals() = runBlocking {
        val (server, hits) = startMockServer { query, _ ->
            if (query.contains("offset=0")) {
                val rows = (1..20).map { i ->
                    when (i) {
                        1 -> rowJson("14-Dec-2025", market = "Guntur", modal = 14800.0, arrivals = null)
                        2 -> rowJson("14-Dec-2025", market = "Guntur", modal = 14800.0, arrivals = null) // duplicate
                        3 -> rowJson("bad-date", market = "Tenali", modal = 14500.0) // invalid date
                        4 -> rowJson("14-Dec-2025", market = "Mangalagiri", modal = 0.0) // invalid price
                        else -> rowJson("14-Dec-2025", market = "Mkt$i", modal = 14000.0 + i, arrivals = if (i % 2 == 0) "12.5" else null)
                    }
                }.joinToString(",")
                200 to """{"total":23,"records":[$rows]}"""
            } else {
                val rows = (21..23).map { i ->
                    rowJson("14/12/2025", market = "Mkt$i", modal = 15000.0 + i, arrivals = null)
                }.joinToString(",")
                200 to """{"total":23,"records":[$rows]}"""
            }
        }
        try {
            val base = "http://127.0.0.1:${server.address.port}/"
            val repo = DataGovRepository(
                baseUrl = base,
                keyProvider = { "TEST_SECRET_KEY_987" },
                maxRetries = 2,
                retryBaseDelayMs = 1L
            )
            val result = repo.fetchAgmarknetBatch(TargetState.ANDHRA_PRADESH, pageSize = 20, maxPages = 4)
            assertTrue("Expected success, got ${result.exceptionOrNull()}", result.isSuccess)
            val batch = result.getOrThrow()
            assertEquals(2, batch.pagesFetched)
            assertEquals(2, hits.get())
            assertEquals(2, batch.skippedInvalidRows) // bad date + zero modal
            assertEquals(1, batch.duplicateRows)
            assertEquals(20, batch.records.size)
            assertNull("Missing arrivals must stay null", batch.records.first().arrivalsTonnes)
            assertTrue(batch.records.any { it.arrivalsTonnes == 12.5 })
            assertTrue(batch.records.all { it.sourceType == DataSourceType.OFFICIAL_API })
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun fetchAgmarknetBatch_retriesOn429And503ThenSucceeds() = runBlocking {
        val (server, hits) = startMockServer { _, attempt ->
            when (attempt) {
                1 -> 429 to """{"error":"rate limit"}"""
                2 -> 503 to """{"error":"temporary unavailable"}"""
                else -> 200 to """{"total":1,"records":[${rowJson("2025-12-14", commodity = "Tomato", modal = 2200.0)}]}"""
            }
        }
        try {
            val repo = DataGovRepository(
                baseUrl = "http://127.0.0.1:${server.address.port}/",
                keyProvider = { "TEST_KEY_RETRY_123456" },
                maxRetries = 3,
                retryBaseDelayMs = 1L
            )
            val res = repo.fetchAgmarknetBatch(TargetState.ANDHRA_PRADESH, pageSize = 20, maxPages = 1)
            assertTrue(res.isSuccess)
            assertEquals(3, hits.get())
            assertEquals(1, res.getOrThrow().records.size)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun fetchAgmarknetBatch_failsFastOn401AndRedactsKey() = runBlocking {
        val secret = "SUPER_SECRET_DATA_GOV_KEY_XYZ"
        val (server, hits) = startMockServer { _, _ ->
            401 to """{"error":"invalid api key $secret"}"""
        }
        try {
            val repo = DataGovRepository(
                baseUrl = "http://127.0.0.1:${server.address.port}/",
                keyProvider = { secret },
                maxRetries = 3,
                retryBaseDelayMs = 1L
            )
            val res = repo.fetchAgmarknetBatch(TargetState.ANDHRA_PRADESH, pageSize = 20, maxPages = 1)
            assertTrue(res.isFailure)
            assertEquals("401 must fail fast without retrying", 1, hits.get())
            val msg = res.exceptionOrNull()?.message.orEmpty()
            assertFalse("API key must never leak in error message", msg.contains(secret))
            val sanitized = repo.sanitizeError(IllegalStateException("Failed URL with $secret"), secret)
            assertTrue(sanitized.contains("[REDACTED]"))
            assertFalse(sanitized.contains(secret))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun explainabilityEngine_bilingualHonestAndExplicitlyNotShap() {
        val forecast = ForecastBundle(
            horizonDays = 7,
            points = listOf(ForecastPoint(7, "2025-12-21", 2500.0, 2300.0, 2700.0)),
            benchmarks = listOf(
                ModelBenchmark("Naive", "Baseline", mae = 140.0, rmse = 180.0, smapePct = 5.8, intervalCoveragePct = 80.0),
                ModelBenchmark("Meta Ensemble", "Active", mae = 110.0, rmse = 145.0, smapePct = 4.5, intervalCoveragePct = 86.0)
            ),
            trendDirection = "UPWARD",
            expectedChangePct = 4.2,
            methodologyNote = "Chronological holdout",
            modelName = "Meta Ensemble"
        )
        val sd = SupplyDemandSummary(
            supplyIndex = 0.88,
            recentArrivalsAvg = 88.0,
            baselineArrivalsAvg = 100.0,
            priceTrendPct = 3.1,
            signalTitle = "Firm demand",
            signalDetail = "Moderate arrivals with steady bidding",
            quadrant = "RISING_TIGHT"
        )
        val qr = DataQualityAnalyzer.analyze(emptyList())
        val topFeatures = listOf(
            FeatureWeight("Lag-1 Price", 0.42, 60.0),
            FeatureWeight("7d Momentum", 0.28, 40.0)
        )
        val exp = ExplainabilityEngine.explainForecast("Tomato", "టమోటా", forecast, sd, qr, topFeatures)
        assertTrue(exp.headlineEn.contains("Tomato"))
        assertTrue(exp.headlineTe.contains("టమోటా"))
        assertTrue(exp.bulletsEn.any { it.contains("not SHAP", ignoreCase = true) })
        assertTrue(exp.bulletsEn.any { it.contains("outperformed baseline", ignoreCase = true) })
        assertTrue(exp.correlationNoticeEn.contains("causation", ignoreCase = true))
        assertTrue(exp.correlationNoticeTe.isNotBlank())

        val pt = PriceSeriesPoint(
            date = "2025-12-14",
            state = "Andhra Pradesh",
            district = "Guntur",
            market = "Guntur",
            crop = "Tomato",
            minPrice = 2400.0,
            maxPrice = 2700.0,
            modalPrice = 2600.0,
            arrivalsTonnes = 0.0,
            rainfallMm = 0.0,
            tempC = 28.0,
            source = "DATA_GOV_AGMARKNET",
            sourceType = DataSourceType.OFFICIAL_API,
            arrivalsAvailable = false
        )
        val prev = pt.copy(date = "2025-12-13", modalPrice = 2200.0)
        val move = ExplainabilityEngine.explainMajorPriceMove(pt, prev, zScore = 2.6)
        assertTrue(move.bulletsEn.any { it.contains("unavailable", ignoreCase = true) })
        assertTrue(move.bulletsEn.any { it.contains("Z-score", ignoreCase = true) })
        assertTrue(move.headlineTe.isNotBlank())
    }

    @Test
    fun analyticsHelpers_regressionProfitStoreSellSoilAndMatchScore() {
        val reg = AnalyticsEngine.linearRegression(listOf(1.0, 2.0, 3.0, 4.0), listOf(3.0, 5.0, 7.0, 9.0))
        assertEquals(2.0, reg.slope, 1e-6)
        assertEquals(1.0, reg.intercept, 1e-6)
        assertEquals(1.0, reg.pearsonR, 1e-6)

        val profit = AnalyticsEngine.calculateProfit(
            pricePerQuintal = 2000.0,
            quantityQuintals = 10.0,
            commissionPct = 2.0,
            marketFee = 200.0,
            transport = 500.0,
            packing = 300.0,
            storage = 100.0,
            cultivationCost = 10000.0
        )
        assertEquals(20000.0, profit.gross, 1e-6)
        assertEquals(400.0, profit.commissionAmount, 1e-6)
        assertEquals(18500.0, profit.netIncome, 1e-6)
        assertEquals(8500.0, profit.profit, 1e-6)

        val sos = AnalyticsEngine.calculateStoreOrSell(2000.0, 10.0, 2500.0, 10.0, 1000.0, 500.0)
        assertEquals(20000.0, sos.sellNowValue, 1e-6)
        assertEquals(21000.0, sos.storeLaterValue, 1e-6)
        assertEquals(1000.0, sos.netGain, 1e-6)

        val crop = AgriReferenceData.commodities.first()
        val soil = AnalyticsEngine.evaluateSoilReport(crop, 20.0, 10.0, 100.0, 6.5, 0.5, 50.0, "2020-01-01")
        assertTrue(soil.retestRecommended)
        assertNotNull(soil.findings.firstOrNull())

        val score = AnalyticsEngine.calculateMatchScore(1.0, 0.5, 1.0, 0.0)
        assertEquals(75.0, score, 1e-6)
    }
}
