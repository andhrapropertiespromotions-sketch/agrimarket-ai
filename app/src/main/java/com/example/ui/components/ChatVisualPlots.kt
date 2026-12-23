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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AnalyticsEngine
import com.example.data.BoxStat
import com.example.data.ChatChartSpec
import com.example.data.ChatChartType
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChatPlotCard(
    spec: ChatChartSpec,
    modifier: Modifier = Modifier,
    onSwitchType: ((ChatChartType) -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        spec.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        spec.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        spec.type.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            when (spec.type) {
                ChatChartType.LINE -> LinePlotCanvas(spec)
                ChatChartType.AREA -> AreaPlotCanvas(spec)
                ChatChartType.BAR -> BarPlotCanvas(spec)
                ChatChartType.HORIZONTAL_BAR -> HorizontalBarCanvas(spec)
                ChatChartType.PIE_DONUT -> PieDonutCanvas(spec)
                ChatChartType.SCATTER -> ScatterPlotCanvas(spec)
                ChatChartType.BOX_RANGE -> BoxPlotCanvas(spec.boxStats, spec.unit)
                ChatChartType.HISTOGRAM -> HistogramPlotCanvas(spec)
                ChatChartType.RADAR -> RadarPlotCanvas(spec)
            }

            if (onSwitchType != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChatChartType.entries.forEach { t ->
                        FilterChip(
                            selected = t == spec.type,
                            onClick = { if (t != spec.type) onSwitchType(t) },
                            label = { Text(t.shortLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LinePlotCanvas(spec: ChatChartSpec) {
    val vals = spec.values
    if (vals.size < 2) {
        Text("Insufficient points", style = MaterialTheme.typography.bodySmall)
        return
    }
    val sec = spec.secondaryValues
    val all = if (sec.size == vals.size) vals + sec else vals
    val minV = all.min() * 0.97
    val maxV = all.max() * 1.03
    val span = (maxV - minV).coerceAtLeast(1.0)
    val lineColor = MaterialTheme.colorScheme.primary
    val secColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatCompact(maxV, spec.unit), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (spec.secondaryLabel.isNotBlank() && sec.size == vals.size) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MiniDot(lineColor, "Price")
                    MiniDot(secColor, spec.secondaryLabel)
                }
            }
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            val w = size.width
            val h = size.height
            val stepX = w / (vals.size - 1).coerceAtLeast(1)
            fun yFor(v: Double) = h - ((v - minV) / span).toFloat() * (h - 14f) - 7f

            for (g in 0..3) {
                drawLine(gridColor, Offset(0f, g * h / 3f), Offset(w, g * h / 3f), strokeWidth = 1f)
            }
            if (sec.size == vals.size) {
                val p2 = Path()
                sec.forEachIndexed { i, v ->
                    val x = i * stepX; val y = yFor(v)
                    if (i == 0) p2.moveTo(x, y) else p2.lineTo(x, y)
                }
                drawPath(
                    p2, secColor,
                    style = Stroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)), cap = StrokeCap.Round)
                )
            }
            val p1 = Path()
            vals.forEachIndexed { i, v ->
                val x = i * stepX; val y = yFor(v)
                if (i == 0) p1.moveTo(x, y) else p1.lineTo(x, y)
            }
            drawPath(p1, lineColor, style = Stroke(4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            // Latest marker
            drawCircle(lineColor, radius = 6f, center = Offset((vals.size - 1) * stepX, yFor(vals.last())))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(spec.labels.firstOrNull().orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Latest: ${formatCompact(vals.last(), spec.unit)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = lineColor)
            Text(spec.labels.lastOrNull().orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AreaPlotCanvas(spec: ChatChartSpec) {
    val vals = spec.values
    if (vals.size < 2) {
        Text("Insufficient points", style = MaterialTheme.typography.bodySmall)
        return
    }
    val sec = spec.secondaryValues
    val all = if (sec.size == vals.size) vals + sec else vals
    val minV = all.min() * 0.96
    val maxV = all.max() * 1.04
    val span = (maxV - minV).coerceAtLeast(1.0)
    val mainColor = MaterialTheme.colorScheme.secondary
    val upperColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(145.dp)) {
            val w = size.width
            val h = size.height
            val stepX = w / (vals.size - 1).coerceAtLeast(1)
            fun yFor(v: Double) = h - ((v - minV) / span).toFloat() * (h - 14f) - 7f

            for (g in 0..3) {
                drawLine(gridColor, Offset(0f, g * h / 3f), Offset(w, g * h / 3f), strokeWidth = 1f)
            }
            val fillPath = Path().apply {
                moveTo(0f, h)
                vals.forEachIndexed { i, v -> lineTo(i * stepX, yFor(v)) }
                lineTo(w, h)
                close()
            }
            drawPath(
                fillPath,
                brush = Brush.verticalGradient(listOf(mainColor.copy(alpha = 0.38f), mainColor.copy(alpha = 0.04f)))
            )
            if (sec.size == vals.size) {
                val upPath = Path()
                sec.forEachIndexed { i, v ->
                    if (i == 0) upPath.moveTo(i * stepX, yFor(v)) else upPath.lineTo(i * stepX, yFor(v))
                }
                drawPath(
                    upPath, upperColor,
                    style = Stroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                )
            }
            val line = Path()
            vals.forEachIndexed { i, v ->
                if (i == 0) line.moveTo(i * stepX, yFor(v)) else line.lineTo(i * stepX, yFor(v))
            }
            drawPath(line, mainColor, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(spec.labels.firstOrNull().orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Range: ${formatCompact(minV, spec.unit)} – ${formatCompact(maxV, spec.unit)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            Text(spec.labels.lastOrNull().orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BarPlotCanvas(spec: ChatChartSpec) {
    val vals = spec.values
    if (vals.isEmpty()) return
    val maxV = vals.max().coerceAtLeast(1.0)
    val barNormal = MaterialTheme.colorScheme.primary
    val barHighlight = MaterialTheme.colorScheme.secondary
    val baseLine = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(135.dp)) {
            val w = size.width
            val h = size.height
            val gap = 8f
            val bw = ((w - gap * (vals.size - 1)) / vals.size).coerceAtLeast(10f)
            vals.forEachIndexed { i, v ->
                val bh = ((v / maxV).toFloat() * (h - 14f)).coerceAtLeast(6f)
                drawRoundRect(
                    color = if (i == spec.highlightIndex) barHighlight else barNormal,
                    topLeft = Offset(i * (bw + gap), h - bh),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(7f, 7f)
                )
            }
            drawLine(baseLine, Offset(0f, h), Offset(w, h), strokeWidth = 2f)
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            vals.indices.forEach { i ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatShortNumber(vals[i]),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (i == spec.highlightIndex) barHighlight else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        spec.labels.getOrElse(i) { "" },
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalBarCanvas(spec: ChatChartSpec) {
    val vals = spec.values
    if (vals.isEmpty()) return
    val maxV = vals.max().coerceAtLeast(1.0)
    val mainColor = MaterialTheme.colorScheme.primary
    val topColor = MaterialTheme.colorScheme.secondary
    val track = MaterialTheme.colorScheme.surfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        vals.forEachIndexed { i, v ->
            val frac = (v / maxV).toFloat().coerceIn(0.05f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    spec.labels.getOrElse(i) { "#${i + 1}" },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (i == spec.highlightIndex) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.1f)
                )
                Canvas(modifier = Modifier.weight(1.8f).height(12.dp)) {
                    drawRoundRect(track, size = size, cornerRadius = CornerRadius(6f, 6f))
                    drawRoundRect(
                        color = if (i == spec.highlightIndex) topColor else mainColor,
                        size = Size(size.width * frac, size.height),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                Text(
                    formatCompact(v, spec.unit),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.7f)
                )
            }
        }
    }
}

@Composable
private fun PieDonutCanvas(spec: ChatChartSpec) {
    val vals = spec.values
    if (vals.isEmpty()) return
    val total = vals.sum().coerceAtLeast(1.0)
    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
        MaterialTheme.colorScheme.outline
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(124.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(116.dp)) {
                var startAngle = -90f
                val strokeW = 24f
                val pad = strokeW / 2f
                vals.forEachIndexed { idx, v ->
                    val sweep = (v / total * 360.0).toFloat()
                    drawArc(
                        color = palette[idx % palette.size],
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = Size(size.width - strokeW, size.height - strokeW),
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Total", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatShortNumber(total), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            vals.forEachIndexed { idx, v ->
                val pct = (v / total) * 100.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(9.dp).background(palette[idx % palette.size], CircleShape))
                        Text(spec.labels.getOrElse(idx) { "" }, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    Text("${"%.0f".format(pct)}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ScatterPlotCanvas(spec: ChatChartSpec) {
    val xs = spec.values
    val ys = spec.secondaryValues
    if (xs.size < 3 || xs.size != ys.size) {
        Text("Insufficient paired observations", style = MaterialTheme.typography.bodySmall)
        return
    }
    val reg = AnalyticsEngine.linearRegression(xs, ys)
    val minX = xs.min(); val maxX = xs.max()
    val minY = ys.min(); val maxY = ys.max()
    val spanX = (maxX - minX).coerceAtLeast(1.0)
    val spanY = (maxY - minY).coerceAtLeast(1.0)
    val dotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    val fitColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(145.dp)) {
            val w = size.width
            val h = size.height
            fun xFor(x: Double) = ((x - minX) / spanX).toFloat() * (w - 16f) + 8f
            fun yFor(y: Double) = h - ((y - minY) / spanY).toFloat() * (h - 16f) - 8f

            drawLine(gridColor, Offset(0f, h), Offset(w, h), strokeWidth = 1.5f)
            drawLine(gridColor, Offset(0f, 0f), Offset(0f, h), strokeWidth = 1.5f)

            xs.indices.forEach { i ->
                drawCircle(dotColor, radius = 4.5f, center = Offset(xFor(xs[i]), yFor(ys[i])))
            }

            // OLS regression trendline
            val y1 = reg.intercept + reg.slope * minX
            val y2 = reg.intercept + reg.slope * maxX
            drawLine(
                color = fitColor,
                start = Offset(xFor(minX), yFor(y1)),
                end = Offset(xFor(maxX), yFor(y2)),
                strokeWidth = 3.5f,
                cap = StrokeCap.Round
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(spec.labels.getOrElse(0) { "X" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("r = ${"%+.2f".format(Locale.US, reg.pearsonR)} • R² = ${"%.2f".format(Locale.US, reg.rSquared)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = fitColor)
        }
    }
}

@Composable
private fun BoxPlotCanvas(boxes: List<BoxStat>, unit: String) {
    if (boxes.isEmpty()) return
    val minV = boxes.minOf { it.min } * 0.96
    val maxV = boxes.maxOf { it.max } * 1.04
    val span = (maxV - minV).coerceAtLeast(1.0)
    val boxColor = MaterialTheme.colorScheme.primaryContainer
    val strokeColor = MaterialTheme.colorScheme.primary
    val medianColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(145.dp)) {
            val w = size.width
            val h = size.height
            val colW = w / boxes.size
            val boxW = (colW * 0.48f).coerceAtLeast(14f)
            fun yFor(v: Double) = h - ((v - minV) / span).toFloat() * (h - 14f) - 7f

            for (g in 0..3) {
                drawLine(gridColor, Offset(0f, g * h / 3f), Offset(w, g * h / 3f), strokeWidth = 1f)
            }
            boxes.forEachIndexed { i, b ->
                val cx = i * colW + colW / 2f
                val yMin = yFor(b.min); val yMax = yFor(b.max)
                val yQ1 = yFor(b.q1); val yQ3 = yFor(b.q3); val yMed = yFor(b.median)
                // Whisker vertical line
                drawLine(strokeColor, Offset(cx, yMax), Offset(cx, yMin), strokeWidth = 2.5f)
                // Whisker caps
                drawLine(strokeColor, Offset(cx - boxW * 0.3f, yMax), Offset(cx + boxW * 0.3f, yMax), strokeWidth = 2.5f)
                drawLine(strokeColor, Offset(cx - boxW * 0.3f, yMin), Offset(cx + boxW * 0.3f, yMin), strokeWidth = 2.5f)
                // IQR box
                val top = minOf(yQ3, yQ1)
                val bh = kotlin.math.abs(yQ1 - yQ3).coerceAtLeast(4f)
                drawRoundRect(boxColor, Offset(cx - boxW / 2f, top), Size(boxW, bh), CornerRadius(4f, 4f))
                drawRoundRect(strokeColor, Offset(cx - boxW / 2f, top), Size(boxW, bh), CornerRadius(4f, 4f), style = Stroke(2f))
                // Median bar
                drawLine(medianColor, Offset(cx - boxW / 2f, yMed), Offset(cx + boxW / 2f, yMed), strokeWidth = 4f)
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            boxes.forEach { b ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(b.label, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(formatShortNumber(b.median), fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text("Box = Q1–Q3 • Line = Median • Whiskers = Min–Max ($unit)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HistogramPlotCanvas(spec: ChatChartSpec) {
    BarPlotCanvas(spec)
}

@Composable
private fun RadarPlotCanvas(spec: ChatChartSpec) {
    val vals = spec.values
    val labels = spec.labels
    if (vals.size < 3) return
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val polyStroke = MaterialTheme.colorScheme.primary
    val polyFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(175.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rMax = minOf(cx, cy) * 0.78f
            val n = vals.size

            // Concentric rings (33%, 66%, 100%)
            listOf(0.33f, 0.66f, 1.0f).forEach { ring ->
                val p = Path()
                for (i in 0 until n) {
                    val angle = -PI / 2.0 + (2.0 * PI * i / n)
                    val x = cx + (rMax * ring * cos(angle)).toFloat()
                    val y = cy + (rMax * ring * sin(angle)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                drawPath(p, gridColor, style = Stroke(1.4f))
            }
            // Axes
            for (i in 0 until n) {
                val angle = -PI / 2.0 + (2.0 * PI * i / n)
                drawLine(gridColor, Offset(cx, cy), Offset(cx + (rMax * cos(angle)).toFloat(), cy + (rMax * sin(angle)).toFloat()), 1.2f)
            }
            // Data polygon
            val dataPath = Path()
            for (i in 0 until n) {
                val norm = (vals[i] / 100.0).toFloat().coerceIn(0.08f, 1.0f)
                val angle = -PI / 2.0 + (2.0 * PI * i / n)
                val x = cx + (rMax * norm * cos(angle)).toFloat()
                val y = cy + (rMax * norm * sin(angle)).toFloat()
                if (i == 0) dataPath.moveTo(x, y) else dataPath.lineTo(x, y)
            }
            dataPath.close()
            drawPath(dataPath, polyFill)
            drawPath(dataPath, polyStroke, style = Stroke(3.5f, join = StrokeJoin.Round))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            labels.indices.forEach { i ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(labels[i], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${"%.0f".format(vals[i])}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = polyStroke)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(7.dp).background(color, CircleShape))
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatCompact(v: Double, unit: String): String = when (unit) {
    "₹/q" -> "₹${formatShortNumber(v)}"
    "pts" -> "${"%.0f".format(v)} pts"
    "days" -> "${"%.0f".format(v)}d"
    "t" -> "${formatShortNumber(v)}t"
    else -> formatShortNumber(v)
}

private fun formatShortNumber(v: Double): String = when {
    v >= 100_000.0 -> "${"%.1f".format(Locale.US, v / 100_000.0)}L"
    v >= 1000.0 -> "${"%.1f".format(Locale.US, v / 1000.0)}k"
    else -> "%.0f".format(Locale.US, v)
}
