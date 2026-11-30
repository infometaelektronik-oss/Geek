package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hardware.ChargeSpeedTier
import com.example.hardware.PowerTelemetrySnapshot
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.TelemetryMetricBox

@Composable
fun PowerDiagnosticsScreen(
    telemetry: PowerTelemetrySnapshot?,
    onRecordPowerDiagnostic: (String, String, String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    var lastTestTimestamp by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            val tier = telemetry?.speedTier ?: ChargeSpeedTier.DISCHARGING
            val tierColor = when (tier) {
                ChargeSpeedTier.FAST_PD_QC -> MaterialTheme.colorScheme.tertiary
                ChargeSpeedTier.STANDARD_USB -> MaterialTheme.colorScheme.primary
                ChargeSpeedTier.SLOW_CONVERTER_BOTTLENECK -> MaterialTheme.colorScheme.secondary
                ChargeSpeedTier.DISCHARGING -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            TacticalCard(accentColor = tierColor) {
                SectionHeader(
                    title = "Hizli Sarj Telemetrisi & Guc Tanisi",
                    subtitle = "Xiaomi Mi Pad 6 ve J-JCHF-68S-A-94 passthrough guc akisi olcumu",
                    icon = Icons.Default.Bolt,
                    tint = tierColor
                )

                if (telemetry == null) {
                    Text("BatteryManager telemetrisi okunuyor...", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val wattsProgress = (telemetry.wattageWatts / 33f).coerceIn(0f, 1f)
                        Canvas(modifier = Modifier.size(150.dp)) {
                            drawArc(
                                color = Color(0xFF1F2F4C),
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                style = Stroke(width = 18f, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = tierColor,
                                startAngle = 135f,
                                sweepAngle = 270f * wattsProgress,
                                useCenter = false,
                                style = Stroke(width = 18f, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${"%.1f".format(telemetry.wattageWatts)} W",
                                style = MaterialTheme.typography.headlineMedium,
                                color = tierColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "%${telemetry.levelPercent} • ${telemetry.statusText}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    StatusPill(
                        label = tier.label,
                        isPositive = tier == ChargeSpeedTier.FAST_PD_QC,
                        positiveColor = MaterialTheme.colorScheme.tertiary,
                        negativeColor = tierColor
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMetricBox(
                            label = "VOLTAJ",
                            value = "${"%.2f".format(telemetry.voltageMv / 1000f)} V (${telemetry.voltageMv}mV)",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMetricBox(
                            label = "AKIM (CURRENT)",
                            value = "${telemetry.currentNowMa} mA",
                            accent = tierColor,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMetricBox(
                            label = "SICAKLIK / SAGLIK",
                            value = "${"%.1f".format(telemetry.temperatureC)} °C • ${telemetry.healthText}",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMetricBox(
                            label = "KAYNAK / PORT",
                            value = telemetry.pluggedType,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Sysfs USB Tipi: ${telemetry.sysfsUsbType}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = telemetry.diagnosisSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Button(
                        onClick = {
                            val summary = "${"%.1f".format(telemetry.wattageWatts)}W (${telemetry.voltageMv}mV / ${telemetry.currentNowMa}mA) - ${tier.label}"
                            onRecordPowerDiagnostic("POWER", "INFO", "Hizli Sarj Tani Olcumu", summary)
                            lastTestTimestamp = summary
                            onNotify("Guc telemetri olcumu tani kayitlarina eklendi.")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_power_diagnosis_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sarj & Adaptor Tanisini Kaydet")
                    }

                    if (lastTestTimestamp != null) {
                        Text(
                            text = "Son Kaydedilen Olcum: $lastTestTimestamp",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }

        // Honest Kernel & Hardware Boundary Notice + Checklist
        item {
            TacticalCard(accentColor = MaterialTheme.colorScheme.primary) {
                SectionHeader(
                    title = "Donanim / Cekirdek (Kernel) Sinirlari & Cozum",
                    subtitle = "User-space Android uygulamasinin yapabilecekleri ve donanim sinirlari",
                    icon = Icons.Default.Info
                )
                Text(
                    text = "• Android user-space uygulamalari PMIC / USB-PD / Xiaomi Mi Turbo Charge cekirdek suruculerine dogrudan hizli sarj komutu yazamaz (bu protokoller USB-C CC1/CC2 pinleri uzerinden adaptor ve sarj entegresi arasinda donanim seviyesinde pazarlik edilir).\n" +
                        "• J-JCHF-68S-A-94 gibi donusturuculerin passthrough Type-C portunda yalnizca VBUS + GND (5V) hatti varsa ve CC pinleri gecirilmiyorsa, Xiaomi Mi Pad 6 adaptoru hizli sarj olarak algilayamaz (~5V/0.9A-1.5A sinirina duser).\n" +
                        "• Kesin Cozum: PD 3.0 destekli aktif bir USB-C OTG + PD Y-Splitter Hub kullanin ve once adaptoru hub'a, ardindan J-JCHF-68S-A-94'u veri portuna baglayin; yukaridaki canli Watt olcer PD el sikismasinin basarili olup olmadigini anlik dogrular.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            TacticalCard {
                SectionHeader(
                    title = "Kablo / Adaptor / Port Kontrol Listesi",
                    icon = Icons.Default.Cable
                )
                Text(
                    text = "1. Xiaomi 33W/67W orijinal USB-A -> Type-C kablosu yerine cift tarafi Type-C E-Marker kablo ile PD Hub kullanin.\n" +
                        "2. Yukaridaki Watt degeri 15W altindaysa once tableti dogrudan sarja takip baz Watt degerini olcun, sonra donusturucuyu araya ekleyin.\n" +
                        "3. Pil sicakligi 41 °C uzerine cikarsa HyperOS termal kisitlama ile akimi otomatik 1000 mA altina ceker.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
