package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "game_profiles")
data class GameProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gameName: String,
    val packageName: String,
    val category: String,
    val description: String,
    val aimSensitivity: Float,
    val adsSensitivity: Float,
    val pollingRateHz: Int,
    val targetAspectRatio: String = "16:10 (Mi Pad 6)",
    val isDefault: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "key_mappings",
    foreignKeys = [
        ForeignKey(
            entity = GameProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class KeyMappingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val keyCode: Int,
    val keyLabel: String,
    val actionName: String,
    val normX: Float,
    val normY: Float,
    val radiusDp: Float = 28f,
    val triggerMode: String = "TAP", // TAP, HOLD, JOYSTICK_WASD, MOUSE_AIM
    val macroDelayMs: Int = 0
)

@Entity(
    tableName = "recoil_profiles",
    foreignKeys = [
        ForeignKey(
            entity = GameProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class RecoilProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val weaponName: String,
    val verticalStrength: Float,   // Normalized screen pull per 100ms (0.0f .. 20.0f)
    val horizontalDrift: Float,    // -10.0f .. +10.0f
    val initialKickMs: Int,        // Duration of first-shot burst boost
    val tickIntervalMs: Int,       // Compensation tick period (8ms - 50ms)
    val scope1x: Float = 1.0f,
    val scope2x: Float = 1.35f,
    val scope4x: Float = 2.15f,
    val scope6x: Float = 2.95f,
    val crouchMultiplier: Float = 0.78f,
    val isEnabled: Boolean = true
)

@Entity(tableName = "firmware_packages")
data class FirmwarePackageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val versionName: String,
    val seriesCode: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val sha256: String,
    val crc32Hex: String,
    val magicHeader: String,
    val slotName: String,          // SLOT_A_ACTIVE, SLOT_B_ROLLBACK, STAGED_OFFLINE
    val status: String,            // ACTIVE, ROLLBACK_READY, STAGED, VERIFIED
    val localPath: String,
    val notes: String,
    val importedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "diagnostic_logs")
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val category: String,          // MODE, OVERLAY, FIRMWARE, ADB, POWER, AI
    val severity: String,          // INFO, WARN, ERROR, OK
    val title: String,
    val details: String
)
