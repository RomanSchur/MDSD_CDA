package com.example.rgr_23.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rgr_23.domain.NetworkStatus
import com.example.rgr_23.ui.theme.StatusCapacitivePurple
import com.example.rgr_23.ui.theme.StatusCriticalRed
import com.example.rgr_23.ui.theme.StatusOptimalGreen
import com.example.rgr_23.ui.theme.StatusWarningAmber
import java.util.Locale

/**
 * Анімований векторний індикатор коефіцієнта потужності cos φ на Canvas.
 * Шкала відображає діапазон 0.50..1.00 із колірним кодуванням стану мережі.
 */
@Composable
fun PowerFactorGauge(
    powerFactor: Double,
    tanPhi: Double,
    status: NetworkStatus,
    modifier: Modifier = Modifier
) {
    val normalized = ((powerFactor - 0.50) / 0.50).toFloat().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = normalized,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "cosPhiSweep"
    )

    val arcColor = when (status) {
        NetworkStatus.OPTIMAL -> StatusOptimalGreen
        NetworkStatus.WARNING -> StatusWarningAmber
        NetworkStatus.CRITICAL -> StatusCriticalRed
        NetworkStatus.OVERCOMPENSATED -> StatusCapacitivePurple
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val statusText = when (status) {
        NetworkStatus.OPTIMAL -> "Норма (ДСТУ)"
        NetworkStatus.WARNING -> "Попередження"
        NetworkStatus.CRITICAL -> "Критично"
        NetworkStatus.OVERCOMPENSATED -> "Перекомпенсація"
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(196.dp)
    ) {
        Canvas(modifier = Modifier.size(196.dp)) {
            val strokeWidth = 18.dp.toPx()
            val inset = strokeWidth / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Фонова дуга
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Активна дуга cos φ
            drawArc(
                color = arcColor,
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "cos φ",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = String.format(Locale.US, "%.3f", powerFactor),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = arcColor
            )
            Text(
                text = "tg φ = ${String.format(Locale.US, "%.2f", tanPhi)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = arcColor
            )
        }
    }
}
