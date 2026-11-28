package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CyberCellStats
import com.example.model.FamilyContact
import com.example.model.IncidentReport1930
import com.example.model.ScamCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.vaaniDataStore: DataStore<Preferences> by preferencesDataStore(name = "vaanikavach_prefs")

data class PersistedVaaniState(
    val autoAlertEnabled: Boolean = true,
    val familyContact: FamilyContact = FamilyContact(),
    val stats: CyberCellStats = CyberCellStats(),
    val savedReports: List<IncidentReport1930> = emptyList(),
    val customGeminiApiKey: String = ""
)

class VaaniKavachStore(private val context: Context) {

    private object Keys {
        val AUTO_ALERT_ENABLED = booleanPreferencesKey("auto_alert_enabled")
        val FAMILY_NAME = stringPreferencesKey("family_name")
        val FAMILY_PHONE = stringPreferencesKey("family_phone")
        val FAMILY_RELATION = stringPreferencesKey("family_relation")
        val DEVICE_SCAMS_BLOCKED = intPreferencesKey("device_scams_blocked")
        val DIGITAL_ARREST_DELTA = intPreferencesKey("digital_arrest_delta")
        val KYC_OTP_DELTA = intPreferencesKey("kyc_otp_delta")
        val DEEPFAKE_DELTA = intPreferencesKey("deepfake_delta")
        val OTHER_DELTA = intPreferencesKey("other_delta")
        val SAVED_REPORTS_JSON = stringPreferencesKey("saved_reports_json")
        val CUSTOM_GEMINI_API_KEY = stringPreferencesKey("custom_gemini_api_key")
    }

    val stateFlow: Flow<PersistedVaaniState> = context.vaaniDataStore.data.map { prefs ->
        val base = CyberCellStats()
        PersistedVaaniState(
            autoAlertEnabled = prefs[Keys.AUTO_ALERT_ENABLED] ?: true,
            familyContact = FamilyContact(
                name = prefs[Keys.FAMILY_NAME] ?: "Son - Atish",
                phone = prefs[Keys.FAMILY_PHONE] ?: "+91 98201 44210",
                relation = prefs[Keys.FAMILY_RELATION] ?: "Primary Emergency Guardian"
            ),
            stats = CyberCellStats(
                deviceScamsBlocked = prefs[Keys.DEVICE_SCAMS_BLOCKED] ?: 0,
                digitalArrestBlocked = base.digitalArrestBlocked + (prefs[Keys.DIGITAL_ARREST_DELTA] ?: 0),
                kycOtpBlocked = base.kycOtpBlocked + (prefs[Keys.KYC_OTP_DELTA] ?: 0),
                deepfakeBlocked = base.deepfakeBlocked + (prefs[Keys.DEEPFAKE_DELTA] ?: 0),
                otherBlocked = base.otherBlocked + (prefs[Keys.OTHER_DELTA] ?: 0)
            ),
            savedReports = decodeReports(prefs[Keys.SAVED_REPORTS_JSON]),
            customGeminiApiKey = prefs[Keys.CUSTOM_GEMINI_API_KEY] ?: ""
        )
    }

    suspend fun saveCustomGeminiApiKey(apiKey: String) {
        context.vaaniDataStore.edit { it[Keys.CUSTOM_GEMINI_API_KEY] = apiKey.trim() }
    }

    suspend fun setAutoAlertEnabled(enabled: Boolean) {
        context.vaaniDataStore.edit { it[Keys.AUTO_ALERT_ENABLED] = enabled }
    }

    suspend fun updateFamilyContact(contact: FamilyContact) {
        context.vaaniDataStore.edit { prefs ->
            prefs[Keys.FAMILY_NAME] = contact.name.trim().ifEmpty { "Son - Atish" }
            prefs[Keys.FAMILY_PHONE] = contact.phone.trim().ifEmpty { "+91 98201 44210" }
            prefs[Keys.FAMILY_RELATION] = contact.relation.trim().ifEmpty { "Emergency Guardian" }
        }
    }

    suspend fun recordBlockedScam(category: ScamCategory) {
        context.vaaniDataStore.edit { prefs ->
            prefs[Keys.DEVICE_SCAMS_BLOCKED] = (prefs[Keys.DEVICE_SCAMS_BLOCKED] ?: 0) + 1
            when (category) {
                ScamCategory.DIGITAL_ARREST ->
                    prefs[Keys.DIGITAL_ARREST_DELTA] = (prefs[Keys.DIGITAL_ARREST_DELTA] ?: 0) + 1
                ScamCategory.KYC_OTP ->
                    prefs[Keys.KYC_OTP_DELTA] = (prefs[Keys.KYC_OTP_DELTA] ?: 0) + 1
                ScamCategory.VOICE_DEEPFAKE ->
                    prefs[Keys.DEEPFAKE_DELTA] = (prefs[Keys.DEEPFAKE_DELTA] ?: 0) + 1
                else ->
                    prefs[Keys.OTHER_DELTA] = (prefs[Keys.OTHER_DELTA] ?: 0) + 1
            }
        }
    }

    suspend fun saveIncidentReport(report: IncidentReport1930) {
        context.vaaniDataStore.edit { prefs ->
            val current = decodeReports(prefs[Keys.SAVED_REPORTS_JSON]).toMutableList()
            current.removeAll { it.referenceId == report.referenceId }
            current.add(0, report)
            val trimmed = current.take(15)
            prefs[Keys.SAVED_REPORTS_JSON] = encodeReports(trimmed)
        }
    }

    private fun encodeReports(reports: List<IncidentReport1930>): String {
        val arr = JSONArray()
        reports.forEach { r ->
            val obj = JSONObject().apply {
                put("referenceId", r.referenceId)
                put("callerNumber", r.callerNumber)
                put("scamCategory", r.scamCategory)
                put("riskScore", r.riskScore)
                put("portalTarget", r.portalTarget)
                put("incidentSummary", r.incidentSummary)
                put("transcriptExcerpt", r.transcriptExcerpt)
                put("createdAtLabel", r.createdAtLabel)
                put("status", r.status)
                put("evidenceHighlights", JSONArray(r.evidenceHighlights))
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeReports(raw: String?): List<IncidentReport1930> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val evArr = obj.optJSONArray("evidenceHighlights")
                    val evidence = buildList {
                        if (evArr != null) {
                            for (j in 0 until evArr.length()) {
                                add(evArr.optString(j))
                            }
                        }
                    }
                    add(
                        IncidentReport1930(
                            referenceId = obj.optString("referenceId"),
                            callerNumber = obj.optString("callerNumber"),
                            scamCategory = obj.optString("scamCategory"),
                            riskScore = obj.optInt("riskScore"),
                            portalTarget = obj.optString("portalTarget"),
                            incidentSummary = obj.optString("incidentSummary"),
                            evidenceHighlights = evidence,
                            transcriptExcerpt = obj.optString("transcriptExcerpt"),
                            createdAtLabel = obj.optString("createdAtLabel"),
                            status = obj.optString("status", "Ready to Submit")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
