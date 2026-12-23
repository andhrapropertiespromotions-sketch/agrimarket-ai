package com.example.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin OOXML (.xlsx) reader & writer plus native Android PDF report generator.
 * Uses only Android framework APIs (ZipInputStream, ZipOutputStream, XmlPullParser, PdfDocument)
 * with zero extra Gradle dependencies.
 */
object XlsxImporter {
    private const val MAX_ENTRY_BYTES = 12 * 1024 * 1024

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        displayName: String = "imported.xlsx"
    ): Result<CsvImportSummary> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open Excel file."))
            stream.use { input ->
                val summary = parseXlsx(input, displayName)
                if (summary.records.isEmpty()) {
                    Result.failure(
                        IllegalStateException(
                            "No valid rows found in .xlsx. Include date, commodity/crop, district, and modal price headers on sheet 1."
                        )
                    )
                } else {
                    Result.success(summary)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseXlsx(inputStream: InputStream, sourceFileName: String): CsvImportSummary {
        var sharedStringsBytes: ByteArray? = null
        var firstSheetBytes: ByteArray? = null
        val sheetCandidates = mutableListOf<Pair<String, ByteArray>>()

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val lower = entry.name.lowercase(Locale.US)
                when {
                    lower == "xl/sharedstrings.xml" -> {
                        sharedStringsBytes = readBoundedBytes(zip, MAX_ENTRY_BYTES)
                    }
                    lower == "xl/worksheets/sheet1.xml" -> {
                        firstSheetBytes = readBoundedBytes(zip, MAX_ENTRY_BYTES)
                    }
                    lower.startsWith("xl/worksheets/sheet") && lower.endsWith(".xml") -> {
                        if (sheetCandidates.isEmpty()) {
                            sheetCandidates.add(entry.name to readBoundedBytes(zip, MAX_ENTRY_BYTES))
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val targetSheet = firstSheetBytes ?: sheetCandidates.firstOrNull()?.second
            ?: return CsvImportSummary(emptyList(), 0, sourceFileName, sourceType = DataSourceType.OFFICIAL_CSV)

        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(it) }.orEmpty()
        val rows = parseWorksheetRows(targetSheet, sharedStrings)
        if (rows.size < 2) {
            return CsvImportSummary(emptyList(), 0, sourceFileName, sourceType = DataSourceType.OFFICIAL_CSV)
        }

        val csvText = rows.joinToString("\n") { row ->
            row.joinToString(",") { cell ->
                val clean = cell.replace("\r", " ").replace("\n", " ")
                if (clean.contains(',') || clean.contains('"')) {
                    "\"${clean.replace("\"", "\"\"")}\""
                } else {
                    clean
                }
            }
        }
        return CsvImporter.parseCsv(csvText, sourceFileName).copy(sourceType = DataSourceType.OFFICIAL_CSV)
    }

    private fun readBoundedBytes(stream: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > limit) throw IllegalStateException("Excel entry exceeds 12 MB safety limit.")
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = ArrayList<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inText = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        sb.setLength(0)
                    } else if (inSi && parser.name == "t") {
                        inText = true
                    }
                }
                XmlPullParser.TEXT -> if (inText) sb.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> {
                    if (parser.name == "t") inText = false
                    else if (parser.name == "si") {
                        inSi = false
                        result.add(sb.toString())
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = ArrayList<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var currentRow = mutableMapOf<Int, String>()
        var cellCol = 0
        var cellType = ""
        var inValue = false
        var inInlineText = false
        val valBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableMapOf()
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                        cellCol = columnIndexFromRef(ref)
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        valBuf.setLength(0)
                    }
                    "v" -> inValue = true
                    "t" -> if (cellType == "inlineStr") inInlineText = true
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) valBuf.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValue = false
                    "t" -> inInlineText = false
                    "c" -> {
                        val raw = valBuf.toString().trim()
                        val resolved = when (cellType) {
                            "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                            "b" -> if (raw == "1") "true" else "false"
                            else -> raw
                        }
                        currentRow[cellCol] = resolved
                    }
                    "row" -> {
                        if (currentRow.isNotEmpty()) {
                            val maxCol = currentRow.keys.maxOrNull() ?: 0
                            val rowList = List(maxCol + 1) { idx -> currentRow[idx].orEmpty() }
                            if (rowList.any { it.isNotBlank() }) rows.add(rowList)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(ref: String): Int {
        var idx = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') idx = idx * 26 + (ch - 'A' + 1)
            else if (ch in 'a'..'z') idx = idx * 26 + (ch - 'a' + 1)
            else break
        }
        return (idx - 1).coerceAtLeast(0)
    }
}

object XlsxExporter {
    suspend fun exportSeriesToUri(
        context: Context,
        uri: Uri,
        series: List<PriceSeriesPoint>
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val out = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open Excel destination."))
            out.use { stream ->
                val bytes = buildMinimalXlsx(series)
                stream.write(bytes)
            }
            Result.success(series.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildMinimalXlsx(series: List<PriceSeriesPoint>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            writeEntry(
                zip,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            writeEntry(
                zip,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            writeEntry(
                zip,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="MandiData" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            writeEntry(
                zip,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )
            writeEntry(zip, "xl/worksheets/sheet1.xml", buildSheetXml(series))
        }
        return baos.toByteArray()
    }

    private fun buildSheetXml(series: List<PriceSeriesPoint>): String {
        val sb = StringBuilder(series.size * 180 + 512)
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        val headers = listOf(
            "date", "state", "district", "market", "commodity",
            "min_price", "max_price", "modal_price", "arrivals_tonnes", "source_type", "source_tag"
        )
        appendInlineRow(sb, 1, headers)
        series.forEachIndexed { i, pt ->
            val r = i + 2
            val arrVal = if (pt.arrivalsAvailable) "%.2f".format(Locale.US, pt.arrivalsTonnes) else "N/A"
            appendInlineRow(
                sb, r,
                listOf(
                    pt.date, pt.state, pt.district, pt.market, pt.crop,
                    "%.2f".format(Locale.US, pt.minPrice),
                    "%.2f".format(Locale.US, pt.maxPrice),
                    "%.2f".format(Locale.US, pt.modalPrice),
                    arrVal, pt.sourceType.name, pt.source
                )
            )
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun appendInlineRow(sb: StringBuilder, rowNum: Int, cells: List<String>) {
        sb.append("<row r=\"").append(rowNum).append("\">")
        cells.forEachIndexed { idx, value ->
            val ref = "${colLetter(idx)}$rowNum"
            sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t>")
                .append(xmlEscape(value))
                .append("</t></is></c>")
        }
        sb.append("</row>")
    }

    private fun colLetter(index: Int): String = ('A' + index).toString()

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }
}

object PdfReportExporter {
    suspend fun exportMarketReportPdf(
        context: Context,
        uri: Uri,
        crop: CommodityInfo,
        district: ApDistrict,
        mandi: String,
        stats: DescriptiveStats,
        supplyDemand: SupplyDemandSummary,
        qualityReport: DataQualityReport,
        forecast: ForecastBundle,
        anomalies: List<AnomalyPoint>,
        isolationCount: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(18, 78, 52)
                textSize = 18f
                isFakeBoldText = true
            }
            val headPaint = Paint().apply {
                color = Color.rgb(24, 54, 42)
                textSize = 12f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(40, 48, 44)
                textSize = 10f
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(100, 108, 104)
                textSize = 8.5f
            }

            var y = 48f
            val x = 36f

            canvas.drawText("AgriMarket AI — Market & Data Quality Brief", x, y, titlePaint)
            y += 20f
            canvas.drawText(
                "${crop.name} (${district.name} • $mandi) • Generated ${AgriReferenceData.todayIso()}",
                x, y, bodyPaint
            )
            y += 26f

            fun section(title: String, lines: List<String>) {
                canvas.drawText(title, x, y, headPaint)
                y += 15f
                lines.forEach { line ->
                    canvas.drawText(line.take(96), x + 6f, y, bodyPaint)
                    y += 13f
                }
                y += 10f
            }

            section(
                "1. Dataset Quality & Provenance",
                listOf(
                    "Total observations: ${qualityReport.totalObservations} (${qualityReport.officialObservations} official, ${qualityReport.syntheticObservations} synthetic demo)",
                    "Date span: ${qualityReport.earliestDate} to ${qualityReport.latestDate} | Freshness: ${qualityReport.freshnessLabel}",
                    "Missing arrivals: ${qualityReport.missingArrivalsCount} | Missing/invalid prices: ${qualityReport.missingPriceCount} | Dupes: ${qualityReport.duplicateKeyCount}",
                    "Coverage: ${qualityReport.distinctDistricts} district(s), ${qualityReport.distinctCommodities} crop(s), ${qualityReport.weatherCoveredDays} weather archive days",
                    "Verified 5-year official mandi history: ${if (qualityReport.hasFiveYearOfficialHistory) "YES" else "NO — synthetic baseline fills gaps"}"
                )
            )

            section(
                "2. Descriptive Statistics (Rs/quintal)",
                listOf(
                    "Mean: Rs ${"%.1f".format(stats.mean)} | Median: Rs ${"%.1f".format(stats.median)} | Mode: Rs ${"%.1f".format(stats.mode)}",
                    "Std Dev: Rs ${"%.1f".format(stats.stdDev)} | Variance: ${"%.0f".format(stats.variance)} | CV: ${"%.1f".format(stats.coeffOfVariationPct)}%",
                    "Q1: Rs ${"%.1f".format(stats.q1)} | Q3: Rs ${"%.1f".format(stats.q3)} | IQR: Rs ${"%.1f".format(stats.iqr)}",
                    "Range: Rs ${"%.0f".format(stats.min)} - Rs ${"%.0f".format(stats.max)} | Skew: ${"%.2f".format(stats.skewness)} | Kurtosis: ${"%.2f".format(stats.kurtosis)}"
                )
            )

            section(
                "3. Supply & Demand Intelligence",
                listOf(
                    "Signal: ${supplyDemand.signalTitle} (${supplyDemand.quadrant})",
                    "Supply Index: ${if (supplyDemand.quadrant == "UNAVAILABLE") "Arrival data unavailable" else "%.2f".format(supplyDemand.supplyIndex)} | 7D Price Trend: ${"%+.1f".format(supplyDemand.priceTrendPct)}%",
                    supplyDemand.signalDetail
                )
            )

            val endFc = forecast.points.lastOrNull()
            section(
                "4. Forecast & Anomaly Summary",
                listOf(
                    "Model: ${forecast.modelName} (${forecast.horizonDays}D horizon) • Trend: ${forecast.trendDirection} (${"%+.1f".format(forecast.expectedChangePct)}%)",
                    if (endFc != null) "End Target (${endFc.date}): Rs ${"%.0f".format(endFc.predicted)} [Rs ${"%.0f".format(endFc.lowerBound)} - Rs ${"%.0f".format(endFc.upperBound)}]"
                    else "Forecast unavailable (insufficient history)",
                    "Z-Score / IQR anomalies: ${anomalies.size} | Isolation Forest outliers: $isolationCount"
                )
            )

            canvas.drawText("Methodology & Limitations", x, y + 6f, headPaint)
            y += 22f
            canvas.drawText(
                "• Synthetic baseline records are labelled SYNTHETIC_DEMO and never represent official mandi quotes.",
                x + 6f, y, mutedPaint
            )
            y += 12f
            canvas.drawText(
                "• Where official arrival counts are absent, this app reports 'Arrival data unavailable'.",
                x + 6f, y, mutedPaint
            )
            y += 12f
            canvas.drawText(
                "• Price forecasts carry market shock risk and do not constitute financial or trading guarantees.",
                x + 6f, y, mutedPaint
            )

            doc.finishPage(page)
            val out = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open PDF destination."))
            out.use { doc.writeTo(it) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            doc.close()
        }
    }
}
