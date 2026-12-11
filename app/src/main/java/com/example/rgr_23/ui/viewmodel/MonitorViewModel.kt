package com.example.rgr_23.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rgr_23.data.local.entity.CompensationNodeEntity
import com.example.rgr_23.data.local.entity.CompensationReadingEntity
import com.example.rgr_23.data.repository.CompensationRepository
import com.example.rgr_23.domain.NetworkStatus
import com.example.rgr_23.domain.ReactivePowerCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MonitorUiState(
    val activeNode: CompensationNodeEntity? = null,
    val latestReading: CompensationReadingEntity? = null,
    val networkStatus: NetworkStatus = NetworkStatus.OPTIMAL,
    val isOnline: Boolean = false,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val minCosPhiThreshold: Double = 0.92
)

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorViewModel(
    private val repository: CompensationRepository,
    startPolling: Boolean = true
) : ViewModel() {

    private val _isOnline = MutableStateFlow(false)
    private val _isBusy = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)

    private val activeNodeFlow = repository.observeActiveNode()
    private val latestReadingFlow = activeNodeFlow.flatMapLatest { node ->
        if (node == null) flowOf(null) else repository.observeLatestReading(node.id)
    }

    val uiState: StateFlow<MonitorUiState> = combine(
        activeNodeFlow,
        latestReadingFlow,
        _isOnline,
        _isBusy,
        _statusMessage,
        repository.settingsProvider.settings
    ) { values ->
        val node = values[0] as CompensationNodeEntity?
        val reading = values[1] as CompensationReadingEntity?
        val online = values[2] as Boolean
        val busy = values[3] as Boolean
        val msg = values[4] as String?
        val settings = values[5] as com.example.rgr_23.data.local.AppSettings

        val status = if (reading != null) {
            ReactivePowerCalculator.evaluateNetworkStatus(
                powerFactor = reading.powerFactor,
                netReactiveKvar = reading.netReactiveKvar,
                lineVoltageV = reading.lineVoltageV,
                thdVoltagePct = reading.thdVoltagePct,
                minThresholdCosPhi = settings.minPowerFactorThreshold
            )
        } else {
            NetworkStatus.OPTIMAL
        }

        MonitorUiState(
            activeNode = node,
            latestReading = reading,
            networkStatus = status,
            isOnline = online,
            isBusy = busy,
            statusMessage = msg,
            minCosPhiThreshold = settings.minPowerFactorThreshold
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonitorUiState())

    init {
        viewModelScope.launch {
            repository.ensureSeedData()
            if (startPolling) {
                pollTelemetryOnce()
                while (isActive) {
                    val intervalSec = repository.settingsProvider.settings.value.pollIntervalSeconds
                    delay(intervalSec * 1_000L)
                    pollTelemetryOnce()
                }
            }
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            pollTelemetryOnce()
        }
    }

    private suspend fun pollTelemetryOnce() {
        val result = repository.pollActiveNodeTelemetry()
        result.fold(
            onSuccess = {
                _isOnline.value = true
                _statusMessage.value = null
            },
            onFailure = {
                _isOnline.value = false
                _statusMessage.value = "Офлайн-кеш Room (сервер недоступний)"
            }
        )
    }

    fun setMode(mode: String) {
        val node = uiState.value.activeNode ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.sendControlCommand(node.id, mode = mode)
            result.fold(
                onSuccess = {
                    _isOnline.value = true
                    _statusMessage.value = "Режим «${CompensationRepository.modeToUa(mode)}» застосовано"
                },
                onFailure = {
                    _isOnline.value = false
                    _statusMessage.value = "Не вдалося надіслати команду на сервер"
                }
            )
            _isBusy.value = false
        }
    }

    fun adjustManualSteps(delta: Int) {
        val node = uiState.value.activeNode ?: return
        val currentSteps = uiState.value.latestReading?.activeSteps ?: 0
        val targetSteps = (currentSteps + delta).coerceIn(0, node.totalSteps)
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.sendControlCommand(
                nodeId = node.id,
                mode = "MANUAL",
                manualSteps = targetSteps
            )
            result.fold(
                onSuccess = {
                    _isOnline.value = true
                    _statusMessage.value = "Ручний режим: увімкнено $targetSteps/${node.totalSteps} ступенів"
                },
                onFailure = {
                    _isOnline.value = false
                    _statusMessage.value = "Помилка зв'язку при зміні ступенів"
                }
            )
            _isBusy.value = false
        }
    }
}
