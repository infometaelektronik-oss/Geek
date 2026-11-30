package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.FirmwarePackageEntity
import com.example.data.repository.PackageInspectionResult
import com.example.hardware.AdbCommandCatalog
import com.example.hardware.HardwareScanResult
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdbAndFirmwareScreen(
    firmwarePackages: List<FirmwarePackageEntity>,
    lastInspection: PackageInspectionResult?,
    hardwareScan: HardwareScanResult,
    onInspectLocalFile: (Uri) -> Unit,
    onActivateFirmware: (Long) -> Unit,
    onRollbackV12: () -> Unit,
    onRefreshHardwareScan: () -> Unit,
    onReadUsbDescriptor: (String) -> String?,
    onRecordLog: (String, String, String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingScriptContent by remember { mutableStateOf<String?>(null) }
    var usbHexPreview by remember { mutableStateOf<String?>(null) }

    val packagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectLocalFile(uri)
        }
    }

    val scriptSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/x-shellscript")
    ) { uri ->
        val content = pendingScriptContent
        if (uri != null && content != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(content)
                }
                onRecordLog("ADB", "OK", "Betik Disa Aktarildi", "Termux/ADB kabuk betigi kaydedildi.")
                onNotify("ADB/Termux betigi kaydedildi. Termux uzerinden calistirabilirsiniz.")
            } catch (e: Exception) {
                onNotify("Betik kaydetme hatasi: ${e.localizedMessage}")
            }
        }
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onRefreshHardwareScan()
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        onRecordLog("ADB", "INFO", "Komut Kopyalandi: $label", "Panoya kopyalandi (${text.length} karakter).")
        onNotify("$label panoya kopyalandi.")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Offline / Local Firmware Update & Rollback (v1.2 / 1200)
        item {
            TacticalCard(accentColor = MaterialTheme.colorScheme.secondary) {
                SectionHeader(
                    title = "Cevrimdisi Yazilim & Rollback (v1.2 / 1200)",
                    subtitle = "Kapali resmi sunucuya bagimli kalmadan yerel .bin/.zip/.apk paketleme ve geri alma",
                    icon = Icons.Default.SystemUpdateAlt,
                    tint = MaterialTheme.colorScheme.secondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { packagePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_local_package_button")
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Yerel Paket / APK Sec")
                    }
                    OutlinedButton(
                        onClick = onRollbackV12,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rollback_v12_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("v1.2 Rollback")
                    }
                }

                if (lastInspection != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Son Incelenen Paket: ${lastInspection.fileName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(lastInspection.summaryNotes, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "SHA-256: ${lastInspection.sha256.take(32)}...\nCRC32: ${lastInspection.crc32Hex} | Magic: ${lastInspection.magicHeaderHex}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            if (lastInspection.dexFiles.isNotEmpty() || lastInspection.nativeLibs.isNotEmpty()) {
                                Text(
                                    "DEX: ${lastInspection.dexFiles.joinToString()} | Native .so: ${lastInspection.nativeLibs.take(4).joinToString()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                firmwarePackages.forEach { pkg ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(pkg.versionName, style = MaterialTheme.typography.titleMedium)
                                StatusPill(
                                    label = "${pkg.slotName} • ${pkg.status}",
                                    isPositive = pkg.status == "ACTIVE" || pkg.status == "ROLLBACK_READY"
                                )
                            }
                            Text(
                                "Dosya: ${pkg.fileName} (${pkg.fileSizeBytes / 1024} KB) • CRC: ${pkg.crc32Hex}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                pkg.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pkg.status != "ACTIVE") {
                                FilledTonalButton(
                                    onClick = { onActivateFirmware(pkg.id) },
                                    modifier = Modifier.testTag("activate_fw_${pkg.id}")
                                ) {
                                    Text("Slot A'ya Al (Cevrimdisi Guncelle)")
                                }
                            }
                        }
                    }
                }
            }
        }

        // USB OTG & Bluetooth Hardware Scanner
        item {
            TacticalCard(accentColor = MaterialTheme.colorScheme.primary) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "USB OTG & Bluetooth Donanim Tarama",
                        subtitle = "Bagli J-JCHF-68S-A-94 USB/BT arayuzlerini algila",
                        icon = Icons.Default.Usb
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onRefreshHardwareScan,
                        modifier = Modifier.testTag("scan_usb_bt_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Donanimi Tara")
                    }
                    if (!hardwareScan.bluetoothPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        OutlinedButton(
                            onClick = { btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                        ) {
                            Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Bluetooth Izni")
                        }
                    }
                }

                if (hardwareScan.usbDevices.isEmpty()) {
                    Text(
                        "USB OTG portunda bagli donanim bulunamadi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    hardwareScan.usbDevices.forEach { usb ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("${usb.manufacturerName} ${usb.productName}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "VID ${usb.vendorIdHex} • PID ${usb.productIdHex} • ${usb.rawDescriptorSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (usb.hasPermission) {
                                    OutlinedButton(onClick = {
                                        usbHexPreview = onReadUsbDescriptor(usb.deviceName) ?: "Descriptor okunamadi"
                                    }) {
                                        Text("Ham USB Descriptor Oku")
                                    }
                                }
                            }
                        }
                    }
                }

                if (usbHexPreview != null) {
                    Text(
                        text = "USB Raw Hex: $usbHexPreview",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                if (hardwareScan.bluetoothDevices.isNotEmpty()) {
                    Text("Eslestirilmis Bluetooth Cihazlari:", style = MaterialTheme.typography.labelLarge)
                    hardwareScan.bluetoothDevices.forEach { bt ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${bt.name} (${bt.address})", style = MaterialTheme.typography.bodyMedium)
                            if (bt.isJohfCandidate) {
                                StatusPill(label = "Donusturucu Adayi", isPositive = true)
                            }
                        }
                    }
                }
            }
        }

        // One-Tap ADB Flash Dump & Game Data Pull Scripts
        item {
            ScriptCard(
                title = "Tek Tusla ADB Flash Dump (J-JCHF-68S-A-94)",
                subtitle = "Termux / Wireless ADB uzerinden HID, APK ve ham USB descriptor flash dokumu",
                scriptBody = AdbCommandCatalog.flashDumpScript,
                fileName = "johf_flash_dump.sh",
                onCopy = { copyToClipboard("ADB Flash Dump Betigi", AdbCommandCatalog.flashDumpScript) },
                onExport = {
                    pendingScriptContent = AdbCommandCatalog.flashDumpScript
                    scriptSaver.launch("johf_flash_dump.sh")
                }
            )
        }

        item {
            ScriptCard(
                title = "ADB ile Oyun Verileri & Yazilim Dosyalarini Cekme",
                subtitle = "Garena Delta Force, PUBG Mobile yapilandirma ve uygulama verilerini yedekler",
                scriptBody = AdbCommandCatalog.gameDataPullScript,
                fileName = "johf_game_pull.sh",
                onCopy = { copyToClipboard("ADB Oyun Veri Cekme Betigi", AdbCommandCatalog.gameDataPullScript) },
                onExport = {
                    pendingScriptContent = AdbCommandCatalog.gameDataPullScript
                    scriptSaver.launch("johf_game_pull.sh")
                }
            )
        }

        item {
            ScriptCard(
                title = "Xiaomi Mi Pad 6 HyperOS & Geekgamer APK Inceleme",
                subtitle = "Arka plan/Overlay ADB izin komutlari ve Geekgamer_4.1.15.zip Termux cozumleme",
                scriptBody = AdbCommandCatalog.miPad6OptimizationScript + "\n\n" + AdbCommandCatalog.apkReverseEngineeringGuide,
                fileName = "johf_mipad6_inspect.sh",
                onCopy = {
                    copyToClipboard(
                        "HyperOS & APK Inceleme Komutlari",
                        AdbCommandCatalog.miPad6OptimizationScript + "\n\n" + AdbCommandCatalog.apkReverseEngineeringGuide
                    )
                },
                onExport = {
                    pendingScriptContent = AdbCommandCatalog.miPad6OptimizationScript + "\n\n" + AdbCommandCatalog.apkReverseEngineeringGuide
                    scriptSaver.launch("johf_mipad6_inspect.sh")
                }
            )
        }
    }
}

@Composable
private fun ScriptCard(
    title: String,
    subtitle: String,
    scriptBody: String,
    fileName: String,
    onCopy: () -> Unit,
    onExport: () -> Unit
) {
    TacticalCard {
        SectionHeader(
            title = title,
            subtitle = subtitle,
            icon = Icons.Default.Terminal
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.background
        ) {
            Text(
                text = scriptBody,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(12.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = onCopy, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Komutu Kopyala")
            }
            OutlinedButton(onClick = onExport, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("$fileName Kaydet")
            }
        }
    }
}
