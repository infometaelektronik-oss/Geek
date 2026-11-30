package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.AppDatabase
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.FirmwarePackageEntity
import com.example.data.local.GameProfileEntity
import com.example.data.local.KeyMappingEntity
import com.example.data.local.RecoilProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipInputStream

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "johf_prefs")

data class UserPrefs(
    val floatingBarDesired: Boolean = false,
    val watchdogEnabled: Boolean = true,
    val miPad144HzSync: Boolean = true,
    val activeProfileId: Long = 1L,
    val f5GlobalHotkeyEnabled: Boolean = true
)

data class PackageInspectionResult(
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val crc32Hex: String,
    val magicHeaderHex: String,
    val isZipOrApk: Boolean,
    val zipEntryCount: Int,
    val dexFiles: List<String>,
    val nativeLibs: List<String>,
    val hasManifest: Boolean,
    val summaryNotes: String
)

class ConverterRepository(
    private val context: Context,
    private val db: AppDatabase
) {
    private object PrefKeys {
        val FLOATING_BAR = booleanPreferencesKey("floating_bar_desired")
        val WATCHDOG = booleanPreferencesKey("watchdog_enabled")
        val MIPAD_144HZ = booleanPreferencesKey("mipad_144hz_sync")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val F5_HOTKEY = booleanPreferencesKey("f5_global_hotkey")
    }

    val userPrefs: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        UserPrefs(
            floatingBarDesired = prefs[PrefKeys.FLOATING_BAR] ?: false,
            watchdogEnabled = prefs[PrefKeys.WATCHDOG] ?: true,
            miPad144HzSync = prefs[PrefKeys.MIPAD_144HZ] ?: true,
            activeProfileId = prefs[PrefKeys.ACTIVE_PROFILE_ID] ?: 1L,
            f5GlobalHotkeyEnabled = prefs[PrefKeys.F5_HOTKEY] ?: true
        )
    }

    val profiles: Flow<List<GameProfileEntity>> = db.gameProfileDao().observeAllProfiles()
    val firmwarePackages: Flow<List<FirmwarePackageEntity>> = db.firmwarePackageDao().observeAllPackages()
    val diagnosticLogs: Flow<List<DiagnosticLogEntity>> = db.diagnosticLogDao().observeRecentLogs()

    fun observeMappings(profileId: Long): Flow<List<KeyMappingEntity>> =
        db.keyMappingDao().observeMappingsForProfile(profileId)

    fun observeRecoilProfiles(profileId: Long): Flow<List<RecoilProfileEntity>> =
        db.recoilProfileDao().observeRecoilForProfile(profileId)

    suspend fun ensureSeeded() {
        withContext(Dispatchers.IO) {
            AppDatabase.seedDefaultsIfEmpty(db)
            val all = db.gameProfileDao().getAllProfilesSnapshot()
            val prefs = userPrefs.first()
            if (all.isNotEmpty() && all.none { it.id == prefs.activeProfileId }) {
                setActiveProfileId(all.first().id)
            }
        }
    }

    suspend fun setFloatingBarDesired(enabled: Boolean) {
        context.dataStore.edit { it[PrefKeys.FLOATING_BAR] = enabled }
    }

    suspend fun setWatchdogEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PrefKeys.WATCHDOG] = enabled }
    }

    suspend fun setMiPad144HzSync(enabled: Boolean) {
        context.dataStore.edit { it[PrefKeys.MIPAD_144HZ] = enabled }
    }

    suspend fun setActiveProfileId(profileId: Long) {
        context.dataStore.edit { it[PrefKeys.ACTIVE_PROFILE_ID] = profileId }
    }

    suspend fun setF5GlobalHotkeyEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PrefKeys.F5_HOTKEY] = enabled }
    }

    suspend fun addLog(category: String, severity: String, title: String, details: String) {
        withContext(Dispatchers.IO) {
            db.diagnosticLogDao().insertLog(
                DiagnosticLogEntity(
                    category = category,
                    severity = severity,
                    title = title,
                    details = details
                )
            )
        }
    }

    suspend fun clearLogs() {
        withContext(Dispatchers.IO) {
            db.diagnosticLogDao().clearLogs()
        }
    }

    suspend fun createGameProfile(
        gameName: String,
        packageName: String,
        category: String,
        description: String,
        aimSensitivity: Float,
        adsSensitivity: Float,
        pollingRateHz: Int
    ): Long = withContext(Dispatchers.IO) {
        val id = db.gameProfileDao().insertProfile(
            GameProfileEntity(
                gameName = gameName,
                packageName = packageName,
                category = category,
                description = description,
                aimSensitivity = aimSensitivity,
                adsSensitivity = adsSensitivity,
                pollingRateHz = pollingRateHz,
                isDefault = false
            )
        )
        db.keyMappingDao().insertMappings(AppDatabase.buildDeltaForceMappings(id))
        db.recoilProfileDao().insertRecoil(
            RecoilProfileEntity(
                profileId = id,
                weaponName = "$gameName Standart Silah",
                verticalStrength = 5.5f,
                horizontalDrift = 0.0f,
                initialKickMs = 120,
                tickIntervalMs = 16
            )
        )
        setActiveProfileId(id)
        id
    }

    suspend fun updateProfile(profile: GameProfileEntity) {
        withContext(Dispatchers.IO) {
            db.gameProfileDao().updateProfile(profile.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun upsertKeyMapping(mapping: KeyMappingEntity) {
        withContext(Dispatchers.IO) {
            if (mapping.id == 0L) {
                db.keyMappingDao().insertMapping(mapping)
            } else {
                db.keyMappingDao().updateMapping(mapping)
            }
        }
    }

    suspend fun deleteKeyMapping(id: Long) {
        withContext(Dispatchers.IO) {
            db.keyMappingDao().deleteMappingById(id)
        }
    }

    suspend fun resetProfileMappingsToDeltaForceTemplate(profileId: Long) {
        withContext(Dispatchers.IO) {
            db.keyMappingDao().deleteMappingsForProfile(profileId)
            db.keyMappingDao().insertMappings(AppDatabase.buildDeltaForceMappings(profileId))
        }
    }

    suspend fun upsertRecoilProfile(recoil: RecoilProfileEntity) {
        withContext(Dispatchers.IO) {
            if (recoil.id == 0L) {
                db.recoilProfileDao().insertRecoil(recoil)
            } else {
                db.recoilProfileDao().updateRecoil(recoil)
            }
        }
    }

    suspend fun deleteRecoilProfile(id: Long) {
        withContext(Dispatchers.IO) {
            db.recoilProfileDao().deleteRecoilById(id)
        }
    }

    suspend fun inspectAndStageLocalPackage(uri: Uri): PackageInspectionResult =
        withContext(Dispatchers.IO) {
            val fileName = resolveDisplayName(uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Secilen dosya okunamadi.")

            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val sha256 = digest.joinToString("") { "%02X".format(it) }
            val crc = CRC32().apply { update(bytes) }.value
            val crcHex = "%08X".format(crc)
            val magic = bytes.take(8).joinToString(" ") { "%02X".format(it) }

            val isZip = bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() &&
                bytes[1] == 0x4B.toByte()

            var entryCount = 0
            val dexFiles = mutableListOf<String>()
            val nativeLibs = mutableListOf<String>()
            var hasManifest = false

            if (isZip) {
                ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        entryCount++
                        val name = entry.name
                        if (name.endsWith(".dex")) dexFiles.add(name)
                        if (name.startsWith("lib/") && name.endsWith(".so")) nativeLibs.add(name)
                        if (name == "AndroidManifest.xml") hasManifest = true
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            val slotsDir = File(context.filesDir, "firmware_slots").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val stagedFile = File(slotsDir, safeName)
            stagedFile.writeBytes(bytes)

            val notes = buildString {
                if (isZip && hasManifest) {
                    append("APK/ZIP Paketi dogrulandi: $entryCount girdi, ${dexFiles.size} DEX, ${nativeLibs.size} native .so.")
                } else if (isZip) {
                    append("ZIP arsivi dogrulandi: $entryCount girdi.")
                } else {
                    append("Ham firmware ikili dosyasi (.bin/.dfu) dogrulandi. Magic: $magic")
                }
            }

            db.firmwarePackageDao().insertPackage(
                FirmwarePackageEntity(
                    versionName = if (fileName.contains("1200")) "v1.2-Local ($fileName)" else "Yerel Paket ($fileName)",
                    seriesCode = "J-JCHF-68S-A-94",
                    fileName = fileName,
                    fileSizeBytes = bytes.size.toLong(),
                    sha256 = sha256,
                    crc32Hex = crcHex,
                    magicHeader = magic,
                    slotName = "STAGED_OFFLINE",
                    status = "STAGED",
                    localPath = stagedFile.absolutePath,
                    notes = notes
                )
            )

            addLog("FIRMWARE", "OK", "Yerel Paket Incelendi: $fileName", notes)

            PackageInspectionResult(
                fileName = fileName,
                sizeBytes = bytes.size.toLong(),
                sha256 = sha256,
                crc32Hex = crcHex,
                magicHeaderHex = magic,
                isZipOrApk = isZip,
                zipEntryCount = entryCount,
                dexFiles = dexFiles.take(12),
                nativeLibs = nativeLibs.take(20),
                hasManifest = hasManifest,
                summaryNotes = notes
            )
        }

    suspend fun activateStagedFirmware(pkgId: Long) {
        withContext(Dispatchers.IO) {
            val all = db.firmwarePackageDao().getAllPackagesSnapshot()
            val target = all.firstOrNull { it.id == pkgId } ?: return@withContext
            all.forEach { existing ->
                when {
                    existing.id == target.id -> db.firmwarePackageDao().updatePackage(
                        existing.copy(slotName = "SLOT_A_ACTIVE", status = "ACTIVE")
                    )
                    existing.slotName == "SLOT_A_ACTIVE" -> db.firmwarePackageDao().updatePackage(
                        existing.copy(slotName = "SLOT_B_ROLLBACK", status = "ROLLBACK_READY")
                    )
                }
            }
            addLog(
                "FIRMWARE",
                "OK",
                "Cevrimdisi Yuvaya Yazma Hazir: ${target.versionName}",
                "Slot A aktiflestirildi, onceki aktif surum Slot B rollback yuvasina korundu."
            )
        }
    }

    suspend fun rollbackToSafeV12() {
        withContext(Dispatchers.IO) {
            val all = db.firmwarePackageDao().getAllPackagesSnapshot()
            val rollbackSlot = all.firstOrNull { it.slotName == "SLOT_B_ROLLBACK" }
                ?: all.firstOrNull { it.versionName.contains("1200") }
                ?: return@withContext

            all.forEach { existing ->
                when {
                    existing.id == rollbackSlot.id -> db.firmwarePackageDao().updatePackage(
                        existing.copy(slotName = "SLOT_A_ACTIVE", status = "ACTIVE")
                    )
                    existing.slotName == "SLOT_A_ACTIVE" -> db.firmwarePackageDao().updatePackage(
                        existing.copy(slotName = "SLOT_B_ROLLBACK", status = "ROLLBACK_READY")
                    )
                }
            }
            addLog(
                "FIRMWARE",
                "WARN",
                "Rollback Tamamlandi: ${rollbackSlot.versionName}",
                "Guvenli v1.2 / 1200 yuvasi Slot A olarak geri yuklendi."
            )
        }
    }

    suspend fun exportFullSupportBundleJson(diagnosticsSnapshot: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val profilesList = db.gameProfileDao().getAllProfilesSnapshot()
            val mappingsList = db.keyMappingDao().getAllMappingsSnapshot()
            val recoilList = db.recoilProfileDao().getAllRecoilSnapshot()
            val logsList = db.diagnosticLogDao().getRecentLogsSnapshot()
            val fwList = db.firmwarePackageDao().getAllPackagesSnapshot()

            val root = JSONObject().apply {
                put("schemaVersion", 1)
                put("exportedAt", System.currentTimeMillis())
                put("converterModel", "J O H F / J-JCHF-68S-A-94")
                put("firmwareSeries", "v1.2 / 1200")

                val diagObj = JSONObject()
                diagnosticsSnapshot.forEach { (k, v) -> diagObj.put(k, v) }
                put("deviceDiagnostics", diagObj)

                val profilesArr = JSONArray()
                profilesList.forEach { p ->
                    val pObj = JSONObject().apply {
                        put("id", p.id)
                        put("gameName", p.gameName)
                        put("packageName", p.packageName)
                        put("category", p.category)
                        put("description", p.description)
                        put("aimSensitivity", p.aimSensitivity.toDouble())
                        put("adsSensitivity", p.adsSensitivity.toDouble())
                        put("pollingRateHz", p.pollingRateHz)
                        put("targetAspectRatio", p.targetAspectRatio)
                        put("isDefault", p.isDefault)
                    }
                    val pMaps = JSONArray()
                    mappingsList.filter { it.profileId == p.id }.forEach { m ->
                        pMaps.put(JSONObject().apply {
                            put("keyCode", m.keyCode)
                            put("keyLabel", m.keyLabel)
                            put("actionName", m.actionName)
                            put("normX", m.normX.toDouble())
                            put("normY", m.normY.toDouble())
                            put("radiusDp", m.radiusDp.toDouble())
                            put("triggerMode", m.triggerMode)
                            put("macroDelayMs", m.macroDelayMs)
                        })
                    }
                    pObj.put("mappings", pMaps)

                    val pRecoils = JSONArray()
                    recoilList.filter { it.profileId == p.id }.forEach { r ->
                        pRecoils.put(JSONObject().apply {
                            put("weaponName", r.weaponName)
                            put("verticalStrength", r.verticalStrength.toDouble())
                            put("horizontalDrift", r.horizontalDrift.toDouble())
                            put("initialKickMs", r.initialKickMs)
                            put("tickIntervalMs", r.tickIntervalMs)
                            put("scope1x", r.scope1x.toDouble())
                            put("scope2x", r.scope2x.toDouble())
                            put("scope4x", r.scope4x.toDouble())
                            put("scope6x", r.scope6x.toDouble())
                            put("crouchMultiplier", r.crouchMultiplier.toDouble())
                            put("isEnabled", r.isEnabled)
                        })
                    }
                    pObj.put("recoilProfiles", pRecoils)
                    profilesArr.put(pObj)
                }
                put("profiles", profilesArr)

                val fwArr = JSONArray()
                fwList.forEach { fw ->
                    fwArr.put(JSONObject().apply {
                        put("versionName", fw.versionName)
                        put("seriesCode", fw.seriesCode)
                        put("fileName", fw.fileName)
                        put("sha256", fw.sha256)
                        put("slotName", fw.slotName)
                        put("status", fw.status)
                    })
                }
                put("firmwareSlots", fwArr)

                val logsArr = JSONArray()
                logsList.forEach { l ->
                    logsArr.put(JSONObject().apply {
                        put("timestamp", l.timestamp)
                        put("category", l.category)
                        put("severity", l.severity)
                        put("title", l.title)
                        put("details", l.details)
                    })
                }
                put("diagnosticLogs", logsArr)
            }
            root.toString(2)
        }

    suspend fun importProfilesFromJson(jsonText: String): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(jsonText)
        val profilesArr = root.getJSONArray("profiles")
        var importedCount = 0
        for (i in 0 until profilesArr.length()) {
            val pObj = profilesArr.getJSONObject(i)
            val newId = db.gameProfileDao().insertProfile(
                GameProfileEntity(
                    gameName = pObj.getString("gameName"),
                    packageName = pObj.optString("packageName", "com.custom.game"),
                    category = pObj.optString("category", "Custom"),
                    description = pObj.optString("description", "JSON yedekten geri yuklendi"),
                    aimSensitivity = pObj.optDouble("aimSensitivity", 1.3).toFloat(),
                    adsSensitivity = pObj.optDouble("adsSensitivity", 0.85).toFloat(),
                    pollingRateHz = pObj.optInt("pollingRateHz", 500),
                    targetAspectRatio = pObj.optString("targetAspectRatio", "16:10 (Mi Pad 6)"),
                    isDefault = false
                )
            )
            val mapsArr = pObj.optJSONArray("mappings")
            if (mapsArr != null) {
                val list = mutableListOf<KeyMappingEntity>()
                for (j in 0 until mapsArr.length()) {
                    val m = mapsArr.getJSONObject(j)
                    list.add(
                        KeyMappingEntity(
                            profileId = newId,
                            keyCode = m.getInt("keyCode"),
                            keyLabel = m.getString("keyLabel"),
                            actionName = m.getString("actionName"),
                            normX = m.getDouble("normX").toFloat(),
                            normY = m.getDouble("normY").toFloat(),
                            radiusDp = m.optDouble("radiusDp", 28.0).toFloat(),
                            triggerMode = m.optString("triggerMode", "TAP"),
                            macroDelayMs = m.optInt("macroDelayMs", 0)
                        )
                    )
                }
                db.keyMappingDao().insertMappings(list)
            }
            val recArr = pObj.optJSONArray("recoilProfiles")
            if (recArr != null) {
                val rList = mutableListOf<RecoilProfileEntity>()
                for (k in 0 until recArr.length()) {
                    val r = recArr.getJSONObject(k)
                    rList.add(
                        RecoilProfileEntity(
                            profileId = newId,
                            weaponName = r.getString("weaponName"),
                            verticalStrength = r.getDouble("verticalStrength").toFloat(),
                            horizontalDrift = r.optDouble("horizontalDrift", 0.0).toFloat(),
                            initialKickMs = r.optInt("initialKickMs", 120),
                            tickIntervalMs = r.optInt("tickIntervalMs", 16),
                            scope1x = r.optDouble("scope1x", 1.0).toFloat(),
                            scope2x = r.optDouble("scope2x", 1.35).toFloat(),
                            scope4x = r.optDouble("scope4x", 2.15).toFloat(),
                            scope6x = r.optDouble("scope6x", 2.95).toFloat(),
                            crouchMultiplier = r.optDouble("crouchMultiplier", 0.78).toFloat(),
                            isEnabled = r.optBoolean("isEnabled", true)
                        )
                    )
                }
                db.recoilProfileDao().insertRecoils(rList)
            }
            importedCount++
        }
        addLog("BACKUP", "OK", "Yedek Geri Yuklendi", "$importedCount oyun profili basariyla ice aktarildi.")
        importedCount
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment ?: "firmware_package.bin"
    }
}
