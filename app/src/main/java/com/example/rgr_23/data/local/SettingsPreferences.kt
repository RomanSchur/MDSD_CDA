package com.example.rgr_23.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val serverUrl: String = DEFAULT_SERVER_URL,
    val minPowerFactorThreshold: Double = DEFAULT_MIN_COS_PHI,
    val pollIntervalSeconds: Int = DEFAULT_POLL_INTERVAL_SEC,
    val darkTheme: Boolean = false
) {
    companion object {
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8080/"
        const val DEFAULT_MIN_COS_PHI = 0.92
        const val DEFAULT_POLL_INTERVAL_SEC = 4
    }
}

interface SettingsProvider {
    val settings: StateFlow<AppSettings>
    fun setServerUrl(url: String)
    fun setMinPowerFactorThreshold(threshold: Double)
    fun setPollIntervalSeconds(seconds: Int)
    fun setDarkTheme(enabled: Boolean)
}

class SettingsPreferences(context: Context) : SettingsProvider {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val url = prefs.getString(KEY_SERVER_URL, AppSettings.DEFAULT_SERVER_URL)
            ?: AppSettings.DEFAULT_SERVER_URL
        val minPf = prefs.getFloat(KEY_MIN_COS_PHI, AppSettings.DEFAULT_MIN_COS_PHI.toFloat()).toDouble()
        val poll = prefs.getInt(KEY_POLL_INTERVAL, AppSettings.DEFAULT_POLL_INTERVAL_SEC)
        val dark = prefs.getBoolean(KEY_DARK_THEME, false)
        return AppSettings(
            serverUrl = normalizeUrl(url),
            minPowerFactorThreshold = minPf.coerceIn(0.70, 0.99),
            pollIntervalSeconds = poll.coerceIn(2, 60),
            darkTheme = dark
        )
    }

    override fun setServerUrl(url: String) {
        val normalized = normalizeUrl(url)
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
        _settings.value = _settings.value.copy(serverUrl = normalized)
    }

    override fun setMinPowerFactorThreshold(threshold: Double) {
        val clamped = threshold.coerceIn(0.70, 0.99)
        prefs.edit().putFloat(KEY_MIN_COS_PHI, clamped.toFloat()).apply()
        _settings.value = _settings.value.copy(minPowerFactorThreshold = clamped)
    }

    override fun setPollIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(2, 60)
        prefs.edit().putInt(KEY_POLL_INTERVAL, clamped).apply()
        _settings.value = _settings.value.copy(pollIntervalSeconds = clamped)
    }

    override fun setDarkTheme(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
        _settings.value = _settings.value.copy(darkTheme = enabled)
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim().ifEmpty { AppSettings.DEFAULT_SERVER_URL }
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    companion object {
        private const val PREFS_NAME = "reactive_control_prefs"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_MIN_COS_PHI = "min_cos_phi"
        private const val KEY_POLL_INTERVAL = "poll_interval_sec"
        private const val KEY_DARK_THEME = "dark_theme"
    }
}
