package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.core.BilingualStrings
import com.example.data.procurement.ProcurementCsvParser
import com.example.data.procurement.ProcurementDataSource
import com.example.data.procurement.ProcurementDiskCache
import com.example.data.procurement.ProcurementRepository
import com.example.data.procurement.ProcurementSeasonGroup
import com.example.data.procurement.RbkSortOption
import com.example.ui.procurement.ProcurementDashboardPane
import com.example.ui.procurement.ProcurementFilterState
import com.example.ui.procurement.ProcurementUiState
import com.example.ui.procurement.ProcurementViewModel
import com.example.ui.theme.AgriMarketTheme
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProcurementModuleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private var server: HttpServer? = null

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        ProcurementDiskCache.clear(context)
    }

    @After
    fun tearDown() {
        server?.stop(0)
        server = null
        ProcurementDiskCache.clear(context)
    }

    @Test
    fun `bundled official CSVs deduplicate 97 plus 97 to 97 and match verified totals`() {
        val repo = ProcurementRepository(configuredBaseUrl = "")
        val ds = repo.loadBundledOfficialCsvs(context)
        val ov = ds.overview

        assertEquals(ProcurementDataSource.BUNDLED_OFFICIAL_CSV, ds.source)
        assertEquals(97, ov.seasonWiseRecordCount)
        assertEquals(97, ov.duplicatesRemoved)
        assertEquals(17, ov.seasonWiseDistrictCount)
        assertEquals(13, ov.commodityCount)
        assertEquals(6, ov.seasonCount)
        assertEquals(7_427_084.90, ov.seasonWiseQtyMts, 0.05)
        assertEquals(179_862L, ov.seasonWiseFarmerParticipations)
        assertEquals(16_665_811_336.75, ov.seasonWiseAmountRs ?: 0.0, 1.0)

        // RBK dataset checks (separate reporting cut)
        assertEquals(2_170, ov.rbkRecordCount)
        assertEquals(12, ov.rbkDistrictCount)
        assertEquals(290, ov.mandalCount)
        assertEquals(1_886, ov.uniqueRbkCount)
        assertEquals(3, ov.blankMandalRowsNormalized)
        assertEquals(2_304_141.55, ov.rbkQtyMts, 0.05)
        assertEquals(54_569L, ov.rbkFarmerParticipations)
        assertEquals(4_503_635_782.50, ov.rbkAmountRs ?: 0.0, 1.0)

        // Verify Kharif + Rabi equals full season-wise total
        assertEquals(ov.seasonWiseQtyMts, ds.kharifSeasonQtyMts + ds.rabiSeasonQtyMts, 0.05)
        assertEquals(
            ov.seasonWiseFarmerParticipations,
            ds.kharifFarmerParticipations + ds.rabiFarmerParticipations
        )
    }

    @Test
    fun `search filter sort and pagination work cleanly across RBK dataset`() {
        val ds = ProcurementRepository("").loadBundledOfficialCsvs(context)

        val unspecified = ProcurementCsvParser.filterAndSortRbks(
            rbkRecords = ds.rbkRecords,
            districtFilter = "ALL",
            mandalFilter = ProcurementCsvParser.UNSPECIFIED_MANDAL,
            seasonGroup = ProcurementSeasonGroup.ALL,
            searchQuery = "",
            sortOption = RbkSortOption.QTY_DESC
        )
        assertEquals(3, unspecified.size)

        val byDistrict = ProcurementCsvParser.filterAndSortRbks(
            rbkRecords = ds.rbkRecords,
            districtFilter = "ANANTHAPUR",
            mandalFilter = "ALL",
            seasonGroup = ProcurementSeasonGroup.KHARIF,
            searchQuery = "",
            sortOption = RbkSortOption.FARMERS_DESC
        )
        assertTrue(byDistrict.isNotEmpty())
        assertTrue(byDistrict.all { it.district == "ANANTHAPUR" && it.seasonGroup == "KHARIF" })
        for (i in 0 until byDistrict.size - 1) {
            assertTrue(byDistrict[i].farmerParticipations >= byDistrict[i + 1].farmerParticipations)
        }

        val sortedName = ProcurementCsvParser.filterAndSortRbks(
            rbkRecords = ds.rbkRecords,
            districtFilter = "ALL",
            mandalFilter = "ALL",
            seasonGroup = ProcurementSeasonGroup.ALL,
            searchQuery = "PALASAMUDRAM",
            sortOption = RbkSortOption.NAME_ASC
        )
        assertTrue(sortedName.isNotEmpty())
        assertTrue(sortedName.any { it.rbk.contains("PALASAMUDRAM") })

        // District commodity filter check
        val maizeDistricts = ProcurementCsvParser.filterDistrictAggregates(
            records = ds.seasonRecords,
            rbkRecords = ds.rbkRecords,
            commodityFilter = "Maize",
            seasonGroup = ProcurementSeasonGroup.ALL
        )
        assertTrue(maizeDistricts.isNotEmpty())
        assertEquals(1, maizeDistricts.first().rank)
        assertTrue(maizeDistricts.first().qtyMts >= maizeDistricts.last().qtyMts)
    }

    @Test
    fun `disk cache round trip preserves timestamp source and avoids duplicates`() {
        val original = ProcurementRepository("").loadBundledOfficialCsvs(context)
        ProcurementDiskCache.save(context, original)

        val loaded = ProcurementDiskCache.load(context)
        assertNotNull(loaded)
        loaded!!
        assertEquals(original.lastSyncEpochMs, loaded.lastSyncEpochMs)
        assertEquals(original.source, loaded.source)
        assertTrue(loaded.isOfflineFallback)
        assertEquals(97, loaded.overview.seasonWiseRecordCount)
        assertEquals(2_170, loaded.overview.rbkRecordCount)
        assertEquals(original.overview.seasonWiseQtyMts, loaded.overview.seasonWiseQtyMts, 0.01)
    }

    @Test
    fun `retrofit client retries transient 503 and parses shared backend endpoints`() = runTest {
        val overviewHits = AtomicInteger(0)
        val syncTs = 1_766_500_000_000L

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/procurement/overview") { exchange ->
                val hit = overviewHits.incrementAndGet()
                if (hit == 1) {
                    val body = """{"error":"temporary"}""".toByteArray()
                    exchange.sendResponseHeaders(503, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                } else {
                    val json = """
                        {
                          "lastSyncEpochMs": $syncTs,
                          "source": "SHARED_BACKEND",
                          "overview": {
                            "seasonWiseQtyMts": 1000.0,
                            "seasonWiseFarmerParticipations": 50,
                            "seasonWiseAmountRs": 2500000.0,
                            "seasonWiseRecordCount": 1,
                            "seasonWiseDistrictCount": 1,
                            "commodityCount": 1,
                            "seasonCount": 1
                          }
                        }
                    """.trimIndent().toByteArray()
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, json.size.toLong())
                    exchange.responseBody.use { it.write(json) }
                }
            }
            createContext("/api/procurement/seasonal") { exchange ->
                val json = """
                    {
                      "duplicatesRemoved": 1,
                      "records": [
                        {
                          "district": "GUNTUR",
                          "commodity": "Maize",
                          "season": "Kharif-2022",
                          "seasonGroup": "KHARIF",
                          "qtyMts": 1000.0,
                          "farmerParticipations": 50,
                          "amountRs": 2500000.0
                        },
                        {
                          "district": "GUNTUR",
                          "commodity": "Maize",
                          "season": "Kharif-2022",
                          "seasonGroup": "KHARIF",
                          "qtyMts": 1000.0,
                          "farmerParticipations": 50,
                          "amountRs": 2500000.0
                        }
                      ]
                    }
                """.trimIndent().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, json.size.toLong())
                exchange.responseBody.use { it.write(json) }
            }
            createContext("/api/procurement/rbks") { exchange ->
                val json = """
                    {
                      "totalCount": 1,
                      "page": 1,
                      "pageSize": 5000,
                      "items": [
                        {
                          "district": "GUNTUR",
                          "mandal": "TENALI",
                          "rbk": "ANGALAKUDURU",
                          "qtyMts": 250.5,
                          "farmerParticipations": 12,
                          "amountRs": 600000.0,
                          "season": "Kharif-2022",
                          "seasonGroup": "KHARIF"
                        }
                      ]
                    }
                """.trimIndent().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, json.size.toLong())
                exchange.responseBody.use { it.write(json) }
            }
            start()
        }

        val port = server!!.address.port
        val repo = ProcurementRepository(
            configuredBaseUrl = "http://127.0.0.1:$port",
            maxRetries = 2,
            retryBaseDelayMs = 10L
        )
        assertTrue(repo.isRemoteApiConfigured())

        val result = repo.refresh(context, forceRemote = true)
        assertEquals(2, overviewHits.get())
        assertEquals(ProcurementDataSource.LIVE_API, result.dataset.source)
        assertFalse(result.dataset.isOfflineFallback)
        assertEquals(syncTs, result.dataset.lastSyncEpochMs)
        // Duplicate returned by mock backend was stripped client-side too!
        assertEquals(1, result.dataset.overview.seasonWiseRecordCount)
        assertEquals(2, result.dataset.overview.duplicatesRemoved)
        assertEquals(1, result.dataset.overview.rbkRecordCount)
    }

    @Test
    fun `remote failure falls back gracefully to cached or bundled CSV`() = runTest {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/procurement/overview") { exchange ->
                val body = "Server Error".toByteArray()
                exchange.sendResponseHeaders(500, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }
        val port = server!!.address.port
        val repo = ProcurementRepository(
            configuredBaseUrl = "http://127.0.0.1:$port",
            maxRetries = 1,
            retryBaseDelayMs = 5L
        )
        val result = repo.refresh(context, forceRemote = true)
        assertTrue(result.dataset.isOfflineFallback)
        assertEquals(97, result.dataset.overview.seasonWiseRecordCount)
        assertEquals(2_170, result.dataset.overview.rbkRecordCount)
    }

    @Test
    fun `ai procurement summary includes key insights and zero farmer PII`() {
        val ds = ProcurementRepository("").loadBundledOfficialCsvs(context)
        val summary = ProcurementCsvParser.buildAiProcurementSummary(ds)
        val topDist = ds.districtAggregates.first().district
        val topComm = ds.commodityAggregates.first().commodity

        assertTrue(summary.contains(topDist))
        assertTrue(summary.contains(topComm))
        assertTrue(summary.contains("Kharif"))
        assertTrue(summary.contains("Rabi"))
        assertTrue(summary.contains("Never add Season-wise and RBK-wise"))
        assertFalse(summary.contains("Aadhaar", ignoreCase = true))
        assertFalse(summary.contains("phone", ignoreCase = true))
    }

    @Test
    fun `csv export round trip preserves unique records and bilingual strings work`() {
        val ds = ProcurementRepository("").loadBundledOfficialCsvs(context)
        val seasonCsv = ProcurementCsvParser.toSummaryCsv(ds)
        val reparsed = ProcurementCsvParser.parseSeasonWiseCsv(seasonCsv)
        assertEquals(97, reparsed.size)
        val rbkCsv = ProcurementCsvParser.toRbkCsv(ds)
        val reparsedRbk = ProcurementCsvParser.parseRbkWiseCsv(rbkCsv)
        assertEquals(2_170, reparsedRbk.records.size)

        val en = BilingualStrings("en")
        val te = BilingualStrings("te")
        assertEquals("APMARKFED PROCUREMENT", en.procMenuTitle)
        assertTrue(te.procMenuTitle.contains("APMARKFED"))
        assertTrue(en.procTabDashboard != te.procTabDashboard)
        assertTrue(en.procTabRbks != te.procTabRbks)
    }

    @Test
    fun `viewModel pagination and dashboard compose smoke render cleanly`() {
        val vm = ProcurementViewModel(ProcurementRepository(""))
        assertEquals(ProcurementFilterState.PAGE_SIZE, vm.filters.value.rbkVisibleCount)
        vm.loadMoreRbks()
        assertEquals(ProcurementFilterState.PAGE_SIZE * 2, vm.filters.value.rbkVisibleCount)
        vm.setRbkSearchQuery("TENALI")
        assertEquals(ProcurementFilterState.PAGE_SIZE, vm.filters.value.rbkVisibleCount)

        val ds = ProcurementRepository("").loadBundledOfficialCsvs(context)
        var navigatedTab = -1
        composeRule.setContent {
            AgriMarketTheme(darkTheme = false) {
                ProcurementDashboardPane(
                    dataset = ds,
                    strings = BilingualStrings("en"),
                    onNavigateTab = { navigatedTab = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("proc_dashboard_list").assertIsDisplayed()
        composeRule.onNodeWithText("APMARKFED Procurement Overview").assertIsDisplayed()
        composeRule.onNodeWithText("7.43M MT").assertIsDisplayed()
        assertEquals(-1, navigatedTab)
        assertTrue(vm.uiState.value is ProcurementUiState.Loading)
    }
}
