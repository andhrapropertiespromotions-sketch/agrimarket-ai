package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AgriReferenceData
import com.example.data.HistogramBin
import com.example.data.LagCorrelationPoint
import com.example.data.SeasonalityCell
import com.example.data.TechnicalPoint
import java.util.Locale
import kotlin.math.abs

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * 90-day Bollinger Bands (20, 2σ), modal price line, SMA-7 fast line, and dashed SMA-30 trend line,
 * paired with a compact RSI-14 oscillator strip underneath.
 */
@Composable
fun TechnicalIndicatorChart(
    points: List<TechnicalPoint>,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Not enough history for technical bands yet", style = MaterialTheme.typography.bodySmall)
        }
        return
    }

    val priceColor = MaterialTheme.colorScheme.primary
    val sma7Color = MaterialTheme.colorScheme.secondary
    val sma30Color = MaterialTheme.colorScheme.tertiary
    val bandFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val bandEdge = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val errorColor = MaterialTheme.colorScheme.error

    val minVal = points.minOf { minOf(it.lowerBand, it.price) } * 0.98
    val maxVal = points.maxOf { maxOf(it.upperBand, it.price) } * 1.02
    val span = (maxVal - minVal).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "₹${"%.0f".format(maxVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ChartLegendDot(priceColor, "Price")
                ChartLegendDot(sma7Color, "SMA-7")
                ChartLegendDot(sma30Color, "SMA-30")
                ChartLegendDot(bandEdge, "BB(20,2σ)")
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(195.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = w / (points.size - 1).coerceAtLeast(1)
            fun yFor(v: Double): Float = h - ((v - minVal) / span).toFloat() * (h - 16f) - 8f

            // Horizontal gridlines
            for (g in 0..3) {
                val gy = g * (h / 3f)
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            // Bollinger Band shaded polygon
            val bandPath = Path()
            val upperLine = Path()
            val lowerLine = Path()
            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val yU = yFor(pt.upperBand)
                val yL = yFor(pt.lowerBand)
                if (idx == 0) {
                    bandPath.moveTo(x, yU)
                    upperLine.moveTo(x, yU)
                    lowerLine.moveTo(x, yL)
                } else {
                    bandPath.lineTo(x, yU)
                    upperLine.lineTo(x, yU)
                    lowerLine.lineTo(x, yL)
                }
            }
            for (idx in points.lastIndex downTo 0) {
                bandPath.lineTo(idx * stepX, yFor(points[idx].lowerBand))
            }
            bandPath.close()
            drawPath(bandPath, color = bandFill)
            drawPath(upperLine, color = bandEdge, style = Stroke(width = 1.8f))
            drawPath(lowerLine, color = bandEdge, style = Stroke(width = 1.8f))

            // SMA-30 dashed trend
            val sma30Path = Path()
            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val y = yFor(pt.sma30)
                if (idx == 0) sma30Path.moveTo(x, y) else sma30Path.lineTo(x, y)
            }
            drawPath(
                sma30Path,
                color = sma30Color,
                style = Stroke(
                    width = 3.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    cap = StrokeCap.Round
                )
            )

            // SMA-7 fast moving average
            val sma7Path = Path()
            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val y = yFor(pt.sma7)
                if (idx == 0) sma7Path.moveTo(x, y) else sma7Path.lineTo(x, y)
            }
            drawPath(
                sma7Path,
                color = sma7Color,
                style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Modal price line
            val pricePath = Path()
            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val y = yFor(pt.price)
                if (idx == 0) pricePath.moveTo(x, y) else pricePath.lineTo(x, y)
            }
            drawPath(
                pricePath,
                color = priceColor,
                style = Stroke(width = 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Date footer & RSI strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(points.first().date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("₹${"%.0f".format(minVal)} floor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(points.last().date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("RSI-14 Oscillator (30 Oversold / 70 Overbought)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${"%.1f".format(points.last().rsi14)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = when {
                    points.last().rsi14 >= 70.0 -> errorColor
                    points.last().rsi14 <= 30.0 -> priceColor
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = w / (points.size - 1).coerceAtLeast(1)
            fun yRsi(v: Double): Float = h - (v.coerceIn(0.0, 100.0) / 100.0).toFloat() * h

            // 30-70 neutral band
            val y70 = yRsi(70.0)
            val y30 = yRsi(30.0)
            drawRect(
                color = gridColor.copy(alpha = 0.25f),
                topLeft = Offset(0f, y70),
                size = Size(w, y30 - y70)
            )
            drawLine(errorColor.copy(alpha = 0.65f), Offset(0f, y70), Offset(w, y70), strokeWidth = 1.5f)
            drawLine(priceColor.copy(alpha = 0.65f), Offset(0f, y30), Offset(w, y30), strokeWidth = 1.5f)

            val rsiPath = Path()
            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val y = yRsi(pt.rsi14)
                if (idx == 0) rsiPath.moveTo(x, y) else rsiPath.lineTo(x, y)
            }
            drawPath(
                rsiPath,
                color = sma30Color,
                style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Power BI Matrix–style Year × 12 Months seasonality heatmap.
 */
@Composable
fun SeasonalityHeatmapChart(
    years: List<Int>,
    cells: List<SeasonalityCell>,
    minPrice: Double,
    maxPrice: Double,
    modifier: Modifier = Modifier
) {
    if (years.isEmpty() || cells.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No seasonality matrix available yet", style = MaterialTheme.typography.bodySmall)
        }
        return
    }

    val lowColor = MaterialTheme.colorScheme.surfaceVariant
    val midColor = MaterialTheme.colorScheme.secondaryContainer
    val highColor = MaterialTheme.colorScheme.primary
    val cellLookup = cells.associateBy { it.year to it.month }
    val scrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Header row (Months)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Year",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(44.dp)
                    )
                    for (m in 1..12) {
                        Text(
                            AgriReferenceData.monthShort(m),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(48.dp)
                        )
                    }
                }

                // Data rows
                years.forEach { yr ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            yr.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.width(44.dp)
                        )
                        for (m in 1..12) {
                            val cell = cellLookup[yr to m]
                            if (cell == null) {
                                Box(
                                    modifier = Modifier
                                        .width(48.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(lowColor.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("—", fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
                                }
                            } else {
                                val bg = if (cell.normalized < 0.5f) {
                                    lerp(lowColor, midColor, cell.normalized * 2f)
                                } else {
                                    lerp(midColor, highColor, (cell.normalized - 0.5f) * 2f)
                                }
                                val fg = if (cell.normalized >= 0.62f) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                                val label = if (cell.avgPrice >= 1000.0) {
                                    "₹${"%.1f".format(Locale.US, cell.avgPrice / 1000.0)}k"
                                } else {
                                    "₹${"%.0f".format(Locale.US, cell.avgPrice)}"
                                }
                                Box(
                                    modifier = Modifier
                                        .width(48.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Gradient Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("₹${"%.0f".format(minPrice)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(listOf(lowColor, midColor, highColor)))
            )
            Text("₹${"%.0f".format(maxPrice)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "Scroll horizontally to inspect all 12 months. Darker cells mark peak-price selling windows.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 10-bin Price Distribution Histogram highlighting the bucket containing today's price.
 */
@Composable
fun PriceHistogramChart(
    bins: List<HistogramBin>,
    modifier: Modifier = Modifier
) {
    if (bins.isEmpty()) return
    val maxCount = bins.maxOf { it.count }.coerceAtLeast(1)
    val normalBar = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    val currentBar = MaterialTheme.colorScheme.secondary
    val baseLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Days per price bucket", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChartLegendDot(normalBar, "5Y History")
                ChartLegendDot(currentBar, "Current Price")
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            val w = size.width
            val h = size.height
            val gap = 6f
            val barW = ((w - gap * (bins.size - 1)) / bins.size).coerceAtLeast(6f)
            bins.forEachIndexed { idx, bin ->
                val frac = bin.count.toFloat() / maxCount.toFloat()
                val bh = (frac * (h - 16f)).coerceAtLeast(if (bin.count > 0) 6f else 2f)
                val x = idx * (barW + gap)
                drawRoundRect(
                    color = if (bin.containsCurrent) currentBar else normalBar,
                    topLeft = Offset(x, h - bh),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
            drawLine(baseLineColor, Offset(0f, h), Offset(w, h), strokeWidth = 2f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("₹${"%.0f".format(bins.first().rangeStart)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val currentIdx = bins.indexOfFirst { it.containsCurrent }
            if (currentIdx >= 0) {
                val b = bins[currentIdx]
                Text(
                    "Now in ₹${"%.0f".format(b.rangeStart)}–${"%.0f".format(b.rangeEnd)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Text("₹${"%.0f".format(bins.last().rangeEnd)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Diverging grouped bar chart showing Pearson r across lag horizons (0d, 3d, 7d, 14d, 21d, 30d).
 */
@Composable
fun LagCorrelationBarChart(
    lags: List<LagCorrelationPoint>,
    modifier: Modifier = Modifier
) {
    if (lags.isEmpty()) return
    val arrColor = MaterialTheme.colorScheme.primary
    val rainColor = MaterialTheme.colorScheme.tertiary
    val zeroLine = MaterialTheme.colorScheme.outline

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ChartLegendDot(arrColor, "Arrivals → Price")
            ChartLegendDot(rainColor, "Rainfall → Price")
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            val w = size.width
            val h = size.height
            val midY = h / 2f
            val groupW = w / lags.size
            val barW = (groupW * 0.28f).coerceAtLeast(8f)

            drawLine(zeroLine, Offset(0f, midY), Offset(w, midY), strokeWidth = 2f)
            drawLine(
                zeroLine.copy(alpha = 0.35f), Offset(0f, midY - h * 0.4f), Offset(w, midY - h * 0.4f),
                strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )
            drawLine(
                zeroLine.copy(alpha = 0.35f), Offset(0f, midY + h * 0.4f), Offset(w, midY + h * 0.4f),
                strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )

            lags.forEachIndexed { idx, pt ->
                val centerX = idx * groupW + groupW / 2f

                val aH = (pt.arrivalCorr.toFloat().coerceIn(-1f, 1f)) * (h * 0.44f)
                drawRoundRect(
                    color = arrColor,
                    topLeft = Offset(centerX - barW - 2f, if (aH >= 0f) midY - aH else midY),
                    size = Size(barW, abs(aH).coerceAtLeast(3f)),
                    cornerRadius = CornerRadius(4f, 4f)
                )

                val rH = (pt.rainCorr.toFloat().coerceIn(-1f, 1f)) * (h * 0.44f)
                drawRoundRect(
                    color = rainColor,
                    topLeft = Offset(centerX + 2f, if (rH >= 0f) midY - rH else midY),
                    size = Size(barW, abs(rH).coerceAtLeast(3f)),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            lags.forEach { pt ->
                Text(
                    "+${pt.lagDays}d",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Text(
            "Tests whether arrival surges or rain events lead price shifts days later (Pearson r ∈ [-1, +1]).",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 4×4 color-coded Pearson correlation matrix for [Price, Arr, Rain, Temp].
 */
@Composable
fun CorrelationMatrixGrid(
    matrix: List<List<Double>>,
    modifier: Modifier = Modifier
) {
    val labels = listOf("Price", "Arr", "Rain", "Temp")
    if (matrix.size < 4) return

    val posMax = MaterialTheme.colorScheme.primary
    val negMax = MaterialTheme.colorScheme.tertiary
    val neutral = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        // Header row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Spacer(Modifier.width(46.dp))
            labels.forEach { label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        for (r in 0 until 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    labels[r],
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(46.dp)
                )
                for (c in 0 until 4) {
                    val v = matrix[r].getOrElse(c) { 0.0 }.coerceIn(-1.0, 1.0)
                    val mag = abs(v).toFloat()
                    val bg = if (v >= 0.0) lerp(neutral, posMax, mag) else lerp(neutral, negMax, mag)
                    val fg = if (mag >= 0.58f) {
                        if (v >= 0.0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "%+.2f".format(Locale.US, v),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = fg
                        )
                    }
                }
            }
        }
    }
}
