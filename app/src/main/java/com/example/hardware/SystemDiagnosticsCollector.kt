package com.example.hardware

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.example.service.JohfAccessibilityService

data class SystemDiagnosticsSnapshot(
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidVersion: String,
    val sdkInt: Int,
    val converterModel: String,
    val converterFirmware: String,
    val screenGeometry: ScreenGeometrySnapshot,
    val overlayPermissionGranted: Boolean,
    val accessibilityServiceEnabled: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val floatingBarRunning: Boolean
) {
    fun toKeyValueMap(): Map<String, String> = linkedMapOf(
        "manufacturer" to deviceManufacturer,
        "model" to deviceModel,
        "android" to "Android $androidVersion (API $sdkInt)",
        "converter" to converterModel,
        "firmware" to converterFirmware,
        "resolution" to "${screenGeometry.widthPx}x${screenGeometry.heightPx}",
        "aspectRatio" to screenGeometry.aspectRatioText,
        "refreshRateHz" to "%.1f".format(screenGeometry.refreshRateHz),
        "densityDpi" to screenGeometry.densityDpi.toString(),
        "overlayPermission" to overlayPermissionGranted.toString(),
        "accessibilityService" to accessibilityServiceEnabled.toString(),
        "batteryOptimizationIgnored" to batteryOptimizationIgnored.toString(),
        "floatingBarRunning" to floatingBarRunning.toString()
    )

    fun toContextPromptText(): String = toKeyValueMap().entries.joinToString("\n") { "${it.key}: ${it.value}" }
}

object SystemDiagnosticsCollector {

    fun collect(context: Context): SystemDiagnosticsSnapshot {
        val geometry = DisplayCoordinateMapper.captureGeometry(context)
        val overlayGranted = Settings.canDrawOverlays(context)
        val a11yEnabled = isAccessibilityEnabled(context)
        InputModeController.setAccessibilityConnected(a11yEnabled)

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoringBattery = pm.isIgnoringBatteryOptimizations(context.packageName)

        return SystemDiagnosticsSnapshot(
            deviceManufacturer = Build.MANUFACTURER,
            deviceModel = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            converterModel = "J O H F (J-JCHF-68S-A-94)",
            converterFirmware = "v1.2 / 1200 Serisi",
            screenGeometry = geometry,
            overlayPermissionGranted = overlayGranted,
            accessibilityServiceEnabled = a11yEnabled,
            batteryOptimizationIgnored = ignoringBattery,
            floatingBarRunning = InputModeController.state.value.floatingBarRunning
        )
    }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        if (JohfAccessibilityService.instance != null) return true
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabled.any {
            it.resolveInfo?.serviceInfo?.packageName == context.packageName &&
                it.resolveInfo?.serviceInfo?.name == JohfAccessibilityService::class.java.name
        }
    }
}
