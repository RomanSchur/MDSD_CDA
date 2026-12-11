package com.example.rgr_23

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.rgr_23.ui.navigation.ReactiveControlNavHost
import com.example.rgr_23.ui.theme.RGR23Theme
import com.example.rgr_23.ui.viewmodel.AppViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ReactiveControlApp
        val factory = AppViewModelFactory(app.repository)

        setContent {
            val settings by app.settingsPreferences.settings.collectAsState()
            RGR23Theme(darkTheme = settings.darkTheme) {
                ReactiveControlNavHost(factory = factory)
            }
        }
    }
}
