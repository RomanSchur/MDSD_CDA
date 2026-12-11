package com.example.rgr_23.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.rgr_23.ui.screens.AnalyticsScreen
import com.example.rgr_23.ui.screens.JournalScreen
import com.example.rgr_23.ui.screens.MonitorScreen
import com.example.rgr_23.ui.screens.NodesScreen
import com.example.rgr_23.ui.viewmodel.AnalyticsViewModel
import com.example.rgr_23.ui.viewmodel.AppViewModelFactory
import com.example.rgr_23.ui.viewmodel.JournalViewModel
import com.example.rgr_23.ui.viewmodel.MonitorViewModel
import com.example.rgr_23.ui.viewmodel.NodesViewModel

enum class AppTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    MONITOR("monitor", "Моніторинг", Icons.Default.Bolt, "tab_monitor"),
    NODES("nodes", "Об'єкти", Icons.Default.ElectricalServices, "tab_nodes"),
    ANALYTICS("analytics", "Аналітика", Icons.AutoMirrored.Filled.ShowChart, "tab_analytics"),
    JOURNAL("journal", "Журнал", Icons.Default.NotificationsActive, "tab_journal")
}

@Composable
fun ReactiveControlNavHost(
    factory: AppViewModelFactory
) {
    val navController = rememberNavController()
    val monitorVm: MonitorViewModel = viewModel(factory = factory)
    val nodesVm: NodesViewModel = viewModel(factory = factory)
    val analyticsVm: AnalyticsViewModel = viewModel(factory = factory)
    val journalVm: JournalViewModel = viewModel(factory = factory)

    Scaffold(
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppTab.MONITOR.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppTab.MONITOR.route) {
                MonitorScreen(viewModel = monitorVm)
            }
            composable(AppTab.NODES.route) {
                NodesScreen(viewModel = nodesVm)
            }
            composable(AppTab.ANALYTICS.route) {
                AnalyticsScreen(viewModel = analyticsVm)
            }
            composable(AppTab.JOURNAL.route) {
                JournalScreen(viewModel = journalVm)
            }
        }
    }
}
