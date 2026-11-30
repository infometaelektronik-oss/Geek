package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.example.hardware.ConverterInputMode
import com.example.hardware.DisplayCoordinateMapper
import com.example.hardware.InputModeController

class JohfAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: JohfAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        InputModeController.setAccessibilityConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Passive observation only; key filtering handles F5/Ctrl+F5
    }

    override fun onInterrupt() {
        InputModeController.setAccessibilityConnected(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        InputModeController.setAccessibilityConnected(false)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val handled = InputModeController.handleHardwareKeyEvent(event)
        if (handled) return true

        // In CURSOR_TYPING mode, let all keys/mouse events pass straight to Android OS
        if (InputModeController.state.value.mode == ConverterInputMode.CURSOR_TYPING) {
            return false
        }
        return super.onKeyEvent(event)
    }

    fun dispatchNormalizedTap(normX: Float, normY: Float, durationMs: Long = 45L): Boolean {
        val geometry = DisplayCoordinateMapper.captureGeometry(this)
        val (px, py) = DisplayCoordinateMapper.toScreenPixels(normX, normY, geometry)
        val path = Path().apply { moveTo(px, py) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(10L, 400L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun dispatchRecoilSwipe(
        startNormX: Float,
        startNormY: Float,
        deltaPxX: Float,
        deltaPxY: Float,
        durationMs: Long = 24L
    ): Boolean {
        val geometry = DisplayCoordinateMapper.captureGeometry(this)
        val (sx, sy) = DisplayCoordinateMapper.toScreenPixels(startNormX, startNormY, geometry)
        val ex = (sx + deltaPxX).coerceIn(1f, (geometry.widthPx - 1).toFloat())
        val ey = (sy + deltaPxY).coerceIn(1f, (geometry.heightPx - 1).toFloat())
        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(10L, 120L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }
}
