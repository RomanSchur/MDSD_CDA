package com.example.rgr_23.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.rgr_23.data.local.entity.CompensationNodeEntity
import com.example.rgr_23.data.repository.CompensationRepository
import com.example.rgr_23.ui.viewmodel.NodesViewModel

@Composable
fun NodesScreen(
    viewModel: NodesViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.testTag("screen_nodes"),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("fab_add_node")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Додати вузол УКРМ")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Вузли компенсації (Room)",
                    style = MaterialTheme.typography.titleLarge
                )
                FilledTonalButton(
                    onClick = { viewModel.syncWithServer() },
                    enabled = !state.isSyncing
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null)
                    Spacer(modifier = Modifier.padding(2.dp))
                    Text("Синхр.")
                }
            }

            state.feedbackMessage?.let { msg ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.nodes, key = { it.id }) { node ->
                    NodeCard(
                        node = node,
                        onSelectActive = { viewModel.selectActiveNode(node.id) },
                        onToggleMode = { viewModel.toggleQuickMode(node) },
                        onDelete = { viewModel.deleteNode(node.id) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddNodeDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, unitType, kvar, steps, voltage ->
                val ok = viewModel.addNode(name, unitType, kvar, steps, voltage)
                if (ok) showAddDialog = false
            }
        )
    }
}

@Composable
private fun NodeCard(
    node: CompensationNodeEntity,
    onSelectActive: () -> Unit,
    onToggleMode: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (node.isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${node.unitType} • ${node.ratedKvar.toInt()} кВАр • ${node.totalSteps} ст. • ${node.nominalVoltageV.toInt()} В",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (node.isActive) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Активний",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = onToggleMode,
                    label = { Text("Режим: ${CompensationRepository.modeToUa(node.mode)}") },
                    leadingIcon = { Icon(Icons.Default.PowerSettingsNew, contentDescription = null) }
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!node.isActive) {
                        TextButton(onClick = onSelectActive) {
                            Text("Обрати")
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Видалити",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Text(
                            text = "Активний",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddNodeDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var unitType by remember { mutableStateOf("АУКРМ-0.4-250") }
    var kvar by remember { mutableStateOf("250") }
    var steps by remember { mutableStateOf("10") }
    var voltage by remember { mutableStateOf("400") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новий вузол КРП") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Назва підстанції / цеху") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = unitType,
                    onValueChange = { unitType = it },
                    label = { Text("Тип УКРМ / ФКУ") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = kvar,
                    onValueChange = { kvar = it },
                    label = { Text("Номінальна потужність, кВАр") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = steps,
                    onValueChange = { steps = it },
                    label = { Text("Кількість ступенів (1..24)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = voltage,
                    onValueChange = { voltage = it },
                    label = { Text("Номінальна напруга, В") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, unitType, kvar, steps, voltage) }) {
                Text("Зберегти")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Скасувати")
            }
        }
    )
}
