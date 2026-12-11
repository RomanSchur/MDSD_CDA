package com.example.rgr_23.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rgr_23.data.local.AppSettings
import com.example.rgr_23.data.local.entity.CompensationEventEntity
import com.example.rgr_23.data.repository.CompensationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class JournalUiState(
    val events: List<CompensationEventEntity> = emptyList(),
    val onlyCritical: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val exportBannerMessage: String? = null
)

class JournalViewModel(
    private val repository: CompensationRepository
) : ViewModel() {

    private val _onlyCritical = MutableStateFlow(false)
    private val _exportBanner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<JournalUiState> = combine(
        repository.observeEvents(),
        _onlyCritical,
        repository.settingsProvider.settings,
        _exportBanner
    ) { allEvents, onlyCrit, settings, banner ->
        val filtered = if (onlyCrit) {
            allEvents.filter { it.severity == "CRITICAL" }
        } else {
            allEvents
        }
        JournalUiState(
            events = filtered,
            onlyCritical = onlyCrit,
            settings = settings,
            exportBannerMessage = banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JournalUiState())

    fun setOnlyCritical(enabled: Boolean) {
        _onlyCritical.value = enabled
    }

    fun acknowledgeEvent(eventId: Long) {
        viewModelScope.launch {
            repository.acknowledgeEvent(eventId)
        }
    }

    fun acknowledgeAll() {
        viewModelScope.launch {
            repository.acknowledgeAllEvents()
        }
    }

    fun updateServerUrl(url: String) {
        repository.settingsProvider.setServerUrl(url)
    }

    fun updateMinCosPhi(value: Double) {
        repository.settingsProvider.setMinPowerFactorThreshold(value)
    }

    fun updatePollInterval(seconds: Int) {
        repository.settingsProvider.setPollIntervalSeconds(seconds)
    }

    fun setDarkTheme(enabled: Boolean) {
        repository.settingsProvider.setDarkTheme(enabled)
    }

    fun exportCsv(exportDir: File) {
        viewModelScope.launch {
            repository.exportReadingsToCsv(exportDir).fold(
                onSuccess = { file ->
                    _exportBanner.value = "Експортовано CSV: ${file.name} (${file.length()} байт)"
                },
                onFailure = { err ->
                    _exportBanner.value = "Помилка експорту CSV: ${err.message}"
                }
            )
        }
    }

    fun dismissBanner() {
        _exportBanner.value = null
    }
}
