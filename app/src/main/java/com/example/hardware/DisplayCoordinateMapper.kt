package com.example.hardware

import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowInsets
import android.view.WindowManager
import kotlin.math.abs

data class ScreenGeometrySnapshot(
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val refreshRateHz: Float,
    val aspectRatioText: String,
    val isLandscape: Boolean,
    val isMiPad6ClassRatio: Boolean,
    val safeLeftPx: Int,
    val safeTopPx: Int,
    val safeRightPx: Int,
    val safeBottomPx: Int
)

object DisplayCoordinateMapper {

    fun captureGeometry(context: Context): ScreenGeometrySnapshot {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        var width = 0
        var height = 0
        var safeL = 0
        var safeT = 0
        var safeR = 0
        var safeB = 0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.currentWindowMetrics
            val bounds = metrics.bounds
            width = bounds.width()
            height = bounds.height()
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            safeL = insets.left
            safeT = insets.top
            safeR = insets.right
            safeB = insets.bottom
        } else {
            @Suppress("DEPRECATION")
            val dm = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
            width = dm.widthPixels
            height = dm.heightPixels
        }

        val densityDpi = context.resources.displayMetrics.densityDpi
        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                context.display
            } catch (_: Exception) {
                @Suppress("DEPRECATION")
                wm.defaultDisplay
            }
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay
        }
        val refreshRate = display?.refreshRate ?: 60f

        val longEdge = maxOf(width, height).coerceAtLeast(1)
        val shortEdge = minOf(width, height).coerceAtLeast(1)
        val ratio = longEdge.toFloat() / shortEdge.toFloat()
        val is16By10 = abs(ratio - 1.6f) <= 0.08f
        val aspectText = when {
            is16By10 -> "16:10 (Mi Pad 6 Uyumlu)"
            abs(ratio - (16f / 9f)) <= 0.08f -> "16:9"
            else -> "%.2f:1".format(ratio)
        }

        return ScreenGeometrySnapshot(
            widthPx = width,
            heightPx = height,
            densityDpi = densityDpi,
            refreshRateHz = refreshRate,
            aspectRatioText = aspectText,
            isLandscape = width >= height,
            isMiPad6ClassRatio = is16By10,
            safeLeftPx = safeL,
            safeTopPx = safeT,
            safeRightPx = safeR,
            safeBottomPx = safeB
        )
    }

    /**
     * Converts normalized [0f..1f] coordinates stored in profiles into safe device pixels,
     * respecting orientation and Xiaomi Mi Pad 6 system/cutout insets.
     */
    fun toScreenPixels(
        normX: Float,
        normY: Float,
        geometry: ScreenGeometrySnapshot
    ): Pair<Float, Float> {
        val usableW = (geometry.widthPx - geometry.safeLeftPx - geometry.safeRightPx).coerceAtLeast(1)
        val usableH = (geometry.heightPx - geometry.safeTopPx - geometry.safeBottomPx).coerceAtLeast(1)
        val x = geometry.safeLeftPx + normX.coerceIn(0.01f, 0.99f) * usableW
        val y = geometry.safeTopPx + normY.coerceIn(0.01f, 0.99f) * usableH
        return x to y
    }

    /**
     * Converts touch drag coordinates back to normalized [0f..1f] coordinates.
     */
    fun toNormalized(
        pxX: Float,
        pxY: Float,
        widthPx: Float,
        heightPx: Float
    ): Pair<Float, Float> {
        val nx = (pxX / widthPx.coerceAtLeast(1f)).coerceIn(0.03f, 0.97f)
        val ny = (pxY / heightPx.coerceAtLeast(1f)).coerceIn(0.03f, 0.97f)
        return nx to ny
    }
}
