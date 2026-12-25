package com.accessaudit.app.model

data class UserProfile(
    val id: String,
    val name: String,
    val email: String,
)

data class AuthSession(
    val token: String,
    val user: UserProfile,
)

data class AccessibilityIssue(
    val id: String,
    val name: String,
    val ruleId: String,
    val category: String,
    val description: String,
    val severity: String,
    val wcagCriterion: String,
    val affectedHtml: String,
    val selector: String,
    val suggestedSolution: String,
    val correctedCode: String,
)

data class ScanReport(
    val id: String,
    val requestedUrl: String,
    val finalUrl: String,
    val pageTitle: String,
    val status: String,
    val scoreOverall: Int?,
    val wcagStatus: String,
    val totalViolations: Int,
    val criticalCount: Int,
    val seriousCount: Int,
    val moderateCount: Int,
    val minorCount: Int,
    val passedCount: Int,
    val incompleteCount: Int,
    val durationMs: Int,
    val createdAt: String,
    val disclaimer: String,
    val issues: List<AccessibilityIssue>,
)

data class DashboardSummary(
    val totalWebsitesScanned: Int = 0,
    val totalAccessibilityIssues: Int = 0,
    val criticalIssues: Int = 0,
    val averageAccessibilityScore: Int? = null,
    val recentScans: List<ScanReport> = emptyList(),
)
