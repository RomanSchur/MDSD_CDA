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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.rgr_23.data.repository.CompensationRepository
import com.example.rgr_23.ui.components.PowerFactorGauge
import com.example.rgr_23.ui.theme.StatusOptimalGreen
import com.example.rgr_23.ui.theme.StatusWarningAmber
import com.example.rgr_23.ui.viewmodel.MonitorViewModel
import java.util.Locale

@Composable
fun MonitorScreen(
    viewModel: MonitorViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val reading = state.latestReading
    val node = state.activeNode

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_monitor"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Заголовок активного вузла та індикатор зв'язку
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node?.name ?: "Завантаження вузла...",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = node?.let { "${it.unitType} • ${it.ratedKvar.toInt()} кВАр • ${it.totalSteps} ст." } ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { viewModel.refreshNow() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Оновити")
            }
        }

        // Бейджі стану зв'язку та поточного режиму
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { viewModel.refreshNow() },
                label = { Text(if (state.isOnline) "Онлайн API" else "Офлайн-кеш Room") },
                leadingIcon = {
                    Icon(
                        imageVector = if (state.isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = if (state.isOnline) StatusOptimalGreen else StatusWarningAmber
                    )
                }
            )
            AssistChip(
                onClick = {},
                label = {
                    val modeLabel = CompensationRepository.modeToUa(reading?.mode ?: node?.mode ?: "AUTO")
                    Text("Режим: $modeLabel")
                }
            )
        }

        // Головна картка з Canvas-індикатором cos φ
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PowerFactorGauge(
                    powerFactor = reading?.powerFactor ?: 0.95,
                    tanPhi = reading?.tanPhi ?: 0.32,
                    status = state.networkStatus
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Увімкнено ступенів УКРМ: ${reading?.activeSteps ?: 0} із ${node?.totalSteps ?: 12}",
                    style = MaterialTheme.typography.titleMedium
                )
                state.statusMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Сітка оперативних електричних параметрів (2x3)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                title = "Активна P",
                value = reading?.let { "${String.format(Locale.US, "%.1f", it.activePowerKw)} кВт" } ?: "—",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                title = "Реактивна Qнав",
                value = reading?.let { "${String.format(Locale.US, "%.1f", it.reactivePowerKvar)} кВАр" } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                title = "Компенсація Qc",
                value = reading?.let { "${String.format(Locale.US, "%.1f", it.compensatedKvar)} кВАр" } ?: "—",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                title = "Залишкова Qнетто",
                value = reading?.let { "${String.format(Locale.US, "%.1f", it.netReactiveKvar)} кВАр" } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                title = "Напруга / Струм",
                value = reading?.let {
                    "${String.format(Locale.US, "%.1f", it.lineVoltageV)} В / ${String.format(Locale.US, "%.0f", it.lineCurrentA)} А"
                } ?: "—",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                title = "Гармоніки THD_U",
                value = reading?.let { "${String.format(Locale.US, "%.2f", it.thdVoltagePct)} %" } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }

        // Панель дистанційного керування УКРМ (POST /control)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Дистанційне керування УКРМ",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.setMode("AUTO") },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Авто") }
                    FilledTonalButton(
                        onClick = { viewModel.setMode("BOOST") },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Форсаж") }
                    OutlinedButton(
                        onClick = { viewModel.setMode("STANDBY") },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Резерв") }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ручне перемикання ступенів:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(
                            onClick = { viewModel.adjustManualSteps(-1) },
                            enabled = !state.isBusy
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Зменшити ступінь")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { viewModel.adjustManualSteps(+1) },
                            enabled = !state.isBusy
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Додати ступінь")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
