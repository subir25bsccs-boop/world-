package com.accessaudit.app.network

import com.accessaudit.app.model.AccessibilityIssue
import com.accessaudit.app.model.AuthSession
import com.accessaudit.app.model.DashboardSummary
import com.accessaudit.app.model.ScanReport
import com.accessaudit.app.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ApiException(message: String) : Exception(message)

class AccessAuditApiClient {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun cleanUrl(base: String): String = base.trim().trimEnd('/')

    private fun requestBuilder(url: String, token: String?): Request.Builder {
        val builder = Request.Builder().url(url).header("Accept", "application/json")
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    private fun parseError(body: String, fallback: String): String = try {
        val obj = JSONObject(body)
        obj.optString("error").ifBlank { obj.optString("detail", fallback) }
    } catch (_: Exception) {
        fallback
    }

    private fun parseIssue(obj: JSONObject): AccessibilityIssue = AccessibilityIssue(
        id = obj.optString("id"),
        name = obj.optString("name", "Accessibility Issue"),
        ruleId = obj.optString("rule_id"),
        category = obj.optString("category", "aria"),
        description = obj.optString("description"),
        severity = obj.optString("severity", "moderate"),
        wcagCriterion = obj.optString("wcag_criterion", "4.1.2"),
        affectedHtml = obj.optString("affected_html"),
        selector = obj.optString("selector"),
        suggestedSolution = obj.optString("suggested_solution"),
        correctedCode = obj.optString("corrected_code"),
    )

    private fun parseScan(obj: JSONObject): ScanReport {
        val arr = obj.optJSONArray("issues") ?: JSONArray()
        val issues = (0 until arr.length()).map { parseIssue(arr.getJSONObject(it)) }
        val score = if (obj.isNull("score_overall")) null else obj.optInt("score_overall")
        return ScanReport(
            id = obj.optString("id"),
            requestedUrl = obj.optString("requested_url"),
            finalUrl = obj.optString("final_url", obj.optString("requested_url")),
            pageTitle = obj.optString("page_title", obj.optString("requested_url")),
            status = obj.optString("status", "completed"),
            scoreOverall = score,
            wcagStatus = obj.optString("wcag_status", "Inconclusive"),
            totalViolations = obj.optInt("total_violations", issues.size),
            criticalCount = obj.optInt("critical_count"),
            seriousCount = obj.optInt("serious_count"),
            moderateCount = obj.optInt("moderate_count"),
            minorCount = obj.optInt("minor_count"),
            passedCount = obj.optInt("passed_count"),
            incompleteCount = obj.optInt("incomplete_count"),
            durationMs = obj.optInt("duration_ms"),
            createdAt = obj.optString("created_at"),
            disclaimer = obj.optString("disclaimer"),
            issues = issues,
        )
    }

    suspend fun health(baseUrl: String): String = withContext(Dispatchers.IO) {
        val req = requestBuilder("${cleanUrl(baseUrl)}/api/health", null).get().build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw ApiException("Backend offline (HTTP ${res.code})")
            val obj = JSONObject(res.body?.string().orEmpty())
            "${obj.optString("service", "AccessAudit API")} v${obj.optString("version", "1.0.0")}"
        }
    }

    suspend fun register(baseUrl: String, name: String, email: String, password: String): AuthSession =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("name", name)
                .put("email", email)
                .put("password", password)
                .toString()
            val req = requestBuilder("${cleanUrl(baseUrl)}/api/auth/register", null)
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw ApiException(parseError(raw, "Registration failed"))
                val obj = JSONObject(raw)
                val u = obj.getJSONObject("user")
                AuthSession(
                    token = obj.getString("token"),
                    user = UserProfile(u.getString("id"), u.getString("name"), u.getString("email")),
                )
            }
        }

    suspend fun login(baseUrl: String, email: String, password: String): AuthSession =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("email", email)
                .put("password", password)
                .toString()
            val req = requestBuilder("${cleanUrl(baseUrl)}/api/auth/login", null)
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw ApiException(parseError(raw, "Invalid credentials"))
                val obj = JSONObject(raw)
                val u = obj.getJSONObject("user")
                AuthSession(
                    token = obj.getString("token"),
                    user = UserProfile(u.getString("id"), u.getString("name"), u.getString("email")),
                )
            }
        }

    suspend fun forgotPassword(baseUrl: String, email: String): String =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("email", email).toString()
            val req = requestBuilder("${cleanUrl(baseUrl)}/api/auth/forgot-password", null)
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw ApiException(parseError(raw, "Request failed"))
                JSONObject(raw).optString("message", "Reset instructions sent.")
            }
        }

    suspend fun logout(baseUrl: String, token: String?) = withContext(Dispatchers.IO) {
        if (token.isNullOrBlank()) return@withContext
        val req = requestBuilder("${cleanUrl(baseUrl)}/api/auth/logout", token)
            .post("".toRequestBody(null))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    suspend fun dashboard(baseUrl: String, token: String?): DashboardSummary =
        withContext(Dispatchers.IO) {
            val req = requestBuilder("${cleanUrl(baseUrl)}/api/dashboard", token).get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw ApiException(parseError(raw, "Could not load dashboard"))
                val obj = JSONObject(raw)
                val arr = obj.optJSONArray("recent_scans") ?: JSONArray()
                val avg = if (obj.isNull("average_accessibility_score")) null else obj.optInt("average_accessibility_score")
                DashboardSummary(
                    totalWebsitesScanned = obj.optInt("total_websites_scanned"),
                    totalAccessibilityIssues = obj.optInt("total_accessibility_issues"),
                    criticalIssues = obj.optInt("critical_issues"),
                    averageAccessibilityScore = avg,
                    recentScans = (0 until arr.length()).map { parseScan(arr.getJSONObject(it)) },
                )
            }
        }

    suspend fun scanWebsite(baseUrl: String, url: String, token: String?): ScanReport =
        withContext(Dispatchers.IO) {
            val payload = JSONObject().put("url", url).toString()
            val req = requestBuilder("${cleanUrl(baseUrl)}/api/scan", token)
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw ApiException(parseError(raw, "Website scan failed"))
                parseScan(JSONObject(raw))
            }
        }

    suspend fun history(baseUrl: String, token: String?, search: String = ""): List<ScanReport> =
        withContext(Dispatchers.IO) {
            val suffix = if (search.isNotBlank()) "?search=${java.net.URLEncoder.encode(search, "UTF-8")}" else ""
            val req = requestBuilder("${cleanUrl(baseUrl)}/api/history$suffix", token).get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw ApiException(parseError(raw, "Could not load history"))
                val arr = JSONObject(raw).optJSONArray("items") ?: JSONArray()
                (0 until arr.length()).map { parseScan(arr.getJSONObject(it)) }
            }
        }

    suspend fun deleteScan(baseUrl: String, scanId: String, token: String?): Unit =
        withContext(Dispatchers.IO) {
            val req = requestBuilder("${cleanUrl(baseUrl)}/api/scan/$scanId", token).delete().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful && res.code != 204) {
                    throw ApiException("Could not delete scan")
                }
            }
        }
}
