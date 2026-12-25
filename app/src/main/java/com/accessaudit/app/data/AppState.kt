package com.accessaudit.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.accessaudit.app.BuildConfig
import com.accessaudit.app.model.AccessibilityIssue
import com.accessaudit.app.model.DashboardSummary
import com.accessaudit.app.model.ScanReport
import com.accessaudit.app.model.UserProfile
import com.accessaudit.app.network.AccessAuditApiClient

class AccessAuditState(context: Context) {
    private val prefs = context.getSharedPreferences("accessaudit_prefs", Context.MODE_PRIVATE)
    val api = AccessAuditApiClient()

    var apiBaseUrl by mutableStateOf(
        prefs.getString("api_base_url", BuildConfig.API_BASE_URL) ?: BuildConfig.API_BASE_URL
    )
        private set

    var darkMode by mutableStateOf(prefs.getBoolean("dark_mode", true))
        private set

    var authToken by mutableStateOf(prefs.getString("auth_token", null))
        private set

    var currentUser by mutableStateOf(loadUser())
        private set

    var isGuest by mutableStateOf(prefs.getBoolean("guest_mode", false))
        private set

    var dashboard by mutableStateOf(DashboardSummary())
    var history by mutableStateOf<List<ScanReport>>(emptyList())
    var selectedScan by mutableStateOf<ScanReport?>(null)
    var selectedIssue by mutableStateOf<AccessibilityIssue?>(null)
    var statusMessage by mutableStateOf<String?>(null)

    val isSignedIn: Boolean get() = currentUser != null || isGuest

    private fun loadUser(): UserProfile? {
        val id = prefs.getString("user_id", null) ?: return null
        val name = prefs.getString("user_name", null) ?: return null
        val email = prefs.getString("user_email", null) ?: return null
        return UserProfile(id, name, email)
    }

    fun updateApiBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        apiBaseUrl = cleaned
        prefs.edit().putString("api_base_url", cleaned).apply()
    }

    fun toggleDarkMode(enabled: Boolean) {
        darkMode = enabled
        prefs.edit().putBoolean("dark_mode", enabled).apply()
    }

    fun saveSession(token: String, user: UserProfile) {
        authToken = token
        currentUser = user
        isGuest = false
        prefs.edit()
            .putString("auth_token", token)
            .putString("user_id", user.id)
            .putString("user_name", user.name)
            .putString("user_email", user.email)
            .putBoolean("guest_mode", false)
            .apply()
    }

    fun continueAsGuest() {
        isGuest = true
        prefs.edit().putBoolean("guest_mode", true).apply()
    }

    fun clearSession() {
        authToken = null
        currentUser = null
        isGuest = false
        selectedScan = null
        selectedIssue = null
        prefs.edit()
            .remove("auth_token")
            .remove("user_id")
            .remove("user_name")
            .remove("user_email")
            .putBoolean("guest_mode", false)
            .apply()
    }
}
