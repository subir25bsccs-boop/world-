package com.accessaudit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.accessaudit.app.data.AccessAuditState
import com.accessaudit.app.ui.screens.*
import com.accessaudit.app.ui.theme.AccessAuditTheme

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

private val bottomTabs = listOf(
    NavTab("dashboard", "Dashboard", Icons.Outlined.Dashboard),
    NavTab("scanner", "Scan", Icons.Outlined.Radar),
    NavTab("results", "Results", Icons.Outlined.Assessment),
    NavTab("history", "History", Icons.Outlined.History),
    NavTab("settings", "Settings", Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appState = AccessAuditState(applicationContext)

        setContent {
            AccessAuditTheme(darkTheme = appState.darkMode) {
                var showSplash by remember { mutableStateOf(true) }
                var currentRoute by remember { mutableStateOf("dashboard") }

                when {
                    showSplash -> SplashScreen(onFinished = { showSplash = false })
                    !appState.isSignedIn -> AuthScreen(
                        state = appState,
                        onAuthenticated = { currentRoute = "dashboard" },
                    )
                    currentRoute == "issue_detail" -> Scaffold { innerPadding ->
                        Surface(modifier = Modifier.padding(innerPadding)) {
                            IssueDetailScreen(
                                state = appState,
                                onBack = { currentRoute = "results" },
                            )
                        }
                    }
                    else -> Scaffold(
                        topBar = {
                            @OptIn(ExperimentalMaterial3Api::class)
                            TopAppBar(title = { Text("AccessAudit") })
                        },
                        bottomBar = {
                            NavigationBar {
                                bottomTabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentRoute == tab.route,
                                        onClick = { currentRoute = tab.route },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        Surface(modifier = Modifier.padding(innerPadding)) {
                            when (currentRoute) {
                                "dashboard" -> DashboardScreen(
                                    state = appState,
                                    onOpenScanner = { currentRoute = "scanner" },
                                    onOpenReport = {
                                        appState.selectedScan = it
                                        currentRoute = "results"
                                    },
                                )
                                "scanner" -> ScannerScreen(
                                    state = appState,
                                    onScanComplete = {
                                        appState.selectedScan = it
                                        currentRoute = "results"
                                    },
                                )
                                "results" -> ResultsScreen(
                                    state = appState,
                                    onOpenScanner = { currentRoute = "scanner" },
                                    onOpenIssue = {
                                        appState.selectedIssue = it
                                        currentRoute = "issue_detail"
                                    },
                                )
                                "history" -> HistoryScreen(
                                    state = appState,
                                    onOpenReport = {
                                        appState.selectedScan = it
                                        currentRoute = "results"
                                    },
                                )
                                "settings" -> SettingsScreen(
                                    state = appState,
                                    onLoggedOut = { currentRoute = "dashboard" },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
