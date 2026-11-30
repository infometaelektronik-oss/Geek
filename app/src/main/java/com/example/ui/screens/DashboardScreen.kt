package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.UserPrefs
import com.example.hardware.ConverterInputMode
import com.example.hardware.InputModeState
import com.example.hardware.SystemDiagnosticsSnapshot
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.TelemetryMetricBox

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    inputModeState: InputModeState,
    diagnostics: SystemDiagnosticsSnapshot,
    userPrefs: UserPrefs,
    onToggleF5Mode: () -> Unit,
    onToggleFloatingBar: (Boolean) -> Unit,
    onToggleWatchdog: (Boolean) -> Unit,
    onToggleMiPad144Hz: (Boolean) -> Unit,
    onToggleNoRecoil: (Boolean) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onNavigateToKeymap: () -> Unit
) {
    val context = LocalContext.current

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleFloatingBar(true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(MaterialTheme.shapes.large),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_converter_hero),
                        contentDescription = "JOHF J-JCHF-68S-A-94 ve Xiaomi Mi Pad 6 donanim koprusu",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x55060E19),
                                        Color(0xEE060E19)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = "J-JCHF-68S-A-94 • v1.2/1200",
                                isPositive = true,
                                positiveColor = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = onRefreshDiagnostics,
                                modifier = Modifier.testTag("refresh_diagnostics_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Tanilari yenile",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "JOHF Bridge Kontrol Merkezi",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${diagnostics.deviceManufacturer} ${diagnostics.deviceModel} • ${diagnostics.screenGeometry.widthPx}x${diagnostics.screenGeometry.heightPx} (${diagnostics.screenGeometry.aspectRatioText}) • ${"%.0f".format(diagnostics.screenGeometry.refreshRateHz)}Hz",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // F5 / Ctrl+F5 Mode Switcher Card
        item {
            val isGameMode = inputModeState.mode == ConverterInputMode.GAME_MAPPING
            TacticalCard(
                accentColor = if (isGameMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
            ) {
                SectionHeader(
                    title = "F5 / Ctrl+F5 Girdi Modu",
                    subtitle = "Oyun haritasi ile normal klavye-fare yazi/imlec modu arasi anlik gecis",
                    icon = Icons.Default.SwapHoriz,
                    tint = if (isGameMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryMetricBox(
                        label = "AKTIF MOD",
                        value = if (isGameMode) "OYUN HARITASI" else "YAZI & IMLEC",
                        accent = if (isGameMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMetricBox(
                        label = "SON TUS / KISAYOL",
                        value = inputModeState.lastKeyLabel,
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Durum: ${inputModeState.lastShortcutLabel} (Gecis sayisi: ${inputModeState.switchCount})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleF5Mode,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_f5_mode_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isGameMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Default.Keyboard, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isGameMode) "Imlec / Yazi Moduna Gec (F5)" else "Oyun Moduna Don (F5)"
                        )
                    }
                    OutlinedButton(
                        onClick = onNavigateToKeymap,
                        modifier = Modifier.testTag("open_active_profile_button")
                    ) {
                        Icon(Icons.Default.Gamepad, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(inputModeState.activeGameName.take(14))
                    }
                }
            }
        }

        // Floating Bar + Foreground Watchdog Card
        item {
            TacticalCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                SectionHeader(
                    title = "Floating Bar & HyperOS Watchdog",
                    subtitle = "Acilip kapanma sorununa karsi On Plan Servisi + otomatik kurtarma",
                    icon = Icons.Default.Layers,
                    tint = MaterialTheme.colorScheme.tertiary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = if (inputModeState.floatingBarRunning) "Floating Bar: AKTIF" else "Floating Bar: KAPALI",
                        isPositive = inputModeState.floatingBarRunning
                    )
                    StatusPill(
                        label = if (diagnostics.overlayPermissionGranted) "Overlay Izni: VAR" else "Overlay Izni: EKSIK",
                        isPositive = diagnostics.overlayPermissionGranted
                    )
                    StatusPill(
                        label = if (diagnostics.accessibilityServiceEnabled) "Erisilebilirlik (F5): ACIK" else "Erisilebilirlik: KAPALI",
                        isPositive = diagnostics.accessibilityServiceEnabled
                    )
                    StatusPill(
                        label = if (diagnostics.batteryOptimizationIgnored) "Pil Kısıtsız: EVET" else "Pil Tasarrufu: KISITLI",
                        isPositive = diagnostics.batteryOptimizationIgnored
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Kayan Kontrol Cubugu (Foreground)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Oyun icinde F5 mod gecisi ve sekmeme kontrolu saglar",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = inputModeState.floatingBarRunning || userPrefs.floatingBarDesired,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleFloatingBar(enable)
                            }
                        },
                        modifier = Modifier.testTag("floating_bar_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Watchdog Otomatik Yeniden Baslatma", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "HyperOS servisi kapatirsa otomatik olarak geri yukler",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = userPrefs.watchdogEnabled,
                        onCheckedChange = onToggleWatchdog,
                        modifier = Modifier.testTag("watchdog_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sekmeme (No-Recoil) Genel Anahtari", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tum oyun profilleri icin uygulama ici telafi motoru",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = inputModeState.noRecoilActive,
                        onCheckedChange = onToggleNoRecoil,
                        modifier = Modifier.testTag("global_norecoil_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mi Pad 6 144Hz Koordinat Senkronu", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "16:10 ekran olcegi ve sistem cubugu guvenli alani duzeltmesi",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = userPrefs.miPad144HzSync,
                        onCheckedChange = onToggleMiPad144Hz,
                        modifier = Modifier.testTag("mipad_sync_switch")
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        },
                        modifier = Modifier.testTag("grant_overlay_button")
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Overlay Izni")
                    }
                    FilledTonalButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        modifier = Modifier.testTag("open_accessibility_button")
                    ) {
                        Icon(Icons.Default.AccessibilityNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("F5 Erisilebilirlik")
                    }
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        },
                        modifier = Modifier.testTag("ignore_battery_button")
                    ) {
                        Icon(Icons.Default.BatterySaver, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pil Kısıtsız")
                    }
                }
            }
        }

        // Connected HID Hardware Card
        item {
            TacticalCard {
                SectionHeader(
                    title = "Bagli Klavye & Fare (HID)",
                    subtitle = "InputManager uzerinden algilanan harici donanimlar",
                    icon = Icons.Default.Mouse
                )
                if (inputModeState.connectedHidDevices.isEmpty()) {
                    Text(
                        text = "Su anda harici USB/Bluetooth klavye veya fare algilanmadi. J-JCHF-68S-A-94 donusturucusunu bagladiginizda F5 ve Ctrl+F5 kisayollari otomatik etkinlesir.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    inputModeState.connectedHidDevices.forEach { dev ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "VID: 0x%04X • PID: 0x%04X • ${if (dev.isKeyboard) "Klavye " else ""}${if (dev.isMouse) "Fare" else ""}".format(
                                            dev.vendorId,
                                            dev.productId
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                StatusPill(label = "HID Hazir", isPositive = true)
                            }
                        }
                    }
                }
            }
        }

        // Mi Pad 6 Optimization Summary
        item {
            TacticalCard {
                SectionHeader(
                    title = "Xiaomi Mi Pad 6 Ekran Kalibrasyonu",
                    subtitle = "Yatay/dikey donus ve dokunmatik koordinat esleme durumu",
                    icon = Icons.Default.TabletAndroid
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryMetricBox(
                        label = "COZUNURLUK",
                        value = "${diagnostics.screenGeometry.widthPx}x${diagnostics.screenGeometry.heightPx}",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMetricBox(
                        label = "YOGUNLUK / HIZ",
                        value = "${diagnostics.screenGeometry.densityDpi}dpi • ${"%.0f".format(diagnostics.screenGeometry.refreshRateHz)}Hz",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
