package com.accessaudit.app.ui.screens

import android.util.Patterns
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.accessaudit.app.data.AccessAuditState
import com.accessaudit.app.model.ScanReport
import com.accessaudit.app.ui.theme.CyanAccent
import com.accessaudit.app.ui.theme.SeverityCritical
import com.accessaudit.app.ui.theme.scoreColor
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    state: AccessAuditState,
    onOpenScanner: () -> Unit,
    onOpenReport: (ScanReport) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.apiBaseUrl, state.authToken) {
        loading = true
        error = null
        try {
            state.dashboard = state.api.dashboard(state.apiBaseUrl, state.authToken)
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    val summary = state.dashboard
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Welcome, ${state.currentUser?.name ?: "Developer"}",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Scan any public website for WCAG 2.2 accessibility issues and get code-level fixes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onOpenScanner,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Outlined.Radar, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Scan Website", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (error != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.CloudOff, null, tint = SeverityCritical)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Backend unreachable (${state.apiBaseUrl}). Configure your deployed API URL in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard("Sites Scanned", "${summary.totalWebsitesScanned}", CyanAccent, Modifier.weight(1f))
                StatCard(
                    "Avg Score",
                    summary.averageAccessibilityScore?.let { "$it/100" } ?: "--",
                    scoreColor(summary.averageAccessibilityScore),
                    Modifier.weight(1f),
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard("Total Issues", "${summary.totalAccessibilityIssues}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatCard("Critical Issues", "${summary.criticalIssues}", SeverityCritical, Modifier.weight(1f))
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Recent Scan History", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = {
                    scope.launch {
                        loading = true
                        runCatching {
                            state.dashboard = state.api.dashboard(state.apiBaseUrl, state.authToken)
                            error = null
                        }.onFailure { error = it.message }
                        loading = false
                    }
                }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh dashboard")
                }
            }
        }

        if (loading && summary.recentScans.isEmpty()) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        } else if (summary.recentScans.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp)) {
                    Text(
                        text = "No scans yet. Tap \"Scan Website\" above to run your first live WCAG 2.2 audit.",
                        modifier = Modifier.padding(18.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(summary.recentScans, key = { it.id }) { scan ->
                ScanSummaryRow(scan = scan, onClick = { onOpenReport(scan) })
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
fun ScanSummaryRow(scan: ScanReport, onClick: () -> Unit, trailing: @Composable (() -> Unit)? = null) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(scan.pageTitle.ifBlank { scan.requestedUrl }, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(scan.finalUrl, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${scan.totalViolations} issues · Critical: ${scan.criticalCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = scan.scoreOverall?.let { "$it%" } ?: "N/A",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = scoreColor(scan.scoreOverall),
            )
            if (trailing != null) trailing()
        }
    }
}

@Composable
fun ScannerScreen(
    state: AccessAuditState,
    onScanComplete: (ScanReport) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Website Accessibility Scanner", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Enter a public HTTP/HTTPS URL. AccessAudit runs Playwright + axe-core checks for alt text, colour contrast, form labels, ARIA, and keyboard navigation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it; errorText = null },
                    label = { Text("Website URL") },
                    placeholder = { Text("https://example.com") },
                    leadingIcon = { Icon(Icons.Outlined.Language, null) },
                    singleLine = true,
                    isError = errorText != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorText != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorText!!, color = SeverityCritical, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val raw = urlInput.trim()
                        val normalized = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                        if (raw.isBlank() || !Patterns.WEB_URL.matcher(normalized).matches()) {
                            errorText = "Please enter a valid public website URL (e.g. https://example.com)."
                            return@Button
                        }
                        scanning = true
                        errorText = null
                        statusText = "Running Playwright + axe-core audit..."
                        scope.launch {
                            try {
                                val report = state.api.scanWebsite(state.apiBaseUrl, normalized, state.authToken)
                                state.selectedScan = report
                                statusText = "Scan complete!"
                                onScanComplete(report)
                            } catch (e: Exception) {
                                errorText = e.message ?: "Scan failed. Verify the backend is reachable."
                                statusText = null
                            } finally {
                                scanning = false
                            }
                        }
                    },
                    enabled = !scanning,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    if (scanning) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Scanning...")
                    } else {
                        Icon(Icons.Outlined.Search, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Scan Website", fontWeight = FontWeight.Bold)
                    }
                }
                if (scanning) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CyanAccent)
                }
                if (statusText != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(statusText!!, color = CyanAccent, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Checks Included", style = MaterialTheme.typography.titleMedium)
                Text("• Missing image alternative text (WCAG 1.1.1)", style = MaterialTheme.typography.bodyMedium)
                Text("• Poor colour contrast ratios (WCAG 1.4.3)", style = MaterialTheme.typography.bodyMedium)
                Text("• Unlabelled form fields & ARIA names (WCAG 3.3.2 / 4.1.2)", style = MaterialTheme.typography.bodyMedium)
                Text("• Keyboard navigation & focus traps (WCAG 2.1.1 / 2.4.3)", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
