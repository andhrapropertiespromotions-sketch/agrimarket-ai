package com.example.data

import com.example.ui.MarketAnalyticsSnapshot
import kotlin.math.ceil

enum class ChatChartType(val label: String, val shortLabel: String) {
    LINE("Line Plot", "Line"),
    AREA("Area Plot", "Area"),
    BAR("Bar Chart", "Bar"),
    HORIZONTAL_BAR("Ranked Bar", "H-Bar"),
    PIE_DONUT("Donut / Pie", "Donut"),
    SCATTER("Scatter + Trend", "Scatter"),
    BOX_RANGE("Box & Whisker", "Box"),
    HISTOGRAM("Histogram", "Hist"),
    RADAR("Radar Scorecard", "Radar")
}

data class BoxStat(
    val label: String,
    val min: Double,
    val q1: Double,
    val median: Double,
    val q3: Double,
    val max: Double
)

data class ChatChartSpec(
    val type: ChatChartType,
    val title: String,
    val subtitle: String,
    val unit: String = "₹/q",
    val labels: List<String> = emptyList(),
    val values: List<Double> = emptyList(),
    val secondaryValues: List<Double> = emptyList(),
    val secondaryLabel: String = "",
    val boxStats: List<BoxStat> = emptyList(),
    val highlightIndex: Int = -1
)

object ChatChartEngine {

    /** Fast deterministic NLP keyword matcher supporting English & Telugu plot requests. */
    fun detectKeywordIntents(question: String): List<ChatChartType> {
        val q = question.lowercase()
        if (
            q.contains("all plot") || q.contains("all chart") || q.contains("all visual") ||
            q.contains("every chart") || q.contains("every plot") || q.contains("all graphs") ||
            q.contains("అన్ని చార్ట్") || q.contains("అన్ని ప్లాట్")
        ) {
            return ChatChartType.entries.toList()
        }

        val hits = linkedSetOf<ChatChartType>()
        if (q.contains("line") || q.contains("trend") || q.contains("లైన్") || q.contains("ట్రెండ్")) hits.add(ChatChartType.LINE)
        if (q.contains("area") || q.contains("forecast") || q.contains("ఏరియా") || q.contains("అంచనా")) hits.add(ChatChartType.AREA)
        if (q.contains("horizontal") || q.contains("rank") || q.contains("top crop") || q.contains("best crop") || q.contains("వచ్చే ఏడాది")) hits.add(ChatChartType.HORIZONTAL_BAR)
        if (q.contains("bar") || q.contains("column") || q.contains("district") || q.contains("mandi") || q.contains("compare") || q.contains("బార్") || q.contains("జిల్లా")) hits.add(ChatChartType.BAR)
        if (q.contains("pie") || q.contains("donut") || q.contains("share") || q.contains("breakdown") || q.contains("పై చార్ట్") || q.contains("వాటా")) hits.add(ChatChartType.PIE_DONUT)
        if (q.contains("scatter") || q.contains("regression") || q.contains("correlat") || q.contains("rain") || q.contains("arrival") || q.contains("వర్షం")) hits.add(ChatChartType.SCATTER)
        if (q.contains("box") || q.contains("whisker") || q.contains("spread") || q.contains("quartile") || q.contains("5-year") || q.contains("5 year") || q.contains("5 ఏళ్ల")) hits.add(ChatChartType.BOX_RANGE)
        if (q.contains("hist") || q.contains("distribut") || q.contains("frequency") || q.contains("volatility") || q.contains("risk")) hits.add(ChatChartType.HISTOGRAM)
        if (q.contains("radar") || q.contains("spider") || q.contains("scorecard") || q.contains("deep learning") || q.contains("model")) hits.add(ChatChartType.RADAR)

        return hits.toList()
    }

    /** Generates grounded chart specs from real AP & Telangana snapshot data. */
    fun buildCharts(
        types: List<ChatChartType>,
        snapshot: MarketAnalyticsSnapshot,
        quant: QuantAnalyticsSnapshot,
        nextYearRecs: List<NextYearCropRecommendation>
    ): List<ChatChartSpec> {
        val unique = types.distinct()
        return unique.map { buildSpec(it, snapshot, quant, nextYearRecs) }
    }

    fun buildSpec(
        type: ChatChartType,
        snapshot: MarketAnalyticsSnapshot,
        quant: QuantAnalyticsSnapshot,
        nextYearRecs: List<NextYearCropRecommendation>
    ): ChatChartSpec {
        val cropName = snapshot.crop.name
        val distName = snapshot.district.name
        val stateCode = snapshot.state.shortCode

        return when (type) {
            ChatChartType.LINE -> {
                val tech = quant.technicalSeries.takeLast(30)
                if (tech.isNotEmpty()) {
                    ChatChartSpec(
                        type = ChatChartType.LINE,
                        title = "$cropName Price & SMA-7 (30D)",
                        subtitle = "$distName • ${snapshot.latestPoint?.source ?: "Reference 5Y"}",
                        unit = "₹/q",
                        labels = tech.map { it.date.takeLast(5) },
                        values = tech.map { it.price },
                        secondaryValues = tech.map { it.sma7 },
                        secondaryLabel = "SMA-7"
                    )
                } else {
                    val pts = snapshot.series.takeLast(30)
                    ChatChartSpec(
                        type = ChatChartType.LINE,
                        title = "$cropName Price Trend (30D)",
                        subtitle = distName,
                        unit = "₹/q",
                        labels = pts.map { it.date.takeLast(5) },
                        values = pts.map { it.modalPrice }
                    )
                }
            }

            ChatChartType.AREA -> {
                val fc = snapshot.forecast.points
                if (fc.isNotEmpty()) {
                    ChatChartSpec(
                        type = ChatChartType.AREA,
                        title = "$cropName Forecast Trajectory (${fc.size}D)",
                        subtitle = "Predicted median with upper confidence band",
                        unit = "₹/q",
                        labels = fc.map { it.date.takeLast(5) },
                        values = fc.map { it.predicted },
                        secondaryValues = fc.map { it.upperBound },
                        secondaryLabel = "Upper 80%"
                    )
                } else {
                    val pts = snapshot.series.takeLast(30)
                    ChatChartSpec(
                        type = ChatChartType.AREA,
                        title = "$cropName 30D Area Curve",
                        subtitle = distName,
                        unit = "₹/q",
                        labels = pts.map { it.date.takeLast(5) },
                        values = pts.map { it.modalPrice }
                    )
                }
            }

            ChatChartType.BAR -> {
                val comp = snapshot.districtComparison.take(8)
                val hl = comp.indexOfFirst { it.first.equals(distName, true) }
                ChatChartSpec(
                    type = ChatChartType.BAR,
                    title = "$stateCode District Modal Prices ($cropName)",
                    subtitle = "Top ${comp.size} districts today (highlighted: $distName)",
                    unit = "₹/q",
                    labels = comp.map { it.first.take(6) },
                    values = comp.map { it.second },
                    highlightIndex = hl
                )
            }

            ChatChartType.HORIZONTAL_BAR -> {
                if (nextYearRecs.isNotEmpty()) {
                    val top = nextYearRecs.take(6)
                    ChatChartSpec(
                        type = ChatChartType.HORIZONTAL_BAR,
                        title = "Next-Year Crop Suitability ($distName)",
                        subtitle = "Composite score (0–100) from 5Y trend, upside & stability",
                        unit = "pts",
                        labels = top.map { it.crop.name.take(12) },
                        values = top.map { it.suitabilityScore },
                        highlightIndex = 0
                    )
                } else {
                    val comp = snapshot.districtComparison.take(6)
                    ChatChartSpec(
                        type = ChatChartType.HORIZONTAL_BAR,
                        title = "Top $stateCode Markets ($cropName)",
                        subtitle = "Ranked by modal price today",
                        unit = "₹/q",
                        labels = comp.map { it.first },
                        values = comp.map { it.second },
                        highlightIndex = 0
                    )
                }
            }

            ChatChartType.PIE_DONUT -> {
                val yrs = snapshot.fiveYear.years.takeLast(5)
                if (yrs.isNotEmpty()) {
                    ChatChartSpec(
                        type = ChatChartType.PIE_DONUT,
                        title = "5-Year Arrivals Share ($cropName)",
                        subtitle = "Annual tonnage distribution in $distName",
                        unit = "t",
                        labels = yrs.map { it.year.toString() },
                        values = yrs.map { it.totalArrivalsTonnes.coerceAtLeast(1.0) }
                    )
                } else {
                    val comp = snapshot.districtComparison.take(5)
                    ChatChartSpec(
                        type = ChatChartType.PIE_DONUT,
                        title = "$stateCode Market Price Weight",
                        subtitle = "Relative price share across top 5 districts",
                        unit = "₹/q",
                        labels = comp.map { it.first },
                        values = comp.map { it.second }
                    )
                }
            }

            ChatChartType.SCATTER -> {
                val sample = snapshot.series.takeLast(120)
                ChatChartSpec(
                    type = ChatChartType.SCATTER,
                    title = "Scatter: Arrivals vs Price (r=${"%+.2f".format(snapshot.priceArrivalReg.pearsonR)})",
                    subtitle = "120-day supply–price cloud with OLS trendline",
                    unit = "₹/q",
                    labels = listOf("Arrivals (t)", "Price (₹/q)"),
                    values = sample.map { it.arrivalsTonnes },
                    secondaryValues = sample.map { it.modalPrice },
                    secondaryLabel = "OLS Fit"
                )
            }

            ChatChartType.BOX_RANGE -> {
                val byYear = snapshot.series.groupBy { it.date.take(4) }.toSortedMap()
                val boxes = byYear.entries.toList().takeLast(6).map { (yr, pts) ->
                    val sorted = pts.map { it.modalPrice }.sorted()
                    BoxStat(
                        label = yr,
                        min = sorted.first(),
                        q1 = percentile(sorted, 0.25),
                        median = percentile(sorted, 0.50),
                        q3 = percentile(sorted, 0.75),
                        max = sorted.last()
                    )
                }
                ChatChartSpec(
                    type = ChatChartType.BOX_RANGE,
                    title = "5-Year Price Spread (Box & Whisker)",
                    subtitle = "Min / Q1 / Median / Q3 / Max for $cropName",
                    unit = "₹/q",
                    boxStats = boxes
                )
            }

            ChatChartType.HISTOGRAM -> {
                val bins = quant.histogram
                val curIdx = bins.indexOfFirst { it.containsCurrent }
                ChatChartSpec(
                    type = ChatChartType.HISTOGRAM,
                    title = "Price Distribution Histogram (5Y)",
                    subtitle = "Daily frequency buckets (highlighted: current band)",
                    unit = "days",
                    labels = bins.map { "₹${"%.0f".format(it.rangeStart / 100.0)}h" },
                    values = bins.map { it.count.toDouble() },
                    highlightIndex = curIdx
                )
            }

            ChatChartType.RADAR -> {
                val cagrScore = ((snapshot.fiveYear.cagrPct + 10.0) * 3.8).coerceIn(12.0, 98.0)
                val stabilityScore = (100.0 - quant.annualizedVolPct * 1.4).coerceIn(15.0, 96.0)
                val momentumScore = when (quant.momentumSignal) {
                    "BULLISH" -> 88.0
                    "BEARISH" -> 32.0
                    else -> 60.0
                }
                val rsiBalance = (100.0 - kotlin.math.abs(quant.latestRsi14 - 50.0) * 1.5).coerceIn(20.0, 95.0)
                val mspScore = snapshot.mspComparison?.let { comp ->
                    (55.0 + comp.diffPct * 1.8).coerceIn(15.0, 98.0)
                } ?: 62.0
                val demandScore = (snapshot.supplyDemand.supplyIndex * 55.0).coerceIn(20.0, 96.0)

                ChatChartSpec(
                    type = ChatChartType.RADAR,
                    title = "$cropName Multi-Factor Scorecard",
                    subtitle = "Normalized 0–100 quantitative profile (5Y data)",
                    unit = "pts",
                    labels = listOf("Trend", "Stability", "Momentum", "RSI Fit", "MSP Safe", "Liquidity"),
                    values = listOf(cagrScore, stabilityScore, momentumScore, rsiBalance, mspScore, demandScore)
                )
            }
        }
    }

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.isEmpty()) return 0.0
        val idx = (p * (sorted.size - 1))
        val lo = idx.toInt().coerceIn(0, sorted.lastIndex)
        val hi = ceil(idx).toInt().coerceIn(0, sorted.lastIndex)
        val frac = idx - lo
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac
    }
}
