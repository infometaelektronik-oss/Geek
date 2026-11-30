package com.example.data.local

import android.content.Context
import android.view.KeyEvent
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        GameProfileEntity::class,
        KeyMappingEntity::class,
        RecoilProfileEntity::class,
        FirmwarePackageEntity::class,
        DiagnosticLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameProfileDao(): GameProfileDao
    abstract fun keyMappingDao(): KeyMappingDao
    abstract fun recoilProfileDao(): RecoilProfileDao
    abstract fun firmwarePackageDao(): FirmwarePackageDao
    abstract fun diagnosticLogDao(): DiagnosticLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "johf_bridge_db"
                ).build().also { INSTANCE = it }
            }
        }

        suspend fun seedDefaultsIfEmpty(db: AppDatabase) {
            val profileDao = db.gameProfileDao()
            if (profileDao.countProfiles() == 0) {
                val deltaForceId = profileDao.insertProfile(
                    GameProfileEntity(
                        gameName = "Garena Delta Force",
                        packageName = "com.garena.game.df",
                        category = "Taktiksel FPS / Extraction",
                        description = "Xiaomi Mi Pad 6 (2880x1800 16:10) icin optimize edilmis ozel Garena Delta Force tus haritasi ve cok kademeli sekmeme egrisi.",
                        aimSensitivity = 1.45f,
                        adsSensitivity = 0.88f,
                        pollingRateHz = 500,
                        isDefault = true
                    )
                )

                val pubgId = profileDao.insertProfile(
                    GameProfileEntity(
                        gameName = "PUBG Mobile",
                        packageName = "com.tencent.ig",
                        category = "Battle Royale",
                        description = "J-JCHF-68S-A-94 v1.2/1200 standart PUBG Mobile tus haritasi (16:10 tablet olceklemesi duzeltilmis).",
                        aimSensitivity = 1.30f,
                        adsSensitivity = 0.82f,
                        pollingRateHz = 250,
                        isDefault = false
                    )
                )

                val codmId = profileDao.insertProfile(
                    GameProfileEntity(
                        gameName = "Call of Duty: Mobile",
                        packageName = "com.activision.callofduty.shooter",
                        category = "Arena FPS / BR",
                        description = "Yuksek hizli MP/BR fare takibi ve hizli nisangah gecisi profili.",
                        aimSensitivity = 1.55f,
                        adsSensitivity = 0.92f,
                        pollingRateHz = 500,
                        isDefault = false
                    )
                )

                val arenaId = profileDao.insertProfile(
                    GameProfileEntity(
                        gameName = "Arena Breakout",
                        packageName = "com.proximabeta.mf.uamo",
                        category = "Hardcore Extraction",
                        description = "Hassas egilme (Q/E), cantaya hizli erisim (Tab) ve tekli/seri atis sekmeme profili.",
                        aimSensitivity = 1.25f,
                        adsSensitivity = 0.78f,
                        pollingRateHz = 500,
                        isDefault = false
                    )
                )

                val keyDao = db.keyMappingDao()
                keyDao.insertMappings(buildDeltaForceMappings(deltaForceId))
                keyDao.insertMappings(buildPubgMappings(pubgId))
                keyDao.insertMappings(buildCodmMappings(codmId))
                keyDao.insertMappings(buildArenaMappings(arenaId))

                val recoilDao = db.recoilProfileDao()
                recoilDao.insertRecoils(
                    listOf(
                        RecoilProfileEntity(
                            profileId = deltaForceId,
                            weaponName = "CI-19 Assault Rifle",
                            verticalStrength = 6.8f,
                            horizontalDrift = -0.7f,
                            initialKickMs = 140,
                            tickIntervalMs = 16,
                            scope1x = 1.0f,
                            scope2x = 1.38f,
                            scope4x = 2.25f,
                            scope6x = 3.10f,
                            crouchMultiplier = 0.76f,
                            isEnabled = true
                        ),
                        RecoilProfileEntity(
                            profileId = deltaForceId,
                            weaponName = "M4A1 Tactical",
                            verticalStrength = 5.4f,
                            horizontalDrift = 0.4f,
                            initialKickMs = 110,
                            tickIntervalMs = 16,
                            scope1x = 1.0f,
                            scope2x = 1.32f,
                            scope4x = 2.05f,
                            scope6x = 2.85f,
                            crouchMultiplier = 0.78f,
                            isEnabled = true
                        ),
                        RecoilProfileEntity(
                            profileId = deltaForceId,
                            weaponName = "SG552 Carbine",
                            verticalStrength = 6.1f,
                            horizontalDrift = -0.3f,
                            initialKickMs = 125,
                            tickIntervalMs = 16,
                            scope1x = 1.0f,
                            scope2x = 1.35f,
                            scope4x = 2.15f,
                            scope6x = 2.95f,
                            crouchMultiplier = 0.75f,
                            isEnabled = true
                        ),
                        RecoilProfileEntity(
                            profileId = deltaForceId,
                            weaponName = "Vector SMG",
                            verticalStrength = 4.6f,
                            horizontalDrift = 0.9f,
                            initialKickMs = 85,
                            tickIntervalMs = 12,
                            scope1x = 1.0f,
                            scope2x = 1.28f,
                            scope4x = 1.90f,
                            scope6x = 2.40f,
                            crouchMultiplier = 0.80f,
                            isEnabled = true
                        ),
                        RecoilProfileEntity(
                            profileId = pubgId,
                            weaponName = "M416 (Comp + Vert)",
                            verticalStrength = 5.2f,
                            horizontalDrift = 0.2f,
                            initialKickMs = 120,
                            tickIntervalMs = 16,
                            scope1x = 1.0f,
                            scope2x = 1.35f,
                            scope4x = 2.20f,
                            scope6x = 3.10f,
                            crouchMultiplier = 0.74f,
                            isEnabled = true
                        ),
                        RecoilProfileEntity(
                            profileId = pubgId,
                            weaponName = "Beryl M762",
                            verticalStrength = 8.4f,
                            horizontalDrift = -0.5f,
                            initialKickMs = 155,
                            tickIntervalMs = 14,
                            scope1x = 1.0f,
                            scope2x = 1.42f,
                            scope4x = 2.40f,
                            scope6x = 3.30f,
                            crouchMultiplier = 0.72f,
                            isEnabled = true
                        ),
                        RecoilProfileEntity(
                            profileId = codmId,
                            weaponName = "BP50 / Grau 5.56",
                            verticalStrength = 4.2f,
                            horizontalDrift = 0.1f,
                            initialKickMs = 95,
                            tickIntervalMs = 16,
                            isEnabled = true
                        ),
                        RecoilProfileEntity(
                            profileId = arenaId,
                            weaponName = "FAL 7.62x51",
                            verticalStrength = 8.9f,
                            horizontalDrift = -0.8f,
                            initialKickMs = 170,
                            tickIntervalMs = 14,
                            isEnabled = true
                        )
                    )
                )
            }

            val fwDao = db.firmwarePackageDao()
            if (fwDao.countPackages() == 0) {
                fwDao.insertPackage(
                    FirmwarePackageEntity(
                        versionName = "v1.2 (1200-Stock)",
                        seriesCode = "J-JCHF-68S-A-94",
                        fileName = "johf_1200_v1.2_active.bin",
                        fileSizeBytes = 262_144L,
                        sha256 = "C8A4E910F4B2D7198A0E53F7128C4D9E610B3A7791445E2F90C11B7E2D8A1200",
                        crc32Hex = "94A11200",
                        magicHeader = "4A 4F 48 46 31 32 30 30",
                        slotName = "SLOT_A_ACTIVE",
                        status = "ACTIVE",
                        localPath = "internal://slot_a/v1.2_1200",
                        notes = "Fabrika cikis v1.2 / 1200 serisi aktif yuvasinda. Resmi OTA sunucusu kapali oldugu icin yerel yedekleme ve cevrimdisi paket modu etkindir."
                    )
                )
                fwDao.insertPackage(
                    FirmwarePackageEntity(
                        versionName = "v1.2-Backup (1200-Safe)",
                        seriesCode = "J-JCHF-68S-A-94",
                        fileName = "johf_1200_v1.2_rollback.bin",
                        fileSizeBytes = 262_144L,
                        sha256 = "C8A4E910F4B2D7198A0E53F7128C4D9E610B3A7791445E2F90C11B7E2D8A1200",
                        crc32Hex = "94A11200",
                        magicHeader = "4A 4F 48 46 31 32 30 30",
                        slotName = "SLOT_B_ROLLBACK",
                        status = "ROLLBACK_READY",
                        localPath = "internal://slot_b/v1.2_1200_safe",
                        notes = "Kurtarma / geri alma (rollback) yuvasina kilitli guvenli kopya."
                    )
                )
            }

            val logDao = db.diagnosticLogDao()
            if (logDao.getRecentLogsSnapshot().isEmpty()) {
                logDao.insertLog(
                    DiagnosticLogEntity(
                        category = "FIRMWARE",
                        severity = "WARN",
                        title = "Resmi OTA Sunucusu Cevrimdisi",
                        details = "J-JCHF-68S-A-94 (v1.2 / 1200) icin harici guncelleme sunucusu erisilemez durumda; yerel cevrimdisi paket + rollback motoru aktif edildi."
                    )
                )
                logDao.insertLog(
                    DiagnosticLogEntity(
                        category = "OVERLAY",
                        severity = "INFO",
                        title = "Xiaomi Mi Pad 6 Profili Yuklendi",
                        details = "16:10 genis ekran koordinat normalizasyonu, HyperOS arka plan watchdog ve F5/Ctrl+F5 mod gecis motoru hazir."
                    )
                )
            }
        }

        fun buildDeltaForceMappings(profileId: Long): List<KeyMappingEntity> = listOf(
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_W, keyLabel = "WASD", actionName = "Hareket Joystick", normX = 0.16f, normY = 0.72f, radiusDp = 46f, triggerMode = "JOYSTICK_WASD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_Q, keyLabel = "Q", actionName = "Sola Egil", normX = 0.12f, normY = 0.42f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_E, keyLabel = "E", actionName = "Saga Egil", normX = 0.20f, normY = 0.42f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_R, keyLabel = "R", actionName = "Sarjor", normX = 0.76f, normY = 0.85f, radiusDp = 28f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_F, keyLabel = "F", actionName = "Etkilesim / Loot", normX = 0.67f, normY = 0.52f, radiusDp = 28f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_G, keyLabel = "G", actionName = "Taktik Ekipman", normX = 0.64f, normY = 0.86f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_V, keyLabel = "V", actionName = "Operator Yetenegi", normX = 0.71f, normY = 0.74f, radiusDp = 28f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_C, keyLabel = "C", actionName = "Comel", normX = 0.87f, normY = 0.86f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_Z, keyLabel = "Z", actionName = "Yere Yat", normX = 0.93f, normY = 0.86f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_SPACE, keyLabel = "SPC", actionName = "Zipla / Tirman", normX = 0.93f, normY = 0.70f, radiusDp = 30f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, keyLabel = "SHF", actionName = "Taktik Kosu", normX = 0.16f, normY = 0.56f, radiusDp = 24f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_TAB, keyLabel = "TAB", actionName = "Sirt Cantasi", normX = 0.08f, normY = 0.88f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_M, keyLabel = "M", actionName = "Taktik Harita", normX = 0.90f, normY = 0.16f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_4, keyLabel = "4", actionName = "Ilk Yardim", normX = 0.56f, normY = 0.88f, radiusDp = 24f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_1, keyLabel = "LMB", actionName = "Ates Et (Sekmeme)", normX = 0.84f, normY = 0.74f, radiusDp = 34f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_2, keyLabel = "RMB", actionName = "Nisangah (ADS)", normX = 0.92f, normY = 0.52f, radiusDp = 30f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_ALT_LEFT, keyLabel = "ALT", actionName = "Serbest Bakis", normX = 0.78f, normY = 0.34f, radiusDp = 26f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_0, keyLabel = "AIM", actionName = "Fare Nisangah Alani", normX = 0.62f, normY = 0.44f, radiusDp = 38f, triggerMode = "MOUSE_AIM")
        )

        private fun buildPubgMappings(profileId: Long): List<KeyMappingEntity> = listOf(
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_W, keyLabel = "WASD", actionName = "Hareket", normX = 0.17f, normY = 0.74f, radiusDp = 44f, triggerMode = "JOYSTICK_WASD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_Q, keyLabel = "Q", actionName = "Sola Yat", normX = 0.12f, normY = 0.40f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_E, keyLabel = "E", actionName = "Saga Yat", normX = 0.21f, normY = 0.40f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_R, keyLabel = "R", actionName = "Sarjor", normX = 0.75f, normY = 0.86f, radiusDp = 28f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_1, keyLabel = "LMB", actionName = "Ates Et", normX = 0.85f, normY = 0.75f, radiusDp = 34f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_2, keyLabel = "RMB", actionName = "Durbun", normX = 0.92f, normY = 0.54f, radiusDp = 30f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_0, keyLabel = "AIM", actionName = "Fare Bakisi", normX = 0.62f, normY = 0.46f, radiusDp = 38f, triggerMode = "MOUSE_AIM")
        )

        private fun buildCodmMappings(profileId: Long): List<KeyMappingEntity> = listOf(
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_W, keyLabel = "WASD", actionName = "Hareket", normX = 0.16f, normY = 0.74f, radiusDp = 44f, triggerMode = "JOYSTICK_WASD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_R, keyLabel = "R", actionName = "Sarjor", normX = 0.76f, normY = 0.86f, radiusDp = 28f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_C, keyLabel = "C", actionName = "Kay / Comel", normX = 0.87f, normY = 0.86f, radiusDp = 28f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_1, keyLabel = "LMB", actionName = "Ates", normX = 0.85f, normY = 0.72f, radiusDp = 34f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_2, keyLabel = "RMB", actionName = "ADS", normX = 0.92f, normY = 0.52f, radiusDp = 30f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_0, keyLabel = "AIM", actionName = "Fare Bakisi", normX = 0.64f, normY = 0.45f, radiusDp = 38f, triggerMode = "MOUSE_AIM")
        )

        private fun buildArenaMappings(profileId: Long): List<KeyMappingEntity> = listOf(
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_W, keyLabel = "WASD", actionName = "Hareket", normX = 0.16f, normY = 0.74f, radiusDp = 44f, triggerMode = "JOYSTICK_WASD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_Q, keyLabel = "Q", actionName = "Sola Egil", normX = 0.11f, normY = 0.44f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_E, keyLabel = "E", actionName = "Saga Egil", normX = 0.19f, normY = 0.44f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_TAB, keyLabel = "TAB", actionName = "Envanter", normX = 0.08f, normY = 0.86f, radiusDp = 26f, triggerMode = "TAP"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_1, keyLabel = "LMB", actionName = "Ates", normX = 0.84f, normY = 0.74f, radiusDp = 34f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_2, keyLabel = "RMB", actionName = "ADS", normX = 0.92f, normY = 0.52f, radiusDp = 30f, triggerMode = "HOLD"),
            KeyMappingEntity(profileId = profileId, keyCode = KeyEvent.KEYCODE_0, keyLabel = "AIM", actionName = "Fare Bakisi", normX = 0.62f, normY = 0.45f, radiusDp = 38f, triggerMode = "MOUSE_AIM")
        )
    }
}
