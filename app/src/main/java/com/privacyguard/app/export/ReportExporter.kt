package com.privacyguard.app.export

import android.content.Context
import android.net.Uri
import com.privacyguard.app.BuildConfig
import com.privacyguard.app.domain.AppReport
import com.privacyguard.app.domain.RiskEngine
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Writes privacy reports to a location the user picks with the system file picker
 * (Storage Access Framework). Nothing is uploaded; no storage permission is needed.
 */
class ReportExporter(private val context: Context) {

    fun writeJson(uri: Uri, reports: List<AppReport>) =
        write(uri, toJson(reports, System.currentTimeMillis()).toString(2))

    fun writeCsv(uri: Uri, reports: List<AppReport>) = write(uri, toCsv(reports))

    private fun write(uri: Uri, text: String) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
        out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    companion object {
        private fun iso(ts: Long): String =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(ts))

        fun toJson(reports: List<AppReport>, now: Long): JSONObject = JSONObject().apply {
            put("generator", "Privacy Guard ${BuildConfig.VERSION_NAME}")
            put("generatedAt", iso(now))
            put("deviceRiskScore", RiskEngine.deviceScore(reports.map { it.risk.score }))
            put("note", "Permission-based privacy exposure heuristic. A high score is not a malware verdict.")
            put("apps", JSONArray().apply {
                reports.sortedByDescending { it.risk.score }.forEach { r ->
                    put(JSONObject().apply {
                        put("package", r.app.packageName)
                        put("label", r.app.label)
                        put("version", r.app.versionName ?: "")
                        put("system", r.app.isSystem)
                        put("installedAt", iso(r.app.firstInstallTime))
                        put("installer", r.app.installerPackage ?: JSONObject.NULL)
                        put("trusted", r.trusted)
                        put("riskScore", r.risk.score)
                        put("riskLevel", r.risk.level.name)
                        put("reasons", JSONArray(r.risk.factors.map { "${it.reason.name}:${it.points}" }))
                        put("grantedPermissions", JSONArray(r.app.grantedPermissions.sorted()))
                        put("deniedDangerousPermissions", JSONArray(r.app.deniedDangerous.sorted()))
                        put("internet", r.app.hasInternet)
                        put("specialAccess", JSONObject().apply {
                            val s = r.app.special
                            put("accessibilityEnabled", s.accessibilityEnabled)
                            put("notificationListenerEnabled", s.notificationListenerEnabled)
                            put("deviceAdminActive", s.deviceAdminActive)
                            put("providesVpnService", s.providesVpnService)
                            put("overlayRequested", s.overlayRequested)
                            put("allFilesAccessRequested", s.allFilesAccessRequested)
                            put("installPackagesRequested", s.installPackagesRequested)
                            put("batteryOptimizationIgnored", s.batteryOptimizationIgnored)
                        })
                    })
                }
            })
        }

        fun toCsv(reports: List<AppReport>): String = buildString {
            appendLine("package,label,version,system,risk_score,risk_level,granted_dangerous,internet,special_access,reasons")
            reports.sortedByDescending { it.risk.score }.forEach { r ->
                val cols = listOf(
                    r.app.packageName, r.app.label, r.app.versionName.orEmpty(), r.app.isSystem.toString(),
                    r.risk.score.toString(), r.risk.level.name,
                    r.app.grantedDangerous.sorted().joinToString(" ") { it.substringAfterLast('.') },
                    r.app.hasInternet.toString(), r.app.special.activeCount.toString(),
                    r.risk.factors.joinToString(" ") { it.reason.name },
                )
                appendLine(cols.joinToString(",") { csvEscape(it) })
            }
        }

        fun csvEscape(value: String): String {
            // Neutralise spreadsheet formula injection, then quote if needed.
            val safe = if (value.isNotEmpty() && value[0] in "=+-@") "'$value" else value
            return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
                "\"" + safe.replace("\"", "\"\"") + "\""
            } else safe
        }
    }
}
