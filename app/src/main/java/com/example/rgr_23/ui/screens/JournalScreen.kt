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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.rgr_23.data.local.entity.CompensationEventEntity
import com.example.rgr_23.ui.theme.StatusCriticalRed
import com.example.rgr_23.ui.theme.StatusOptimalGreen
import com.example.rgr_23.ui.theme.StatusWarningAmber
import com.example.rgr_23.ui.viewmodel.JournalViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JournalScreen(
    viewModel: JournalViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var urlText by remember(state.settings.serverUrl) { mutableStateOf(state.settings.serverUrl) }
    var minCosText by remember(state.settings.minPowerFactorThreshold) {
        mutableStateOf(String.format(Locale.US, "%.2f", state.settings.minPowerFactorThreshold))
    }
    var pollText by remember(state.settings.pollIntervalSeconds) {
        mutableStateOf(state.settings.pollIntervalSeconds.toString())
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("screen_journal"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Журнал подій та налаштування",
            style = MaterialTheme.typography.titleLarge
        )

        // Банер підтвердження експорту CSV
        state.exportBannerMessage?.let { banner ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("csv_export_banner"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.dismissBanner() }) {
                        Text("ОК")
                    }
                }
            }
        }

        // Налаштування + Експорт CSV
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Параметри системи",
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    label = { Text("URL REST API сервера") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minCosText,
                        onValueChange = { minCosText = it },
                        label = { Text("Поріг cos φ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pollText,
                        onValueChange = { pollText = it },
                        label = { Text("Опитування, с") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Темна тема інтерфейсу", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.settings.darkTheme,
                        onCheckedChange = { viewModel.setDarkTheme(it) },
                        modifier = Modifier.testTag("switch_dark_theme")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.updateServerUrl(urlText)
                            minCosText.replace(",", ".").toDoubleOrNull()?.let { viewModel.updateMinCosPhi(it) }
                            pollText.toIntOrNull()?.let { viewModel.updatePollInterval(it) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Зберегти")
                    }
                    Button(
                        onClick = {
                            val dir = context.getExternalFilesDir(null) ?: File(context.filesDir, "exports")
                            viewModel.exportCsv(dir)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_export_csv")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Експорт CSV")
                    }
                }
            }
        }

        // Фільтри журналу тривог
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !state.onlyCritical,
                    onClick = { viewModel.setOnlyCritical(false) },
                    label = { Text("Усі події") }
                )
                FilterChip(
                    selected = state.onlyCritical,
                    onClick = { viewModel.setOnlyCritical(true) },
                    label = { Text("Лише критичні") }
                )
            }
            TextButton(onClick = { viewModel.acknowledgeAll() }) {
                Text("Підтвердити всі")
            }
        }

        if (state.events.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = "Подій за обраним фільтром поки немає",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.events.forEach { event ->
                    EventItemCard(
                        event = event,
                        onAcknowledge = { viewModel.acknowledgeEvent(event.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EventItemCard(
    event: CompensationEventEntity,
    onAcknowledge: () -> Unit
) {
    val badgeColor = when (event.severity) {
        "CRITICAL" -> StatusCriticalRed
        "WARNING" -> StatusWarningAmber
        else -> StatusOptimalGreen
    }
    val timeStr = remember(event.timestamp) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(event.timestamp))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (event.acknowledged) Icons.Default.Check else Icons.Default.Warning,
                contentDescription = null,
                tint = if (event.acknowledged) StatusOptimalGreen else badgeColor
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${event.severity} • $timeStr",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = event.message,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (!event.acknowledged) {
                TextButton(onClick = onAcknowledge) {
                    Text("Квит.")
                }
            }
        }
    }
}
