package com.example.rgr_23.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.rgr_23.data.remote.dto.ForecastPointDto
import com.example.rgr_23.ui.components.ReactiveTrendChart
import com.example.rgr_23.ui.theme.StatusCriticalRed
import com.example.rgr_23.ui.theme.StatusOptimalGreen
import com.example.rgr_23.ui.theme.StatusWarningAmber
import com.example.rgr_23.ui.viewmodel.AnalyticsViewModel
import java.util.Locale

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()

    var powerKw by remember { mutableStateOf("240") }
    var initialCos by remember { mutableStateOf("0.78") }
    var targetCos by remember { mutableStateOf("0.96") }
    var voltageV by remember { mutableStateOf("400") }
    var stepKvar by remember { mutableStateOf("25") }
    var resistanceOhm by remember { mutableStateOf("0.08") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_analytics"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Аналітика та розрахунок КРП",
            style = MaterialTheme.typography.titleLarge
        )

        // 1. Лінійний графік тренду cos φ на Canvas
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Тренд cos φ — ${state.activeNode?.name ?: "Активний вузол"}",
                    style = MaterialTheme.typography.titleMedium
                )
                ReactiveTrendChart(
                    readings = state.history,
                    thresholdCosPhi = state.minCosPhiThreshold
                )
            }
        }

        // 2. Горизонтальна стрічка прогнозу на 6 годин (LazyRow)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Прогноз навантаження (6 год)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    IconButton(onClick = { viewModel.loadForecast() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Оновити прогноз")
                    }
                }

                if (state.forecast.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.forecast) { pt ->
                            ForecastCard(pt)
                        }
                    }
                } else {
                    Text(
                        text = state.forecastError ?: "Завантаження прогнозу з REST API...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Інженерний калькулятор потужності УКРМ
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Інженерний калькулятор УКРМ (ДСТУ EN 50160)",
                    style = MaterialTheme.typography.titleMedium
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = powerKw,
                        onValueChange = { powerKw = it },
                        label = { Text("P, кВт") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = voltageV,
                        onValueChange = { voltageV = it },
                        label = { Text("U, В") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = initialCos,
                        onValueChange = { initialCos = it },
                        label = { Text("cos φ₁ (поч.)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetCos,
                        onValueChange = { targetCos = it },
                        label = { Text("cos φ₂ (ціль)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stepKvar,
                        onValueChange = { stepKvar = it },
                        label = { Text("Ступінь, кВАр") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = resistanceOhm,
                        onValueChange = { resistanceOhm = it },
                        label = { Text("Опір R, Ом") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        viewModel.calculateCompensation(
                            powerKw, initialCos, targetCos, voltageV, stepKvar, resistanceOhm
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_calculate")
                ) {
                    Icon(Icons.Default.Calculate, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Розрахувати компенсацію")
                }

                state.calcError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                state.calcResult?.let { res ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Необхідна потужність Qc: ${String.format(Locale.US, "%.1f", res.requiredKvar)} кВАр",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Рекомендовано: ${res.recommendedSteps} ступенів (${String.format(Locale.US, "%.0f", res.installedKvar)} кВАр)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Струм лінії: ${String.format(Locale.US, "%.1f", res.currentBeforeA)} А → ${String.format(Locale.US, "%.1f", res.currentAfterA)} А (−${String.format(Locale.US, "%.1f", res.currentReductionPct)}%)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Економія втрат ΔP: ${String.format(Locale.US, "%.2f", res.powerLossSavingKw)} кВт",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusOptimalGreen
                            )
                            res.complianceNotes.forEach { note ->
                                Text(
                                    text = "• $note",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (res.isDstuCompliant) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        StatusCriticalRed
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastCard(point: ForecastPointDto) {
    val riskColor = when (point.riskLevel.uppercase()) {
        "HIGH" -> StatusCriticalRed
        "MEDIUM" -> StatusWarningAmber
        else -> StatusOptimalGreen
    }
    val riskUa = when (point.riskLevel.uppercase()) {
        "HIGH" -> "Високий"
        "MEDIUM" -> "Середній"
        else -> "Норма"
    }
    Card(
        modifier = Modifier.width(126.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = point.hourLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Q: ${String.format(Locale.US, "%.0f", point.predictedLoadKvar)} кВАр",
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                text = "Ступені: ${point.recommendedSteps}",
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                text = "cos φ: ${String.format(Locale.US, "%.2f", point.expectedPowerFactor)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = riskUa,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = riskColor
            )
        }
    }
}
