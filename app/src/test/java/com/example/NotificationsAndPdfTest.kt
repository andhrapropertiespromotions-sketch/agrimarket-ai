package com.example

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.core.AgriNotificationHelper
import com.example.data.AgmarknetDiskCache
import com.example.data.AgmarknetFetchBatch
import com.example.data.AgmarknetPriceRecord
import com.example.data.AgriReferenceData
import com.example.data.AnalyticsEngine
import com.example.data.DataQualityAnalyzer
import com.example.data.DataSourceType
import com.example.data.SmartAlertItem
import com.example.data.TargetState
import com.example.data.XlsxExporter
import com.example.data.XlsxImporter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationsAndPdfTest {

    @Test
    fun agmarknetDiskCache_roundTripsPreservingNullArrivalsAndCacheFlag() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        AgmarknetDiskCache.clearAll(ctx)
        val ts = 1_765_000_000_000L
        val batch = AgmarknetFetchBatch(
            records = listOf(
                AgmarknetPriceRecord(
                    dateIso = "2025-12-14",
                    state = "Andhra Pradesh",
                    district = "Guntur",
                    market = "Guntur",
                    commodity = "Dry Chilli",
                    variety = "Teja",
                    grade = "FAQ",
                    minPrice = 14000.0,
                    maxPrice = 15200.0,
                    modalPrice = 14800.0,
                    arrivalsTonnes = null,
                    sourceType = DataSourceType.OFFICIAL_API
                ),
                AgmarknetPriceRecord(
                    dateIso = "2025-12-14",
                    state = "Andhra Pradesh",
                    district = "Kurnool",
                    market = "Kurnool",
                    commodity = "Onion",
                    variety = "Local",
                    grade = "FAQ",
                    minPrice = 1900.0,
                    maxPrice = 2400.0,
                    modalPrice = 2200.0,
                    arrivalsTonnes = 42.5,
                    sourceType = DataSourceType.OFFICIAL_API
                )
            ),
            skippedInvalidRows = 3,
            duplicateRows = 1,
            pagesFetched = 2,
            fetchedAtEpochMs = ts,
            fromCache = false
        )
        AgmarknetDiskCache.save(ctx, TargetState.ANDHRA_PRADESH, batch)
        val loaded = AgmarknetDiskCache.load(ctx, TargetState.ANDHRA_PRADESH)
        assertNotNull(loaded)
        loaded!!
        assertTrue(loaded.fromCache)
        assertEquals(ts, loaded.fetchedAtEpochMs)
        assertEquals(3, loaded.skippedInvalidRows)
        assertEquals(1, loaded.duplicateRows)
        assertEquals(2, loaded.pagesFetched)
        assertEquals(2, loaded.records.size)
        assertNull("Null arrivals must stay null after disk round-trip", loaded.records[0].arrivalsTonnes)
        assertEquals(42.5, loaded.records[1].arrivalsTonnes ?: -1.0, 1e-6)
        AgmarknetDiskCache.clearAll(ctx)
        assertNull(AgmarknetDiskCache.load(ctx, TargetState.ANDHRA_PRADESH))
    }

    @Test
    fun notificationHelper_createsChannelsAndLocalizesTeluguTitles() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        AgriNotificationHelper.ensureChannels(ctx)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = ctx.getSystemService(NotificationManager::class.java)
            assertNotNull(mgr.getNotificationChannel(AgriNotificationHelper.CHANNEL_PRICE_ALERTS))
            assertNotNull(mgr.getNotificationChannel(AgriNotificationHelper.CHANNEL_DATA_QUALITY))
        }
        val rain = SmartAlertItem("1", "Rain Alert", "Heavy rain", "RAIN", true, commodity = "Tomato", district = "Guntur")
        val msp = SmartAlertItem("2", "MSP Alert", "Below MSP", "MSP", true, commodity = "Paddy", district = "Kurnool")
        val stale = SmartAlertItem("3", "Stale", "Old rows", "STALE_DATA", false, commodity = "Onion", district = "Kurnool")
        assertTrue(AgriNotificationHelper.localizeAlertTitleTe(rain).contains("Guntur"))
        assertTrue(AgriNotificationHelper.localizeAlertTitleTe(msp).contains("Paddy"))
        assertTrue(AgriNotificationHelper.localizeAlertTitleTe(stale).contains("Onion"))
    }

    @Test
    fun xlsxExporter_roundTripsRealWorkbookThroughXlsxImporter(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val outFile = File(ctx.cacheDir, "test_market_export.xlsx")
        if (outFile.exists()) outFile.delete()
        val crop = AgriReferenceData.commodities.first()
        val district = AgriReferenceData.districtsForState(TargetState.ANDHRA_PRADESH).first()
        val series = AgriReferenceData.buildFiveYearSeries(crop, district, district.primaryMarket, daysBack = 60).take(15)
        val uri = Uri.fromFile(outFile)

        val exp = XlsxExporter.exportSeriesToUri(ctx, uri, series)
        assertTrue("XLSX export failed: ${exp.exceptionOrNull()}", exp.isSuccess)
        assertEquals(series.size, exp.getOrThrow())
        assertTrue(outFile.exists() && outFile.length() > 300L)

        // Verify valid ZIP/OOXML magic bytes (PK..)
        val header = outFile.readBytes().take(2).toByteArray()
        assertEquals('P'.code.toByte(), header[0])
        assertEquals('K'.code.toByte(), header[1])

        // Re-import the exported workbook with XlsxImporter
        val imp = XlsxImporter.importFromUri(ctx, uri, outFile.name)
        assertTrue("XLSX re-import failed: ${imp.exceptionOrNull()}", imp.isSuccess)
        assertEquals(series.size, imp.getOrThrow().records.size)
        assertEquals(series.first().modalPrice, imp.getOrThrow().records.first().modalPrice, 0.5)
        outFile.delete()
    }
}
