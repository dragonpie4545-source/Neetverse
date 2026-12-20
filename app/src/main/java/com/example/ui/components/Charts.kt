package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun CircularProgressGauge(
    progress: Float, // 0f..1f
    centerText: String,
    subtitle: String,
    sizeDp: Dp = 116.dp,
    strokeWidth: Dp = 10.dp,
    modifier: Modifier = Modifier,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "gaugeProgress",
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Box(modifier = modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(primary, secondary, primary)),
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerText,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

data class BarChartPoint(
    val label: String,
    val value: Float,
    val color: Color,
    val valueText: String = "",
)

@Composable
fun InteractiveBarChart(
    points: List<BarChartPoint>,
    height: Dp = 150.dp,
    modifier: Modifier = Modifier,
) {
    val maxVal = (points.maxOfOrNull { it.value } ?: 1f).coerceAtLeast(1f)
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val valueColor = MaterialTheme.colorScheme.onSurface

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            if (points.isEmpty()) return@Canvas
            val count = points.size
            val slotW = size.width / count
            val barW = (slotW * 0.54f).coerceAtMost(44.dp.toPx())
            val baseline = size.height - 6.dp.toPx()
            val usableH = (size.height - 20.dp.toPx()).coerceAtLeast(12f)

            drawLine(
                color = trackColor,
                start = Offset(0f, baseline),
                end = Offset(size.width, baseline),
                strokeWidth = 2f,
            )

            points.forEachIndexed { idx, pt ->
                val ratio = (pt.value / maxVal).coerceIn(0f, 1f)
                val barH = (usableH * ratio).coerceAtLeast(if (pt.value > 0f) 6f else 2f)
                val left = idx * slotW + (slotW - barW) / 2f
                val top = baseline - barH

                drawRoundRect(
                    color = trackColor.copy(alpha = 0.35f),
                    topLeft = Offset(left, baseline - usableH),
                    size = Size(barW, usableH),
                    cornerRadius = CornerRadius(10f, 10f),
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(pt.color, pt.color.copy(alpha = 0.65f))),
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(10f, 10f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            points.forEach { pt ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (pt.valueText.isNotEmpty()) {
                        Text(
                            text = pt.valueText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = valueColor,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun ScoreTrendLineChart(
    scores: List<Pair<String, Float>>, // (label, percentage 0..100)
    height: Dp = 150.dp,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val padX = 14.dp.toPx()
            val padY = 14.dp.toPx()
            val drawW = (size.width - padX * 2).coerceAtLeast(1f)
            val drawH = (size.height - padY * 2).coerceAtLeast(1f)

            for (step in 0..3) {
                val y = padY + drawH * (step / 3f)
                drawLine(gridColor, Offset(padX, y), Offset(size.width - padX, y), strokeWidth = 1.5f)
            }
            if (scores.isEmpty()) return@Canvas

            val coords = scores.mapIndexed { idx, pair ->
                val x = if (scores.size == 1) size.width / 2f else padX + drawW * (idx.toFloat() / (scores.size - 1))
                val y = padY + drawH * (1f - (pair.second / 100f).coerceIn(0f, 1f))
                Offset(x, y)
            }

            if (coords.size > 1) {
                val path = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) lineTo(coords[i].x, coords[i].y)
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(listOf(lineColor, secondaryColor)),
                    style = Stroke(width = 6f, cap = StrokeCap.Round),
                )
            }

            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 10f, center = pt)
                drawCircle(color = Color.White, radius = 4f, center = pt)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            scores.forEach { (lbl, pct) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${pct.toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = labelColor, maxLines = 1)
                }
            }
        }
    }
}
