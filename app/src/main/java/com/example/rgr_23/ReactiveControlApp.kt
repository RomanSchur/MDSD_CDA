package com.example.rgr_23

import android.app.Application
import com.example.rgr_23.data.local.AppDatabase
import com.example.rgr_23.data.local.SettingsPreferences
import com.example.rgr_23.data.remote.ApiClientFactory
import com.example.rgr_23.data.repository.CompensationRepository

class ReactiveControlApp : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var settingsPreferences: SettingsPreferences
        private set
    lateinit var repository: CompensationRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        settingsPreferences = SettingsPreferences(this)
        repository = CompensationRepository(
            nodeDao = database.nodeDao(),
            readingDao = database.readingDao(),
            eventDao = database.eventDao(),
            settingsProvider = settingsPreferences,
            apiProvider = ApiClientFactory()
        )
    }
}
