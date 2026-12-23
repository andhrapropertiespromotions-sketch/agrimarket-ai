package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ApDistrict
import com.example.data.DataSourceType
import com.example.data.TargetState
import kotlin.math.hypot

data class DistrictMapNode(
    val district: ApDistrict,
    val modalPrice: Double,
    val sourceType: DataSourceType,
    val arrivalsAvailable: Boolean,
    val arrivalsTonnes: Double
)

@Composable
fun MarketMapCard(
    nodes: List<DistrictMapNode>,
    selectedDistrictName: String,
    cropName: String,
    onSelectDistrict: (ApDistrict) -> Unit,
    modifier: Modifier = Modifier
) {
    if (nodes.isEmpty()) return

    val minLat = 12.8
    val maxLat = 20.1
    val minLon = 77.1
    val maxLon = 84.4

    val prices = remember(nodes) { nodes.map { it.modalPrice }.filter { it > 0.0 } }
    val pMin = prices.minOrNull() ?: 0.0
    val pMax = prices.maxOrNull() ?: 1.0
    val pSpan = (pMax - pMin).coerceAtLeast(1.0)

    val selectedNode = nodes.firstOrNull { it.district.name == selectedDistrictName } ?: nodes.first()

    val apColor = MaterialTheme.colorScheme.primary
    val tgColor = MaterialTheme.colorScheme.tertiary
    val highColor = MaterialTheme.colorScheme.secondary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("market_geo_map_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = "Geographic market map",
                    tint = apColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "AP & Telangana Mandi Map — $cropName",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap any district pin (22 districts • 49 mandis) using real latitude/longitude.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .background(surfaceLow, RoundedCornerShape(12.dp))
                    .pointerInput(nodes) {
                        detectTapGestures { tap ->
                            val pad = 28f
                            val w = (size.width - pad * 2f).coerceAtLeast(1f)
                            val h = (size.height - pad * 2f).coerceAtLeast(1f)
                            val nearest = nodes.minByOrNull { node ->
                                val nx = pad + (((node.district.longitude - minLon) / (maxLon - minLon)) * w).toFloat()
                                val ny = pad + (((maxLat - node.district.latitude) / (maxLat - minLat)) * h).toFloat()
                                hypot(tap.x - nx, tap.y - ny)
                            }
                            if (nearest != null) {
                                val nx = pad + (((nearest.district.longitude - minLon) / (maxLon - minLon)) * w).toFloat()
                                val ny = pad + (((maxLat - nearest.district.latitude) / (maxLat - minLat)) * h).toFloat()
                                if (hypot(tap.x - nx, tap.y - ny) <= 56f) {
                                    onSelectDistrict(nearest.district)
                                }
                            }
                        }
                    }
                    .testTag("market_geo_map_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pad = 28f
                    val w = (size.width - pad * 2f).coerceAtLeast(1f)
                    val h = (size.height - pad * 2f).coerceAtLeast(1f)

                    // Subtle lat/lon graticule lines
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    for (i in 1..3) {
                        val gy = pad + h * (i / 4f)
                        val gx = pad + w * (i / 4f)
                        drawLine(outlineColor, Offset(pad, gy), Offset(size.width - pad, gy), strokeWidth = 1f, pathEffect = dash)
                        drawLine(outlineColor, Offset(gx, pad), Offset(gx, size.height - pad), strokeWidth = 1f, pathEffect = dash)
                    }

                    // Draw links inside each state so cluster geography reads clearly
                    fun pt(node: DistrictMapNode): Offset {
                        val x = pad + (((node.district.longitude - minLon) / (maxLon - minLon)) * w).toFloat()
                        val y = pad + (((maxLat - node.district.latitude) / (maxLat - minLat)) * h).toFloat()
                        return Offset(x, y)
                    }

                    // Render each verified district pin
                    nodes.forEach { node ->
                        val center = pt(node)
                        val isSelected = node.district.name == selectedDistrictName
                        val ratio = ((node.modalPrice - pMin) / pSpan).coerceIn(0.0, 1.0)
                        val basePinColor = when {
                            ratio >= 0.72 -> highColor
                            node.district.state == TargetState.TELANGANA -> tgColor
                            else -> apColor
                        }
                        val radius = if (isSelected) 16f else (8f + (ratio * 5f).toFloat())

                        if (isSelected) {
                            drawCircle(
                                color = basePinColor.copy(alpha = 0.25f),
                                radius = 26f,
                                center = center
                            )
                        }
                        drawCircle(
                            color = basePinColor,
                            radius = radius,
                            center = center
                        )
                        // White ring if official API/CSV observation backs this pin
                        if (node.sourceType.isOfficial) {
                            drawCircle(
                                color = Color.White,
                                radius = radius + 2.5f,
                                center = center,
                                style = Stroke(width = 2.5f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(apColor, "AP")
                LegendDot(tgColor, "TG")
                LegendDot(highColor, "Top Price")
                Text(
                    text = "Ring = Official feed",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))

            // Selected district detail banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedNode.district.name} (${selectedNode.district.state.shortCode})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "₹${"%.0f".format(selectedNode.modalPrice)}/q",
                            style = MaterialTheme.typography.titleSmall,
                            color = apColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    val arrText = if (selectedNode.arrivalsAvailable) {
                        "${"%.0f".format(selectedNode.arrivalsTonnes)} t"
                    } else {
                        "Arrival data unavailable"
                    }
                    Text(
                        text = "${selectedNode.district.mandis.size} mandi(s) • $arrText • Source: ${selectedNode.sourceType.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Coords: ${"%.4f".format(selectedNode.district.latitude)}°N, ${"%.4f".format(selectedNode.district.longitude)}°E",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
