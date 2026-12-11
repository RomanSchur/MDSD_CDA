package com.example.rgr_23.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.rgr_23.data.repository.CompensationRepository

class AppViewModelFactory(
    private val repository: CompensationRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(MonitorViewModel::class.java) -> MonitorViewModel(repository) as T
            modelClass.isAssignableFrom(NodesViewModel::class.java) -> NodesViewModel(repository) as T
            modelClass.isAssignableFrom(AnalyticsViewModel::class.java) -> AnalyticsViewModel(repository) as T
            modelClass.isAssignableFrom(JournalViewModel::class.java) -> JournalViewModel(repository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
