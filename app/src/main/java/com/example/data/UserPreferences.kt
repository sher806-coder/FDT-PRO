package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.fdtDataStore by preferencesDataStore(name = "fdt_pro_prefs")

data class ProctorPreset(
    val id: String,
    val name: String,
    val materialLayer: String,
    val mdd: Double,
    val omc: Double,
    val minCompactionPct: Double? = null,
    val labRef: String = ""
)

data class SandConeCalibration(
    val id: String,
    val apparatusId: String,
    val sandBulkDensityGcc: Double,
    val coneSandGrams: Double,
    val calibratedDate: String,
    val expiryDate: String,
    val notes: String = ""
)

class UserPreferences(private val context: Context) {
    private val selectedProjectKey = stringPreferencesKey("selected_project_id")
    private val guestSessionKey = booleanPreferencesKey("guest_session_active")
    private val popupNotificationsKey = booleanPreferencesKey("popup_notifications_enabled")
    private val driveFolderUriKey = stringPreferencesKey("drive_backup_folder_uri")
    private val driveFolderNameKey = stringPreferencesKey("drive_backup_folder_name")
    private val themeModeKey = stringPreferencesKey("app_theme_mode")
    private val appLockEnabledKey = booleanPreferencesKey("app_lock_enabled")
    private val appLockPinHashKey = stringPreferencesKey("app_lock_pin_hash")
    private val appLockPinSaltKey = stringPreferencesKey("app_lock_pin_salt")
    private val proctorPresetsKey = stringPreferencesKey("proctor_presets_json")
    private val sandConeCalibrationsKey = stringPreferencesKey("sand_cone_calibrations_json")

    val selectedProjectId: Flow<String?> = context.fdtDataStore.data.map { prefs ->
        prefs[selectedProjectKey]
    }

    val isGuestSession: Flow<Boolean> = context.fdtDataStore.data.map { prefs ->
        prefs[guestSessionKey] ?: false
    }

    val popupNotificationsEnabled: Flow<Boolean> = context.fdtDataStore.data.map { prefs ->
        prefs[popupNotificationsKey] ?: true
    }

    val themeMode: Flow<AppThemeMode> = context.fdtDataStore.data.map { prefs ->
        val raw = prefs[themeModeKey]
        AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.SYSTEM
    }

    val appLockEnabled: Flow<Boolean> = context.fdtDataStore.data.map { prefs ->
        prefs[appLockEnabledKey] == true && !prefs[appLockPinHashKey].isNullOrBlank()
    }

    val driveBackupFolderUri: Flow<String?> = context.fdtDataStore.data.map { prefs ->
        prefs[driveFolderUriKey]
    }

    val driveBackupFolderName: Flow<String?> = context.fdtDataStore.data.map { prefs ->
        prefs[driveFolderNameKey]
    }

    val proctorPresets: Flow<List<ProctorPreset>> = context.fdtDataStore.data.map { prefs ->
        decodeProctorPresets(prefs[proctorPresetsKey])
    }

    val sandConeCalibrations: Flow<List<SandConeCalibration>> = context.fdtDataStore.data.map { prefs ->
        decodeSandConeCalibrations(prefs[sandConeCalibrationsKey])
    }

    suspend fun setSelectedProjectId(projectId: String) {
        context.fdtDataStore.edit { prefs ->
            prefs[selectedProjectKey] = projectId
        }
    }

    suspend fun setGuestSession(active: Boolean) {
        context.fdtDataStore.edit { prefs ->
            prefs[guestSessionKey] = active
        }
    }

    suspend fun setPopupNotificationsEnabled(enabled: Boolean) {
        context.fdtDataStore.edit { prefs ->
            prefs[popupNotificationsKey] = enabled
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.fdtDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun enableAppLockWithPin(pin: String) {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val saltHex = saltBytes.joinToString("") { "%02x".format(it) }
        val hashHex = hashPin(pin, saltHex)
        context.fdtDataStore.edit { prefs ->
            prefs[appLockEnabledKey] = true
            prefs[appLockPinSaltKey] = saltHex
            prefs[appLockPinHashKey] = hashHex
        }
    }

    suspend fun verifyAppLockPin(pin: String): Boolean {
        val prefs = context.fdtDataStore.data.first()
        val salt = prefs[appLockPinSaltKey] ?: return false
        val expectedHash = prefs[appLockPinHashKey] ?: return false
        return MessageDigest.isEqual(
            hashPin(pin, salt).toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    suspend fun disableAppLock() {
        context.fdtDataStore.edit { prefs ->
            prefs[appLockEnabledKey] = false
            prefs.remove(appLockPinSaltKey)
            prefs.remove(appLockPinHashKey)
        }
    }

    private fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$saltHex:${pin.trim()}".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun saveDriveBackupFolder(uriString: String, displayName: String) {
        context.fdtDataStore.edit { prefs ->
            prefs[driveFolderUriKey] = uriString
            prefs[driveFolderNameKey] = displayName
        }
    }

    suspend fun clearDriveBackupFolder() {
        context.fdtDataStore.edit { prefs ->
            prefs.remove(driveFolderUriKey)
            prefs.remove(driveFolderNameKey)
        }
    }

    suspend fun saveProctorPresets(presets: List<ProctorPreset>) {
        val arr = JSONArray()
        presets.take(50).forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("materialLayer", p.materialLayer)
                    put("mdd", p.mdd)
                    put("omc", p.omc)
                    p.minCompactionPct?.let { put("minCompactionPct", it) }
                    put("labRef", p.labRef)
                }
            )
        }
        context.fdtDataStore.edit { prefs ->
            prefs[proctorPresetsKey] = arr.toString()
        }
    }

    suspend fun saveSandConeCalibrations(items: List<SandConeCalibration>) {
        val arr = JSONArray()
        items.take(30).forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("apparatusId", c.apparatusId)
                    put("sandBulkDensityGcc", c.sandBulkDensityGcc)
                    put("coneSandGrams", c.coneSandGrams)
                    put("calibratedDate", c.calibratedDate)
                    put("expiryDate", c.expiryDate)
                    put("notes", c.notes)
                }
            )
        }
        context.fdtDataStore.edit { prefs ->
            prefs[sandConeCalibrationsKey] = arr.toString()
        }
    }

    fun observeProjectSpecSummary(projectId: String): Flow<String?> {
        val key = stringPreferencesKey("project_spec_summary_$projectId")
        return context.fdtDataStore.data.map { prefs -> prefs[key] }
    }

    suspend fun saveProjectSpecSummary(projectId: String, summary: String) {
        val key = stringPreferencesKey("project_spec_summary_$projectId")
        context.fdtDataStore.edit { prefs ->
            prefs[key] = summary
        }
    }

    fun observeLastBackupAt(projectId: String): Flow<String?> {
        val key = stringPreferencesKey("project_last_backup_at_$projectId")
        return context.fdtDataStore.data.map { prefs -> prefs[key] }
    }

    fun observeLastBackupTarget(projectId: String): Flow<String?> {
        val key = stringPreferencesKey("project_last_backup_target_$projectId")
        return context.fdtDataStore.data.map { prefs -> prefs[key] }
    }

    fun observeLastBackupEpochMs(projectId: String): Flow<Long?> {
        val key = longPreferencesKey("project_last_backup_ms_$projectId")
        return context.fdtDataStore.data.map { prefs -> prefs[key] }
    }

    suspend fun saveLastBackupInfo(
        projectId: String,
        timestampDisplay: String,
        targetLabel: String,
        checksumSha256: String,
        epochMs: Long = System.currentTimeMillis()
    ) {
        val atKey = stringPreferencesKey("project_last_backup_at_$projectId")
        val targetKey = stringPreferencesKey("project_last_backup_target_$projectId")
        val sumKey = stringPreferencesKey("project_last_backup_sha_$projectId")
        val msKey = longPreferencesKey("project_last_backup_ms_$projectId")
        context.fdtDataStore.edit { prefs ->
            prefs[atKey] = timestampDisplay
            prefs[targetKey] = targetLabel
            prefs[sumKey] = checksumSha256
            prefs[msKey] = epochMs
        }
    }

    suspend fun clearAllProjectPreferences() {
        context.fdtDataStore.edit { prefs ->
            val keysToRemove = prefs.asMap().keys.filter { key ->
                key.name == selectedProjectKey.name ||
                    key.name.startsWith("project_spec_summary_") ||
                    key.name.startsWith("project_last_backup_")
            }
            keysToRemove.forEach { prefs.remove(it) }
        }
    }

    suspend fun clearAllPreferences() {
        context.fdtDataStore.edit { prefs -> prefs.clear() }
    }

    private fun decodeProctorPresets(raw: String?): List<ProctorPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mdd = o.optDouble("mdd", Double.NaN)
                    val omc = o.optDouble("omc", Double.NaN)
                    if (mdd.isNaN() || omc.isNaN()) continue
                    add(
                        ProctorPreset(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            materialLayer = o.optString("materialLayer"),
                            mdd = mdd,
                            omc = omc,
                            minCompactionPct = if (o.has("minCompactionPct")) o.optDouble("minCompactionPct") else null,
                            labRef = o.optString("labRef")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeSandConeCalibrations(raw: String?): List<SandConeCalibration> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val bulk = o.optDouble("sandBulkDensityGcc", Double.NaN)
                    val cone = o.optDouble("coneSandGrams", Double.NaN)
                    if (bulk.isNaN() || cone.isNaN()) continue
                    add(
                        SandConeCalibration(
                            id = o.optString("id"),
                            apparatusId = o.optString("apparatusId"),
                            sandBulkDensityGcc = bulk,
                            coneSandGrams = cone,
                            calibratedDate = o.optString("calibratedDate"),
                            expiryDate = o.optString("expiryDate"),
                            notes = o.optString("notes")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
