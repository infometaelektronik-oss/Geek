package com.example.hardware

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ConverterInputMode {
    GAME_MAPPING,
    CURSOR_TYPING
}

data class ConnectedHidDevice(
    val id: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val isKeyboard: Boolean,
    val isMouse: Boolean,
    val isExternal: Boolean
)

data class InputModeState(
    val mode: ConverterInputMode = ConverterInputMode.GAME_MAPPING,
    val activeGameName: String = "Garena Delta Force",
    val noRecoilActive: Boolean = true,
    val floatingBarRunning: Boolean = false,
    val accessibilityConnected: Boolean = false,
    val lastShortcutLabel: String = "Hazir (F5 veya Ctrl+F5 bekleniyor)",
    val switchCount: Int = 0,
    val lastKeyCodeSeen: Int? = null,
    val lastKeyLabel: String = "-",
    val connectedHidDevices: List<ConnectedHidDevice> = emptyList()
)

object InputModeController {
    private val _state = MutableStateFlow(InputModeState())
    val state: StateFlow<InputModeState> = _state.asStateFlow()

    @Volatile
    private var lastToggleTimestampMs: Long = 0L

    fun handleHardwareKeyEvent(event: KeyEvent): Boolean {
        val keyName = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
        _state.update {
            it.copy(
                lastKeyCodeSeen = event.keyCode,
                lastKeyLabel = buildString {
                    if (event.isCtrlPressed) append("CTRL+")
                    append(keyName)
                }
            )
        }

        if (event.keyCode == KeyEvent.KEYCODE_F5 && event.action == KeyEvent.ACTION_DOWN) {
            val now = System.currentTimeMillis()
            if (now - lastToggleTimestampMs > 220L) {
                lastToggleTimestampMs = now
                val trigger = if (event.isCtrlPressed) "Ctrl+F5" else "F5"
                toggleMode(trigger)
            }
            return true
        }
        return false
    }

    fun toggleMode(triggerSource: String = "Manuel / F5") {
        _state.update { current ->
            val nextMode = if (current.mode == ConverterInputMode.GAME_MAPPING) {
                ConverterInputMode.CURSOR_TYPING
            } else {
                ConverterInputMode.GAME_MAPPING
            }
            current.copy(
                mode = nextMode,
                lastShortcutLabel = "$triggerSource -> ${if (nextMode == ConverterInputMode.CURSOR_TYPING) "Klavye/Imlec Modu" else "Oyun Haritasi Modu"}",
                switchCount = current.switchCount + 1
            )
        }
    }

    fun setMode(mode: ConverterInputMode, source: String) {
        _state.update {
            it.copy(
                mode = mode,
                lastShortcutLabel = "$source -> ${if (mode == ConverterInputMode.CURSOR_TYPING) "Klavye/Imlec Modu" else "Oyun Haritasi Modu"}"
            )
        }
    }

    fun updateActiveGame(gameName: String) {
        _state.update { it.copy(activeGameName = gameName) }
    }

    fun setNoRecoilActive(active: Boolean) {
        _state.update { it.copy(noRecoilActive = active) }
    }

    fun setFloatingBarRunning(running: Boolean) {
        _state.update { it.copy(floatingBarRunning = running) }
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _state.update { it.copy(accessibilityConnected = connected) }
    }

    fun refreshHidDevices(context: Context) {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        val list = inputManager.inputDeviceIds.toList().mapNotNull { id ->
            val dev = inputManager.getInputDevice(id) ?: return@mapNotNull null
            val sources = dev.sources
            val isKb = (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            val isMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
                (sources and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE
            if (!isKb && !isMouse && !dev.isExternal) return@mapNotNull null

            ConnectedHidDevice(
                id = dev.id,
                name = dev.name ?: "Bilinmeyen HID",
                vendorId = dev.vendorId,
                productId = dev.productId,
                isKeyboard = isKb,
                isMouse = isMouse,
                isExternal = dev.isExternal
            )
        }
        _state.update { it.copy(connectedHidDevices = list) }
    }
}
