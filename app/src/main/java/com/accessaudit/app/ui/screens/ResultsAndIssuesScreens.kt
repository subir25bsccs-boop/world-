package com.accessaudit.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.accessaudit.app.data.AccessAuditState
import com.accessaudit.app.model.AccessibilityIssue
import com.accessaudit.app.ui.theme.*

@Composable
fun ResultsScreen(
    state: AccessAuditState,
    onOpenScanner: () -> Unit,
    onOpenIssue: (AccessibilityIssue) -> Unit,
) {
    val scan = state.selectedScan
    if (scan == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.Assessment, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text("No scan report selected", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text("Scan a website or open a previous report from History.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onOpenScanner) { Text("Go to Scanner") }
            }
        }
        return
    }

    var filter by remember { mutableStateOf("all") }
    val filtered = scan.issues.filter { filter == "all" || it.severity.equals(filter, ignoreCase = true) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(86.dp)
                                .clip(RoundedCornerShape(43.dp))
                                .background(scoreColor(scan.scoreOverall).copy(alpha = 0.16f)),
                        ) {
                            Text(
                                text = scan.scoreOverall?.let { "$it" } ?: "--",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = scoreColor(scan.scoreOverall),
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(scan.pageTitle.ifBlank { scan.requestedUrl }, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            Text(scan.finalUrl, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Spacer(Modifier.height(6.dp))
                            AssistChip(
                                onClick = {},
                                label = { Text(scan.wcagStatus) },
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SeverityPill("Critical", scan.criticalCount, SeverityCritical, Modifier.weight(1f))
                        SeverityPill("Serious", scan.seriousCount, SeveritySerious, Modifier.weight(1f))
                        SeverityPill("Moderate", scan.moderateCount, SeverityModerate, Modifier.weight(1f))
                        SeverityPill("Minor", scan.minorCount, SeverityMinor, Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all", "critical", "serious", "moderate", "minor").forEach { sev ->
                    FilterChip(
                        selected = filter == sev,
                        onClick = { filter = sev },
                        label = { Text(sev.replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }

        item {
            Text("Detailed Issues (${filtered.size})", style = MaterialTheme.typography.titleLarge)
        }

        if (filtered.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp)) {
                    Text(
                        text = "No issues found for this filter.",
                        modifier = Modifier.padding(18.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { issue ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenIssue(issue) },
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = severityColor(issue.severity).copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = issue.severity.uppercase(),
                                    color = severityColor(issue.severity),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("WCAG ${issue.wcagCriterion}", style = MaterialTheme.typography.labelMedium, color = CyanAccent)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(issue.name, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            issue.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeverityPill(label: String, count: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(vertical = 8.dp),
    ) {
        Text("$count", fontWeight = FontWeight.ExtraBold, color = color, fontSize = 16.sp)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun IssueDetailScreen(
    state: AccessAuditState,
    onBack: () -> Unit,
) {
    val issue = state.selectedIssue
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    if (issue == null) {
        onBack()
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Back") }
            Text("Issue Details", style = MaterialTheme.typography.titleLarge)
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${issue.severity.uppercase()} · WCAG ${issue.wcagCriterion}",
                    color = severityColor(issue.severity),
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(issue.name, style = MaterialTheme.typography.titleLarge)
                Text(issue.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (issue.affectedHtml.isNotBlank()) {
            CodeBlockCard(
                title = "Affected HTML Element",
                code = issue.affectedHtml,
                onCopy = {
                    clipboard.setText(AnnotatedString(issue.affectedHtml))
                    Toast.makeText(context, "HTML copied", Toast.LENGTH_SHORT).show()
                },
            )
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Suggested Solution", style = MaterialTheme.typography.titleMedium)
                Text(issue.suggestedSolution, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (issue.correctedCode.isNotBlank()) {
            CodeBlockCard(
                title = "Corrected Code Example",
                code = issue.correctedCode,
                onCopy = {
                    clipboard.setText(AnnotatedString(issue.correctedCode))
                    Toast.makeText(context, "Corrected code copied", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
}

@Composable
private fun CodeBlockCard(title: String, code: String, onCopy: () -> Unit) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NavyBg)
                    .padding(12.dp),
            ) {
                Text(
                    text = code,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = TextLight,
                )
            }
        }
    }
}
