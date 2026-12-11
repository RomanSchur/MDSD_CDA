package com.example.rgr_23.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rgr_23.data.local.entity.CompensationNodeEntity
import com.example.rgr_23.data.local.entity.CompensationReadingEntity
import com.example.rgr_23.data.remote.dto.ForecastPointDto
import com.example.rgr_23.data.repository.CompensationRepository
import com.example.rgr_23.domain.CompensationCalcInput
import com.example.rgr_23.domain.CompensationCalcResult
import com.example.rgr_23.domain.ReactivePowerCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AnalyticsUiState(
    val activeNode: CompensationNodeEntity? = null,
    val history: List<CompensationReadingEntity> = emptyList(),
    val forecast: List<ForecastPointDto> = emptyList(),
    val isForecastLoading: Boolean = false,
    val forecastError: String? = null,
    val calcResult: CompensationCalcResult? = null,
    val calcError: String? = null,
    val minCosPhiThreshold: Double = 0.92
)

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(
    private val repository: CompensationRepository
) : ViewModel() {

    private val _forecast = MutableStateFlow<List<ForecastPointDto>>(emptyList())
    private val _isForecastLoading = MutableStateFlow(false)
    private val _forecastError = MutableStateFlow<String?>(null)
    private val _calcResult = MutableStateFlow<CompensationCalcResult?>(null)
    private val _calcError = MutableStateFlow<String?>(null)

    private val activeNodeFlow = repository.observeActiveNode()
    private val historyFlow = activeNodeFlow.flatMapLatest { node ->
        if (node == null) flowOf(emptyList()) else repository.observeRecentReadings(node.id, limit = 24)
    }

    val uiState: StateFlow<AnalyticsUiState> = combine(
        activeNodeFlow,
        historyFlow,
        _forecast,
        _isForecastLoading,
        _forecastError,
        _calcResult,
        _calcError,
        repository.settingsProvider.settings
    ) { values ->
        val node = values[0] as CompensationNodeEntity?
        @Suppress("UNCHECKED_CAST")
        val hist = (values[1] as List<CompensationReadingEntity>).reversed()
        @Suppress("UNCHECKED_CAST")
        val fc = values[2] as List<ForecastPointDto>
        val loading = values[3] as Boolean
        val fcErr = values[4] as String?
        val calcRes = values[5] as CompensationCalcResult?
        val calcErr = values[6] as String?
        val settings = values[7] as com.example.rgr_23.data.local.AppSettings

        AnalyticsUiState(
            activeNode = node,
            history = hist,
            forecast = fc,
            isForecastLoading = loading,
            forecastError = fcErr,
            calcResult = calcRes,
            calcError = calcErr,
            minCosPhiThreshold = settings.minPowerFactorThreshold
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

    init {
        viewModelScope.launch {
            activeNodeFlow.collect { node ->
                if (node != null) {
                    loadForecast(node.id)
                }
            }
        }
    }

    fun loadForecast(nodeId: String? = uiState.value.activeNode?.id) {
        val id = nodeId ?: return
        viewModelScope.launch {
            _isForecastLoading.value = true
            _forecastError.value = null
            repository.fetchForecast(id).fold(
                onSuccess = { _forecast.value = it },
                onFailure = { _forecastError.value = "Прогноз недоступний (офлайн)" }
            )
            _isForecastLoading.value = false
        }
    }

    fun calculateCompensation(
        powerKwText: String,
        initialCosText: String,
        targetCosText: String,
        voltageVText: String,
        stepKvarText: String,
        resistanceOhmText: String
    ) {
        val p = powerKwText.replace(",", ".").toDoubleOrNull()
        val cos1 = initialCosText.replace(",", ".").toDoubleOrNull()
        val cos2 = targetCosText.replace(",", ".").toDoubleOrNull()
        val u = voltageVText.replace(",", ".").toDoubleOrNull()
        val step = stepKvarText.replace(",", ".").toDoubleOrNull()
        val r = resistanceOhmText.replace(",", ".").toDoubleOrNull()

        if (p == null || cos1 == null || cos2 == null || u == null || step == null || r == null) {
            _calcError.value = "Введіть коректні числові значення в усі поля"
            _calcResult.value = null
            return
        }

        val result = ReactivePowerCalculator.calculate(
            CompensationCalcInput(
                activePowerKw = p,
                initialCosPhi = cos1,
                targetCosPhi = cos2,
                lineVoltageV = u,
                stepPowerKvar = step,
                lineResistanceOhm = r
            )
        )
        result.fold(
            onSuccess = {
                _calcResult.value = it
                _calcError.value = null
            },
            onFailure = {
                _calcResult.value = null
                _calcError.value = it.message ?: "Помилка розрахунку"
            }
        )
    }
}
