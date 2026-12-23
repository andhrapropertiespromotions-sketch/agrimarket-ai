package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BilingualStrings
import com.example.data.MlDeepLearningEngine
import com.example.data.MlDlStudioResult
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.StatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun MlDeepLearningView(
    snapshot: MarketAnalyticsSnapshot,
    strings: BilingualStrings
) {
    var horizon by remember { mutableIntStateOf(7) }
    var runTrigger by remember { mutableIntStateOf(0) }
    var training by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<MlDlStudioResult?>(null) }

    LaunchedEffect(snapshot.crop.name, snapshot.district.name, snapshot.mandi, horizon, runTrigger) {
        training = true
        result = withContext(Dispatchers.Default) {
            MlDeepLearningEngine.trainAndEvaluate(snapshot.series, horizon)
        }
        training = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Control Header
        item(key = "ml_header") {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.pick("On-Device ML & Deep Learning Lab", "మెషిన్ లెర్నింగ్ & డీప్ లెర్నింగ్ ల్యాబ్"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "${snapshot.crop.name} • ${snapshot.mandi} • Chronological 65/15/20 split",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(7, 15, 30).forEach { d ->
                        FilterChip(
                            selected = horizon == d,
                            onClick = { horizon = d },
                            label = { Text("${d}D") },
                            modifier = Modifier.testTag("mldl_horizon_${d}d")
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { runTrigger++ },
                        enabled = !training,
                        modifier = Modifier.testTag("mldl_retrain_button")
                    ) {
                        if (training) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(if (training) "Training…" else "Train")
                    }
                }

                result?.let { r ->
                    if (r.trainRows > 0) {
                        Text(
                            "Trained ${r.leaderboard.size} models • Train ${r.trainRows} / Val ${r.validationRows} / Test ${r.testRows} • ${r.trainingTimeMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val res = result
        if (training && res == null) {
            item {
                AgriCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Training MLP (Adam), GRU Cell, GBM Trees, Ridge & KNN…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else if (res != null && res.leaderboard.isNotEmpty()) {
            // 1. Multi-Model Forecast Fan Plot
            item(key = "ml_fan_plot") {
                AgriCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.pick("Multi-Model Forecast Comparison", "మోడల్స్ అంచనా పోలిక"), style = MaterialTheme.typography.titleMedium)
                    }
                    MultiModelForecastCanvas(res)
                }
            }

            // 2. Leaderboard Table
            item(key = "ml_leaderboard") {
                AgriCard {
                    Text(strings.pick("Holdout Benchmark Leaderboard (Lowest RMSE Wins)", "మోడల్ ర్యాంకింగ్ (అతి తక్కువ RMSE)"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Real error metrics on unseen final 20% test days — ensemble weights fitted strictly on validation split.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    res.leaderboard.forEachIndexed { idx, bm ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("${idx + 1}.", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Column {
                                        Text(bm.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "MAE ₹${"%.0f".format(bm.mae)} • MAPE ${"%.1f".format(bm.mapePct)}% • sMAPE ${"%.1f".format(bm.smapePct)}% • R² ${"%.2f".format(Locale.US, bm.rSquared)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(
                                            text = if (bm.isBest) "BEST" else bm.family,
                                            containerColor = when {
                                                bm.isBest -> MaterialTheme.colorScheme.primaryContainer
                                                bm.family == "DL" -> MaterialTheme.colorScheme.secondaryContainer
                                                bm.family == "Ensemble" -> MaterialTheme.colorScheme.tertiaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            contentColor = when {
                                                bm.isBest -> MaterialTheme.colorScheme.onPrimaryContainer
                                                bm.family == "DL" -> MaterialTheme.colorScheme.onSecondaryContainer
                                                bm.family == "Ensemble" -> MaterialTheme.colorScheme.onTertiaryContainer
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    Text(
                                        "RMSE ₹${"%.0f".format(bm.rmse)} • wt ${"%.0f".format(bm.ensembleWeightPct)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (idx < res.leaderboard.lastIndex) HorizontalDivider()
                        }
                    }
                }
            }

            // 4b. Model-Agnostic Permutation Importance (Validation XAI)
            if (res.permImportance.isNotEmpty()) {
                item(key = "ml_perm_importance") {
                    AgriCard {
                        Text(
                            strings.pick("Permutation Importance (Validation XAI — GBT)", "పెర్ముటేషన్ ప్రాముఖ్యత (Validation XAI)"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "RMSE increase on validation split when each feature is randomly shuffled (model-agnostic explanation).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val maxPerm = res.permImportance.maxOfOrNull { it.normalizedPct }?.coerceAtLeast(1.0) ?: 100.0
                        val barColor = MaterialTheme.colorScheme.secondary
                        val track = MaterialTheme.colorScheme.surfaceVariant
                        res.permImportance.take(6).forEach { fw ->
                            val frac = (fw.normalizedPct / maxPerm).toFloat().coerceIn(0.03f, 1f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(fw.name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.1f), maxLines = 1)
                                Canvas(modifier = Modifier.weight(1.8f).height(11.dp)) {
                                    drawRoundRect(track, size = size, cornerRadius = CornerRadius(6f, 6f))
                                    drawRoundRect(
                                        color = barColor,
                                        size = Size(size.width * frac, size.height),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                }
                                Text(
                                    "+₹${"%.0f".format(fw.signedWeight)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(0.55f)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Deep Learning Training Loss Curves (MLP Adam & GRU Cell)
            item(key = "dl_loss_curve") {
                AgriCard {
                    Text(strings.pick("Deep Learning Convergence (Training Loss MSE)", "డీప్ లెర్నింగ్ ట్రైనింగ్ లాస్ కర్వ్"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Live epoch-by-epoch backpropagation loss from Stacked MLP (Adam) & GRU Recurrent Cell.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TrainingLossCanvas(res.mlpLossCurve, res.gruLossCurve)
                }
            }

            // 4. Feature Importance (Ridge L2 Normalized Weights)
            item(key = "ml_feature_importance") {
                AgriCard {
                    Text(strings.pick("Feature Importance (Ridge L2 Weights)", "ఫీచర్ ప్రాముఖ్యత (Ridge L2)"), style = MaterialTheme.typography.titleMedium)
                    val maxPct = res.featureImportance.maxOfOrNull { it.normalizedPct }?.coerceAtLeast(1.0) ?: 100.0
                    val posColor = MaterialTheme.colorScheme.primary
                    val negColor = MaterialTheme.colorScheme.tertiary
                    val track = MaterialTheme.colorScheme.surfaceVariant
                    res.featureImportance.forEach { fw ->
                        val frac = (fw.normalizedPct / maxPct).toFloat().coerceIn(0.04f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(fw.name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.1f), maxLines = 1)
                            Canvas(modifier = Modifier.weight(1.8f).height(11.dp)) {
                                drawRoundRect(track, size = size, cornerRadius = CornerRadius(6f, 6f))
                                drawRoundRect(
                                    color = if (fw.signedWeight >= 0) posColor else negColor,
                                    size = Size(size.width * frac, size.height),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                            Text(
                                "${"%.0f".format(fw.normalizedPct)}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(0.45f)
                            )
                        }
                    }
                }
            }

            // 5. K-Means Market Regime Clustering
            item(key = "ml_kmeans_regimes") {
                AgriCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(strings.pick("K-Means Market Regimes (k=3)", "K-Means మార్కెట్ దశలు"), style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(
                            text = "NOW: ${res.currentRegimeName.substringBefore(" ")}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    res.regimes.forEach { cl ->
                        Surface(
                            color = if (cl.isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${cl.name}${if (cl.isCurrent) " • Active Now" else ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Avg ₹${"%.0f".format(cl.avgPrice)}/q • Daily ${"%+.2f".format(Locale.US, cl.avgReturnPct)}% • ${"%.0f".format(cl.avgArrivals)} t/day",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("${"%.0f".format(cl.sharePct)}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(
                        "Trained strictly on the active series (${snapshot.latestPoint?.source ?: "Reference 5Y"}). Forecasts indicate statistical patterns, not guaranteed prices.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiModelForecastCanvas(res: MlDlStudioResult) {
    val obs = res.recentObserved
    val ens = res.leaderboard.firstOrNull { it.name.startsWith("Meta Ensemble") }?.nextForecast.orEmpty()
    val mlp = res.leaderboard.firstOrNull { it.name.startsWith("Stacked MLP") }?.nextForecast.orEmpty()
    val gru = res.leaderboard.firstOrNull { it.name.startsWith("GRU") }?.nextForecast.orEmpty()
    val gbm = res.leaderboard.firstOrNull { it.name.startsWith("Gradient Boosted") }?.nextForecast.orEmpty()

    val allVals = obs + ens + mlp + gru + gbm
    if (allVals.size < 2) return
    val minV = allVals.min() * 0.97
    val maxV = allVals.max() * 1.03
    val span = (maxV - minV).coerceAtLeast(1.0)
    val totalSteps = obs.size + res.horizonDays

    val obsColor = MaterialTheme.colorScheme.onSurface
    val ensColor = MaterialTheme.colorScheme.primary
    val mlpColor = MaterialTheme.colorScheme.secondary
    val gruColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            MlLegendDot(obsColor, "Observed")
            MlLegendDot(ensColor, "Ensemble")
            MlLegendDot(mlpColor, "MLP")
            MlLegendDot(gruColor, "GRU")
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(175.dp)) {
            val w = size.width
            val h = size.height
            val stepX = w / (totalSteps - 1).coerceAtLeast(1)
            fun yFor(v: Double) = h - ((v - minV) / span).toFloat() * (h - 14f) - 7f

            for (g in 0..3) {
                drawLine(gridColor, Offset(0f, g * h / 3f), Offset(w, g * h / 3f), 1f)
            }

            // Observed history
            val obsPath = Path()
            obs.forEachIndexed { i, v ->
                val x = i * stepX; val y = yFor(v)
                if (i == 0) obsPath.moveTo(x, y) else obsPath.lineTo(x, y)
            }
            drawPath(obsPath, obsColor, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))

            val startX = (obs.size - 1) * stepX
            val startY = yFor(obs.last())
            // Vertical split line
            drawLine(gridColor, Offset(startX, 0f), Offset(startX, h), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

            fun drawForecast(fc: List<Double>, color: Color, width: Float, dashed: Boolean) {
                if (fc.isEmpty()) return
                val p = Path().apply {
                    moveTo(startX, startY)
                    fc.forEachIndexed { idx, v -> lineTo((obs.size + idx) * stepX, yFor(v)) }
                }
                drawPath(
                    p, color,
                    style = Stroke(
                        width = width,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
                    )
                )
            }
            drawForecast(mlp, mlpColor, 3f, true)
            drawForecast(gru, gruColor, 3f, true)
            drawForecast(ens, ensColor, 4.8f, false)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Last 20D Observed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (ens.isNotEmpty()) {
                Text(
                    "Ensemble +${res.horizonDays}d: ₹${"%.0f".format(ens.last())}/q",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = ensColor
                )
            }
        }
    }
}

@Composable
private fun TrainingLossCanvas(mlpLoss: List<Double>, gruLoss: List<Double>) {
    val all = mlpLoss + gruLoss
    if (all.size < 2) return
    val maxL = all.max().coerceAtLeast(0.01)
    val mlpColor = MaterialTheme.colorScheme.primary
    val gruColor = MaterialTheme.colorScheme.secondary
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MlLegendDot(mlpColor, "MLP Adam (${"%.3f".format(Locale.US, mlpLoss.lastOrNull() ?: 0.0)})")
            MlLegendDot(gruColor, "GRU Cell (${"%.3f".format(Locale.US, gruLoss.lastOrNull() ?: 0.0)})")
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            val w = size.width; val h = size.height
            drawLine(grid, Offset(0f, h), Offset(w, h), 1.5f)
            drawLine(grid, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

            fun drawCurve(vals: List<Double>, color: Color) {
                if (vals.size < 2) return
                val sx = w / (vals.size - 1)
                val p = Path()
                vals.forEachIndexed { i, v ->
                    val y = h - ((v / maxL).toFloat().coerceIn(0f, 1f)) * (h - 10f) - 4f
                    if (i == 0) p.moveTo(i * sx, y) else p.lineTo(i * sx, y)
                }
                drawPath(p, color, style = Stroke(3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawCurve(mlpLoss, mlpColor)
            drawCurve(gruLoss, gruColor)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Epoch 1", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Lower MSE = Better Fit", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Epoch ${maxOf(mlpLoss.size, gruLoss.size)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MlLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
