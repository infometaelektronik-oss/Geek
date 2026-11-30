package com.example.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat

data class UsbDeviceSummary(
    val deviceName: String,
    val productName: String,
    val manufacturerName: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val interfaceCount: Int,
    val hasPermission: Boolean,
    val rawDescriptorSummary: String
)

data class BluetoothDeviceSummary(
    val name: String,
    val address: String,
    val isJohfCandidate: Boolean
)

data class HardwareScanResult(
    val usbDevices: List<UsbDeviceSummary>,
    val bluetoothDevices: List<BluetoothDeviceSummary>,
    val bluetoothPermissionGranted: Boolean,
    val scanTimestampMs: Long = System.currentTimeMillis()
)

object UsbHardwareScanner {

    fun scanAll(context: Context): HardwareScanResult {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val usbList = usbManager.deviceList.values.map { dev ->
            val hasPerm = usbManager.hasPermission(dev)
            val endpointSummary = buildString {
                for (i in 0 until dev.interfaceCount) {
                    val intf = dev.getInterface(i)
                    append("IF#$i(cls=${intf.interfaceClass},sub=${intf.interfaceSubclass},ep=${intf.endpointCount}) ")
                }
            }.trim()
            UsbDeviceSummary(
                deviceName = dev.deviceName,
                productName = dev.productName ?: "USB HID/OTG Cihaz",
                manufacturerName = dev.manufacturerName ?: "Bilinmeyen Uretici",
                vendorIdHex = "0x%04X".format(dev.vendorId),
                productIdHex = "0x%04X".format(dev.productId),
                interfaceCount = dev.interfaceCount,
                hasPermission = hasPerm,
                rawDescriptorSummary = endpointSummary.ifEmpty { "Arayuz yok" }
            )
        }

        val hasBtPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val btList = if (hasBtPerm) {
            readBondedBluetoothDevices(context)
        } else {
            emptyList()
        }

        return HardwareScanResult(
            usbDevices = usbList,
            bluetoothDevices = btList,
            bluetoothPermissionGranted = hasBtPerm
        )
    }

    fun readUsbDescriptorHex(context: Context, deviceName: String): String? {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val device: UsbDevice = usbManager.deviceList.values.firstOrNull { it.deviceName == deviceName }
            ?: return null
        if (!usbManager.hasPermission(device)) return null
        val conn = usbManager.openDevice(device) ?: return null
        return try {
            val raw = conn.rawDescriptors ?: return null
            raw.joinToString(" ") { "%02X".format(it) }
        } finally {
            conn.close()
        }
    }

    @SuppressLint("MissingPermission")
    private fun readBondedBluetoothDevices(context: Context): List<BluetoothDeviceSummary> {
        return try {
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter ?: return emptyList()
            adapter.bondedDevices?.map { dev ->
                val dName = dev.name ?: "Adsiz BT Cihazi"
                val lower = dName.lowercase()
                val candidate = lower.contains("johf") ||
                    lower.contains("jchf") ||
                    lower.contains("68s") ||
                    lower.contains("geek") ||
                    lower.contains("gamepad") ||
                    lower.contains("hid")
                BluetoothDeviceSummary(
                    name = dName,
                    address = dev.address ?: "00:00:00:00:00:00",
                    isJohfCandidate = candidate
                )
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}

object AdbCommandCatalog {

    val flashDumpScript: String = """
        #!/data/data/com.termux/files/usr/bin/bash
        # J O H F (J-JCHF-68S-A-94) v1.2/1200 Tek Tusla ADB & Termux-USB Flash Dump Betigi
        set -euo pipefail
        OUT_DIR="/sdcard/Download/JOHF_Dump_$(date +%Y%m%d_%H%M%S)"
        mkdir -p "${'$'}OUT_DIR"

        echo "[1/5] Kablosuz ADB baglantisi kontrol ediliyor..."
        adb devices -l | tee "${'$'}OUT_DIR/adb_devices.txt"

        echo "[2/5] USB OTG / HID / Donusturucu taniticilari dokumleniyor..."
        adb shell "ls -la /dev/hidraw* /dev/input/event* /dev/bus/usb/*/* 2>/dev/null" | tee "${'$'}OUT_DIR/hid_nodes.txt"
        adb shell "dumpsys usb" > "${'$'}OUT_DIR/dumpsys_usb.txt"
        adb shell "dumpsys input" > "${'$'}OUT_DIR/dumpsys_input.txt"

        echo "[3/5] Geekgamer / Donusturucu APK ve kutuphaneleri cekiliyor..."
        GEEK_PKG=$(adb shell pm list packages | grep -iE 'geek|ku|jchf|johf' | head -n1 | cut -d: -f2 | tr -d '\r')
        if [ -n "${'$'}GEEK_PKG" ]; then
          APK_PATH=$(adb shell pm path "${'$'}GEEK_PKG" | head -n1 | cut -d: -f2 | tr -d '\r')
          adb pull "${'$'}APK_PATH" "${'$'}OUT_DIR/extracted_converter.apk"
          sha256sum "${'$'}OUT_DIR/extracted_converter.apk" > "${'$'}OUT_DIR/apk_sha256.txt"
        fi

        echo "[4/5] Termux-USB uzerinden ham USB kontrol/descriptor flash okumasi (varsa)..."
        if command -v termux-usb >/dev/null 2>&1; then
          termux-usb -l | tee "${'$'}OUT_DIR/termux_usb_list.json"
        fi

        echo "[5/5] Logcat ve Kernel dmesg HID/USB izleri kaydediliyor..."
        adb logcat -d -t 800 > "${'$'}OUT_DIR/logcat_recent.txt"
        echo "TAMAMLANDI: Tum dokumler ${'$'}OUT_DIR dizinine kaydedildi."
    """.trimIndent()

    val gameDataPullScript: String = """
        #!/data/data/com.termux/files/usr/bin/bash
        # ADB ile Oyun Verileri (Delta Force / PUBG) ve Yazilim Dosyalarini Cekme Betigi
        set -euo pipefail
        BACKUP_DIR="/sdcard/Download/JOHF_GameBackup_$(date +%Y%m%d_%H%M%S)"
        mkdir -p "${'$'}BACKUP_DIR/delta_force" "${'$'}BACKUP_DIR/pubg" "${'$'}BACKUP_DIR/johf_app"

        echo "[1/3] Garena Delta Force yapilandirma & log dosyalari cekiliyor..."
        adb pull /sdcard/Android/data/com.garena.game.df/files "${'$'}BACKUP_DIR/delta_force/" 2>/dev/null || echo "Delta Force (Garena) harici files erisimi atlandi"
        adb pull /sdcard/Android/data/com.proxima.dfm/files "${'$'}BACKUP_DIR/delta_force/" 2>/dev/null || true

        echo "[2/3] PUBG Mobile hassasiyet/kontrol yedekleri cekiliyor..."
        adb pull /sdcard/Android/data/com.tencent.ig/files/UE4Game/ShadowTrackerExtra/ShadowTrackerExtra/Saved/Config "${'$'}BACKUP_DIR/pubg/" 2>/dev/null || echo "PUBG Config erisimi atlandi"

        echo "[3/3] Geekgamer & JOHF Bridge yerel profilleri arsivleniyor..."
        adb shell "run-as com.aistudio.johfbridge.jkxmpz ls -la files databases shared_prefs" > "${'$'}BACKUP_DIR/johf_app/app_tree.txt" 2>/dev/null || true
        adb shell "dumpsys package com.garena.game.df" > "${'$'}BACKUP_DIR/delta_force/package_info.txt" 2>/dev/null || true
        echo "TAMAMLANDI: Oyun ve yazilim yedegi ${'$'}BACKUP_DIR icinde."
    """.trimIndent()

    val miPad6OptimizationScript: String = """
        # Xiaomi Mi Pad 6 (HyperOS / MIUI) Arka Plan ve Floating Bar Kararlilik ADB Komutlari
        adb shell dumpsys deviceidle whitelist +com.aistudio.johfbridge.jkxmpz
        adb shell cmd appops set com.aistudio.johfbridge.jkxmpz SYSTEM_ALERT_WINDOW allow
        adb shell cmd appops set com.aistudio.johfbridge.jkxmpz RUN_IN_BACKGROUND allow
        adb shell cmd appops set com.aistudio.johfbridge.jkxmpz RUN_ANY_IN_BACKGROUND allow
        adb shell settings put secure enabled_accessibility_services com.aistudio.johfbridge.jkxmpz/com.example.service.JohfAccessibilityService
        adb shell settings put secure accessibility_enabled 1
    """.trimIndent()

    val apkReverseEngineeringGuide: String = """
        # Geekgamer_4.1.15.zip Tablet (Termux) Tersine Muhendislik Inceleme Komutlari
        pkg update && pkg install -y unzip openjdk-17 wget
        unzip -o ~/storage/downloads/Geekgamer_4.1.15.zip -d ~/geek_inspect
        unzip -l ~/geek_inspect/Geekgamer_4.1.15.apk | grep -E "AndroidManifest|classes.*\.dex|\.so|accessibility"
        # APKTOOL / JADX ile smali ve manifest cozumleme:
        apktool d -f ~/geek_inspect/Geekgamer_4.1.15.apk -o ~/geek_decoded
        grep -rnE "SYSTEM_ALERT_WINDOW|AccessibilityService|update|firmware|1200|recoil|KEYCODE_F5" ~/geek_decoded/
    """.trimIndent()
}
