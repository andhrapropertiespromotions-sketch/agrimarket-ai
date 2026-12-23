package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.data.ForecastPoint
import com.example.data.PriceSeriesPoint
import com.example.data.RegressionResult
import com.example.data.YearlyStats
import kotlin.math.max
import kotlin.math.min

@Composable
fun ForecastBandChart(
    history: List<PriceSeriesPoint>,
    forecast: List<ForecastPoint>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val forecastColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val bandColor = forecastColor.copy(alpha = 0.20f)
    val pointHalo = MaterialTheme.colorScheme.surface

    val recentHistory = history.takeLast(28)
    val allValues = buildList {
        recentHistory.forEach { add(it.modalPrice) }
        forecast.forEach {
            add(it.lowerBound)
            add(it.upperBound)
            add(it.predicted)
        }
    }
    if (allValues.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Not enough price points yet", style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    val minVal = allValues.min() * 0.96
    val maxVal = allValues.max() * 1.04
    val span = (maxVal - minVal).coerceAtLeast(1.0)
    val totalCount = recentHistory.size + forecast.size

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("₹${"%.0f".format(maxVal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(lineColor, "Observed")
                LegendDot(forecastColor, "Forecast & 80% Band")
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = if (totalCount > 1) w / (totalCount - 1) else w

            fun yFor(v: Double): Float = (h - ((v - minVal) / span).toFloat() * (h - 16f) - 8f)

            // Grid lines
            for (g in 0..3) {
                val gy = g * (h / 3f)
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            // History path
            if (recentHistory.isNotEmpty()) {
                val histPath = Path()
                recentHistory.forEachIndexed { idx, pt ->
                    val x = idx * stepX
                    val y = yFor(pt.modalPrice)
                    if (idx == 0) histPath.moveTo(x, y) else histPath.lineTo(x, y)
                }
                drawPath(
                    histPath,
                    color = lineColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Forecast uncertainty band & dashed median
            if (forecast.isNotEmpty() && recentHistory.isNotEmpty()) {
                val lastIdx = recentHistory.lastIndex
                val lastX = lastIdx * stepX
                val lastY = yFor(recentHistory.last().modalPrice)

                val bandPath = Path()
                bandPath.moveTo(lastX, lastY)
                forecast.forEachIndexed { i, fp ->
                    bandPath.lineTo((lastIdx + 1 + i) * stepX, yFor(fp.upperBound))
                }
                for (i in forecast.indices.reversed()) {
                    val fp = forecast[i]
                    bandPath.lineTo((lastIdx + 1 + i) * stepX, yFor(fp.lowerBound))
                }
                bandPath.close()
                drawPath(bandPath, color = bandColor)

                val fcPath = Path()
                fcPath.moveTo(lastX, lastY)
                forecast.forEachIndexed { i, fp ->
                    fcPath.lineTo((lastIdx + 1 + i) * stepX, yFor(fp.predicted))
                }
                drawPath(
                    fcPath,
                    color = forecastColor,
                    style = Stroke(
                        width = 5f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    )
                )

                // Separator marker for "Today"
                drawLine(
                    color = lineColor.copy(alpha = 0.4f),
                    start = Offset(lastX, 0f),
                    end = Offset(lastX, h),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )

                // Highlight latest & terminal points
                drawCircle(pointHalo, radius = 9f, center = Offset(lastX, lastY))
                drawCircle(lineColor, radius = 6f, center = Offset(lastX, lastY))

                val endX = (lastIdx + forecast.size) * stepX
                val endY = yFor(forecast.last().predicted)
                drawCircle(pointHalo, radius = 9f, center = Offset(endX, endY))
                drawCircle(forecastColor, radius = 6f, center = Offset(endX, endY))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "₹${"%.0f".format(minVal)}  •  ${recentHistory.firstOrNull()?.date?.takeLast(5) ?: ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Today → ${forecast.lastOrNull()?.date?.takeLast(5) ?: ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ArrivalsBarChart(
    series: List<PriceSeriesPoint>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    val recent = series.takeLast(14)
    val maxArr = (recent.maxOfOrNull { it.arrivalsTonnes } ?: 1.0).coerceAtLeast(1.0)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        if (recent.isEmpty()) return@Canvas
        val gap = 6f
        val barWidth = ((size.width - gap * (recent.size - 1)) / recent.size).coerceAtLeast(4f)
        recent.forEachIndexed { idx, pt ->
            val ratio = (pt.arrivalsTonnes / maxArr).toFloat().coerceIn(0.06f, 1f)
            val bh = ratio * size.height
            drawRoundRect(
                color = barColor,
                topLeft = Offset(idx * (barWidth + gap), size.height - bh),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
    }
}

@Composable
fun DistrictComparisonChart(
    items: List<Pair<String, Double>>,
    selectedDistrict: String,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val otherColor = MaterialTheme.colorScheme.primaryContainer
    val maxPrice = (items.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (dist, price) ->
            val isSelected = dist.equals(selectedDistrict, ignoreCase = true)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        dist,
                        style = if (isSelected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "₹${"%.0f".format(price)}/q",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRoundRect(
                            color = otherColor.copy(alpha = 0.55f),
                            size = size,
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        val widthFrac = (price / maxPrice).toFloat().coerceIn(0.12f, 1f)
                        drawRoundRect(
                            color = if (isSelected) activeColor else activeColor.copy(alpha = 0.5f),
                            size = Size(size.width * widthFrac, size.height),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RegressionScatterChart(
    xs: List<Double>,
    ys: List<Double>,
    regression: RegressionResult,
    xLabel: String,
    yLabel: String,
    modifier: Modifier = Modifier
) {
    val dotColor = MaterialTheme.colorScheme.primary
    val trendColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    if (xs.size < 3 || ys.size < 3) return
    val minX = xs.min()
    val maxX = xs.max()
    val minY = min(ys.min(), regression.intercept + regression.slope * minX)
    val maxY = max(ys.max(), regression.intercept + regression.slope * maxX)
    val spanX = (maxX - minX).coerceAtLeast(1e-4)
    val spanY = (maxY - minY).coerceAtLeast(1e-4)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$yLabel vs $xLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("r = ${"%.2f".format(regression.pearsonR)}  •  R² = ${"%.2f".format(regression.rSquared)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
        ) {
            val w = size.width
            val h = size.height
            drawRect(color = gridColor.copy(alpha = 0.14f), size = size)
            for (g in 1..2) {
                drawLine(gridColor, Offset(0f, g * h / 3f), Offset(w, g * h / 3f), strokeWidth = 1f)
            }
            val n = minOf(xs.size, ys.size)
            val stride = if (n > 180) (n / 150).coerceAtLeast(1) else 1
            var i = 0
            while (i < n) {
                val px = ((xs[i] - minX) / spanX).toFloat() * (w - 20f) + 10f
                val py = h - (((ys[i] - minY) / spanY).toFloat() * (h - 20f) + 10f)
                drawCircle(dotColor.copy(alpha = 0.65f), radius = 5.5f, center = Offset(px, py))
                i += stride
            }
            val y1 = h - (((regression.intercept + regression.slope * minX - minY) / spanY).toFloat() * (h - 20f) + 10f)
            val y2 = h - (((regression.intercept + regression.slope * maxX - minY) / spanY).toFloat() * (h - 20f) + 10f)
            drawLine(trendColor, Offset(10f, y1), Offset(w - 10f, y2), strokeWidth = 4.5f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun MultiYearSeasonalityChart(
    years: List<YearlyStats>,
    nextYearOutlook: List<Double>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val basePrimary = MaterialTheme.colorScheme.primary
    val nextColor = MaterialTheme.colorScheme.secondary
    val yearPalette = listOf(
        Color(0xFF7FA895),
        Color(0xFF5D9484),
        Color(0xFF3E7E6C),
        Color(0xFF286552),
        basePrimary,
        Color(0xFF1B4332)
    )

    val allValues = buildList {
        years.forEach { ys -> addAll(ys.monthlyAvgs.values) }
        nextYearOutlook.filter { it > 0.0 }.forEach { add(it) }
    }
    if (allValues.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(200.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Not enough multi-year data yet", style = MaterialTheme.typography.bodySmall)
        }
        return
    }

    val minVal = allValues.min() * 0.94
    val maxVal = allValues.max() * 1.06
    val span = (maxVal - minVal).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "₹${"%.0f".format(maxVal)}/q",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Monthly Avg (Jan–Dec)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = w / 11f
            fun yFor(v: Double): Float = h - (((v - minVal) / span).toFloat() * (h - 20f) + 10f)

            for (g in 0..3) {
                val gy = g * (h / 3f)
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            // Historical years curves
            years.forEachIndexed { yIdx, ys ->
                val color = yearPalette.getOrElse(yIdx % yearPalette.size) { basePrimary }
                val alpha = 0.35f + (yIdx + 1f) / (years.size.coerceAtLeast(1)) * 0.65f
                val strokeWidth = if (yIdx == years.lastIndex) 5f else 3f
                val path = Path()
                var started = false
                for (m in 1..12) {
                    val v = ys.monthlyAvgs[m] ?: continue
                    val x = (m - 1) * stepX
                    val y = yFor(v)
                    if (!started) {
                        path.moveTo(x, y)
                        started = true
                    } else {
                        path.lineTo(x, y)
                    }
                }
                if (started) {
                    drawPath(
                        path = path,
                        color = color.copy(alpha = alpha),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            // Projected next-year dashed curve
            if (nextYearOutlook.size == 12) {
                val nextPath = Path()
                nextYearOutlook.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = yFor(v)
                    if (idx == 0) nextPath.moveTo(x, y) else nextPath.lineTo(x, y)
                }
                drawPath(
                    path = nextPath,
                    color = nextColor,
                    style = Stroke(
                        width = 6f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    )
                )
            }
        }

        // X-axis months
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Jan", "Mar", "May", "Jul", "Sep", "Nov", "Dec").forEach { m ->
                Text(m, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Legend row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "₹${"%.0f".format(minVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            years.forEachIndexed { yIdx, ys ->
                val color = yearPalette.getOrElse(yIdx % yearPalette.size) { basePrimary }
                val alpha = 0.45f + (yIdx + 1f) / (years.size.coerceAtLeast(1)) * 0.55f
                LegendDot(color.copy(alpha = alpha), ys.year.toString())
            }
            LegendDot(nextColor, "Next Yr (Est)")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
