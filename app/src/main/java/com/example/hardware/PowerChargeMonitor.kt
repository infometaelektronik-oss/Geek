package com.example.hardware

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

enum class ChargeSpeedTier(val label: String) {
    FAST_PD_QC("Hizli Sarj Algilandi (PD / QC)"),
    STANDARD_USB("Standart Sarj (5V / ~1.5-2A)"),
    SLOW_CONVERTER_BOTTLENECK("Yavas Sarj / Donusturucu Darbogazi"),
    DISCHARGING("Desarj (Pil Kullaniliyor)")
}

data class PowerTelemetrySnapshot(
    val levelPercent: Int,
    val voltageMv: Int,
    val currentNowMa: Int,
    val wattageWatts: Float,
    val temperatureC: Float,
    val pluggedType: String,
    val statusText: String,
    val healthText: String,
    val technology: String,
    val chargeCounterMah: Float,
    val speedTier: ChargeSpeedTier,
    val sysfsUsbType: String,
    val diagnosisSummary: String,
    val timestampMs: Long = System.currentTimeMillis()
)

object PowerChargeMonitor {

    fun observeTelemetry(context: Context): Flow<PowerTelemetrySnapshot> = callbackFlow {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

        fun emitSnapshot(intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                ?: batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
            val percent = ((level * 100f) / scale).toInt().coerceIn(0, 100)

            val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
            val rawCurrentUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            // Some Android kernels report microamps, others milliamps; normalize safely
            val currentMa = if (abs(rawCurrentUa) > 25_000) rawCurrentUa / 1000 else rawCurrentUa
            val absCurrentMa = abs(currentMa)

            val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
            val tempC = tempTenths / 10f

            val statusInt = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                ?: BatteryManager.BATTERY_STATUS_UNKNOWN
            val isCharging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING ||
                statusInt == BatteryManager.BATTERY_STATUS_FULL

            val pluggedInt = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val pluggedText = when (pluggedInt) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC / PD Adaptor"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB Host / Donusturucu"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Kablosuz"
                else -> "Takili Degil"
            }

            val statusText = when (statusInt) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Sarj Oluyor"
                BatteryManager.BATTERY_STATUS_FULL -> "Tam Dolu"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Desarj"
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Sarj Olmuyor"
                else -> "Bilinmiyor"
            }

            val healthInt = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
                ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
            val healthText = when (healthInt) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Iyi"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Asiri Sicak"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Zayif / Omru Dolmus"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Yuksek Voltaj"
                BatteryManager.BATTERY_HEALTH_COLD -> "Soguk"
                else -> "Normal"
            }

            val chargeCounterUah = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            val chargeCounterMah = if (chargeCounterUah > 0) chargeCounterUah / 1000f else 0f

            val watts = (voltageMv / 1000f) * (absCurrentMa / 1000f)

            val tier = when {
                !isCharging && pluggedInt == 0 -> ChargeSpeedTier.DISCHARGING
                watts >= 14.5f || absCurrentMa >= 2600 -> ChargeSpeedTier.FAST_PD_QC
                watts >= 7.5f || absCurrentMa >= 1400 -> ChargeSpeedTier.STANDARD_USB
                else -> ChargeSpeedTier.SLOW_CONVERTER_BOTTLENECK
            }

            val sysfsUsbType = readSysfsFirstAvailable(
                listOf(
                    "/sys/class/power_supply/usb/real_type",
                    "/sys/class/power_supply/usb/type",
                    "/sys/class/power_supply/battery/charge_type"
                )
            ) ?: "Kisitli (User-space sysfs kapali)"

            val diagnosis = when (tier) {
                ChargeSpeedTier.FAST_PD_QC ->
                    "Hizli sarj aktif (${"%.1f".format(watts)} W). Adaptor ve kablo PD/QC el sikismasini basariyla tamamladi."
                ChargeSpeedTier.STANDARD_USB ->
                    "Standart ~5V/1.8A sarj (${"%.1f".format(watts)} W). Xiaomi Mi Turbo / 33W PD tetiklenmedi: donusturucu passthrough portu veya E-Marker kablo CC hatti eksik olabilir."
                ChargeSpeedTier.SLOW_CONVERTER_BOTTLENECK ->
                    "Dusuk guc (${"%.1f".format(watts)} W). J-JCHF-68S-A-94 USB passthrough portu PD CC1/CC2 pinlerini iletmiyorsa tablet 5V/0.5A-0.9A guvenli moda duser."
                ChargeSpeedTier.DISCHARGING ->
                    "Harici guc kaynagi bagli degil. Donusturucu OTG modu tablet pilinden guc cekebilir."
            }

            trySend(
                PowerTelemetrySnapshot(
                    levelPercent = percent,
                    voltageMv = voltageMv,
                    currentNowMa = currentMa,
                    wattageWatts = watts,
                    temperatureC = tempC,
                    pluggedType = pluggedText,
                    statusText = statusText,
                    healthText = healthText,
                    technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-Po",
                    chargeCounterMah = chargeCounterMah,
                    speedTier = tier,
                    sysfsUsbType = sysfsUsbType,
                    diagnosisSummary = diagnosis
                )
            )
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                emitSnapshot(intent)
            }
        }

        val stickyIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        emitSnapshot(stickyIntent)

        val poller = launch {
            while (isActive) {
                delay(2000L)
                val latest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(null, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    context.registerReceiver(null, filter)
                }
                emitSnapshot(latest)
            }
        }

        awaitClose {
            poller.cancel()
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    private fun readSysfsFirstAvailable(paths: List<String>): String? {
        for (path in paths) {
            try {
                val f = File(path)
                if (f.exists() && f.canRead()) {
                    val value = f.readText().trim()
                    if (value.isNotEmpty()) return "$value ($path)"
                }
            } catch (_: Exception) {
            }
        }
        return null
    }
}
