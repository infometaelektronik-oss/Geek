package com.example

import com.example.data.local.RecoilProfileEntity
import com.example.hardware.ConverterInputMode
import com.example.hardware.DisplayCoordinateMapper
import com.example.hardware.InputModeController
import com.example.hardware.RecoilEngine
import com.example.hardware.ScreenGeometrySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JohfCoreLogicTest {

    @Test
    fun recoilEngine_computesMultiStageTrajectory() {
        val profile = RecoilProfileEntity(
            profileId = 1L,
            weaponName = "CI-19",
            verticalStrength = 6.0f,
            horizontalDrift = -0.5f,
            initialKickMs = 120,
            tickIntervalMs = 16
        )
        val pts = RecoilEngine.simulateBurstTrajectory(
            profile = profile,
            scopeFactor = 2.0f,
            isCrouching = true,
            totalDurationMs = 640
        )
        assertTrue(pts.isNotEmpty())
        assertTrue(pts.last().cumulativeY > 0f)
        assertTrue(pts.last().cumulativeX < 0f)
        assertTrue(pts.first().deltaY > pts.last().deltaY)
    }

    @Test
    fun displayMapper_respectsMiPad6AspectAndInsets() {
        val geometry = ScreenGeometrySnapshot(
            widthPx = 2880,
            heightPx = 1800,
            densityDpi = 309,
            refreshRateHz = 144f,
            aspectRatioText = "16:10 (Mi Pad 6 Uyumlu)",
            isLandscape = true,
            isMiPad6ClassRatio = true,
            safeLeftPx = 0,
            safeTopPx = 60,
            safeRightPx = 0,
            safeBottomPx = 40
        )
        val (px, py) = DisplayCoordinateMapper.toScreenPixels(0.5f, 0.5f, geometry)
        assertEquals(1440f, px, 1f)
        assertEquals(910f, py, 1f)

        val (nx, ny) = DisplayCoordinateMapper.toNormalized(1440f, 900f, 2880f, 1800f)
        assertEquals(0.5f, nx, 0.01f)
        assertEquals(0.5f, ny, 0.01f)
    }

    @Test
    fun inputModeController_togglesModesDeterministically() {
        InputModeController.setMode(ConverterInputMode.GAME_MAPPING, "Test Init")
        assertEquals(ConverterInputMode.GAME_MAPPING, InputModeController.state.value.mode)

        InputModeController.toggleMode("F5")
        assertEquals(ConverterInputMode.CURSOR_TYPING, InputModeController.state.value.mode)

        InputModeController.toggleMode("Ctrl+F5")
        assertEquals(ConverterInputMode.GAME_MAPPING, InputModeController.state.value.mode)
    }
}
