package com.example.rgr_23.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.rgr_23.data.local.entity.CompensationReadingEntity
import com.example.rgr_23.ui.theme.StatusCriticalRed
import java.util.Locale

/**
 * Лінійний графік тренду cos φ на Canvas:
 * координатна сітка, пунктирна лінія норми, градієнтна заливка та статистика (мін / сер / макс).
 */
@Composable
fun ReactiveTrendChart(
    readings: List<CompensationReadingEntity>,
    thresholdCosPhi: Double,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        if (readings.isEmpty()) {
            Text(
                text = "Недостатньо даних для побудови тренду",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
            return
        }

        val values = readings.map { it.powerFactor }
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = values.maxOrNull() ?: 1.0
        val avgVal = values.average()

        val yMin = 0.65
        val yMax = 1.00

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .padding(top = 8.dp, bottom = 8.dp)
        ) {
            val leftPad = 12.dp.toPx()
            val rightPad = 12.dp.toPx()
            val topPad = 10.dp.toPx()
            val bottomPad = 12.dp.toPx()
            val chartW = size.width - leftPad - rightPad
            val chartH = size.height - topPad - bottomPad

            fun yFor(v: Double): Float {
                val norm = ((v - yMin) / (yMax - yMin)).coerceIn(0.0, 1.0)
                return topPad + chartH * (1f - norm.toFloat())
            }

            // Горизонтальна сітка (4 лінії)
            for (i in 0..3) {
                val y = topPad + chartH * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(leftPad + chartW, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Пунктирна лінія норми (поріг cos φ)
            val thresholdY = yFor(thresholdCosPhi)
            drawLine(
                color = StatusCriticalRed.copy(alpha = 0.85f),
                start = Offset(leftPad, thresholdY),
                end = Offset(leftPad + chartW, thresholdY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )

            // Точки тренду
            val stepX = if (values.size > 1) chartW / (values.size - 1) else 0f
            val points = values.mapIndexed { idx, v ->
                Offset(
                    x = if (values.size > 1) leftPad + idx * stepX else leftPad + chartW / 2f,
                    y = yFor(v)
                )
            }

            // Градієнтна заливка під кривою
            if (points.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(points.first().x, topPad + chartH)
                    points.forEach { lineTo(it.x, it.y) }
                    lineTo(points.last().x, topPad + chartH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                        startY = topPad,
                        endY = topPad + chartH
                    )
                )

                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Маркери точок
            points.forEach { pt ->
                drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = pt)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatChip(label = "Мін", value = String.format(Locale.US, "%.3f", minVal))
            StatChip(label = "Середнє", value = String.format(Locale.US, "%.3f", avgVal))
            StatChip(label = "Макс", value = String.format(Locale.US, "%.3f", maxVal))
            StatChip(label = "Норма", value = "≥ ${String.format(Locale.US, "%.2f", thresholdCosPhi)}")
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
