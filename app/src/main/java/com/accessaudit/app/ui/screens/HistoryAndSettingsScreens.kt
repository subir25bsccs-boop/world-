package com.accessaudit.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.accessaudit.app.data.AccessAuditState
import com.accessaudit.app.model.ScanReport
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    state: AccessAuditState,
    onOpenReport: (ScanReport) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            runCatching {
                state.history = state.api.history(state.apiBaseUrl, state.authToken, search)
            }.onFailure {
                Toast.makeText(context, it.message ?: "Could not load history", Toast.LENGTH_SHORT).show()
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search scanned websites") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = {
                IconButton(onClick = { load() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Search")
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        if (state.history.isEmpty() && !loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No scan history found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.history, key = { it.id }) { scan ->
                    ScanSummaryRow(
                        scan = scan,
                        onClick = { onOpenReport(scan) },
                        trailing = {
                            IconButton(onClick = {
                                scope.launch {
                                    runCatching {
                                        state.api.deleteScan(state.apiBaseUrl, scan.id, state.authToken)
                                        state.history = state.history.filterNot { it.id == scan.id }
                                        if (state.selectedScan?.id == scan.id) state.selectedScan = null
                                        Toast.makeText(context, "Scan deleted", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, it.message ?: "Delete failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete scan")
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    state: AccessAuditState,
    onLoggedOut: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var apiUrl by remember { mutableStateOf(state.apiBaseUrl) }
    var healthStatus by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.AccountCircle, null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.currentUser?.name ?: "Guest Developer", style = MaterialTheme.typography.titleMedium)
                    Text(
                        state.currentUser?.email ?: "Guest session",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = {
                    scope.launch {
                        state.api.logout(state.apiBaseUrl, state.authToken)
                        state.clearSession()
                        onLoggedOut()
                    }
                }) {
                    Text("Logout")
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Dark Navy Theme", style = MaterialTheme.typography.titleMedium)
                    Text("Toggle between dark and light mode", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = state.darkMode,
                    onCheckedChange = { state.toggleDarkMode(it) },
                )
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Backend API URL", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = apiUrl,
                    onValueChange = { apiUrl = it },
                    label = { Text("Production Node.js API URL") },
                    placeholder = { Text("https://your-accessaudit-api.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        state.updateApiBaseUrl(apiUrl)
                        scope.launch {
                            runCatching {
                                healthStatus = "Connected: ${state.api.health(state.apiBaseUrl)}"
                            }.onFailure {
                                healthStatus = "Offline: ${it.message}"
                            }
                            Toast.makeText(context, "API URL saved", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Save & Test Connection", fontWeight = FontWeight.Bold)
                }
                if (healthStatus != null) {
                    Text(healthStatus!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("About AccessAudit", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Package: com.accessaudit.app · Version 1.0.0", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Native Kotlin + Jetpack Compose + Material 3", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
