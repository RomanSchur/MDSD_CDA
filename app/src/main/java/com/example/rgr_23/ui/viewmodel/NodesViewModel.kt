package com.example.rgr_23.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rgr_23.data.local.entity.CompensationNodeEntity
import com.example.rgr_23.data.repository.CompensationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NodesUiState(
    val nodes: List<CompensationNodeEntity> = emptyList(),
    val isSyncing: Boolean = false,
    val feedbackMessage: String? = null
)

class NodesViewModel(
    private val repository: CompensationRepository
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<NodesUiState> = combine(
        repository.observeNodes(),
        _isSyncing,
        _feedback
    ) { nodes, syncing, msg ->
        NodesUiState(nodes = nodes, isSyncing = syncing, feedbackMessage = msg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NodesUiState())

    init {
        viewModelScope.launch {
            repository.ensureSeedData()
        }
    }

    fun selectActiveNode(nodeId: String) {
        viewModelScope.launch {
            repository.selectActiveNode(nodeId)
            _feedback.value = "Активний вузол перемкнуто"
            repository.pollActiveNodeTelemetry()
        }
    }

    fun addNode(
        name: String,
        unitType: String,
        ratedKvarText: String,
        totalStepsText: String,
        nominalVoltageText: String
    ): Boolean {
        val ratedKvar = ratedKvarText.replace(",", ".").toDoubleOrNull()
        val totalSteps = totalStepsText.toIntOrNull()
        val nominalV = nominalVoltageText.replace(",", ".").toDoubleOrNull() ?: 400.0
        if (name.isBlank() || ratedKvar == null || ratedKvar <= 0.0 || totalSteps == null || totalSteps !in 1..24) {
            _feedback.value = "Перевірте коректність полів (назва, кВАр > 0, ступені 1..24)"
            return false
        }
        viewModelScope.launch {
            val result = repository.addNode(name, unitType, ratedKvar, totalSteps, nominalV)
            result.fold(
                onSuccess = { _feedback.value = "Додано об'єкт «${it.name}»" },
                onFailure = { _feedback.value = it.message ?: "Помилка додавання" }
            )
        }
        return true
    }

    fun deleteNode(nodeId: String) {
        viewModelScope.launch {
            val deleted = repository.deleteNodeIfInactive(nodeId)
            _feedback.value = if (deleted) {
                "Об'єкт та його історію видалено"
            } else {
                "Неможливо видалити активний об'єкт"
            }
        }
    }

    fun toggleQuickMode(node: CompensationNodeEntity) {
        val nextMode = if (node.mode == "AUTO") "STANDBY" else "AUTO"
        viewModelScope.launch {
            val result = repository.sendControlCommand(node.id, mode = nextMode)
            result.fold(
                onSuccess = {
                    _feedback.value = "${node.name}: режим «${CompensationRepository.modeToUa(nextMode)}»"
                },
                onFailure = {
                    _feedback.value = "Сервер недоступний для перемикання режиму"
                }
            )
        }
    }

    fun syncWithServer() {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncNodesFromServer()
            result.fold(
                onSuccess = { count -> _feedback.value = "Синхронізовано вузлів із сервера: $count" },
                onFailure = { _feedback.value = "Помилка синхронізації: перевірте сервер" }
            )
            _isSyncing.value = false
        }
    }
}
