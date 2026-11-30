package com.example.hardware

import com.example.data.local.RecoilProfileEntity

data class RecoilTrajectoryPoint(
    val timeMs: Int,
    val deltaX: Float,
    val deltaY: Float,
    val cumulativeX: Float,
    val cumulativeY: Float
)

object RecoilEngine {

    /**
     * Computes multi-stage recoil compensation vectors (normalized pixels/tick)
     * across a 1.5s continuous fire burst so any game works without hardware AI support.
     */
    fun simulateBurstTrajectory(
        profile: RecoilProfileEntity,
        scopeFactor: Float,
        isCrouching: Boolean,
        totalDurationMs: Int = 1400
    ): List<RecoilTrajectoryPoint> {
        val tickMs = profile.tickIntervalMs.coerceIn(8, 50)
        val crouchFactor = if (isCrouching) profile.crouchMultiplier else 1.0f
        val points = mutableListOf<RecoilTrajectoryPoint>()
        var cumX = 0f
        var cumY = 0f

        var elapsed = 0
        while (elapsed <= totalDurationMs) {
            // Stage 1: Initial kick boost, Stage 2: Steady mid-spray, Stage 3: Late-spray drift dampening
            val stageGain = when {
                elapsed <= profile.initialKickMs -> 1.28f
                elapsed <= 750 -> 1.0f
                else -> 0.88f
            }
            val dtScale = tickMs / 100f
            val dy = profile.verticalStrength * scopeFactor * crouchFactor * stageGain * dtScale
            val dx = profile.horizontalDrift * scopeFactor * crouchFactor * dtScale *
                (if (elapsed > 650) 1.15f else 1.0f)

            cumX += dx
            cumY += dy
            points.add(
                RecoilTrajectoryPoint(
                    timeMs = elapsed,
                    deltaX = dx,
                    deltaY = dy,
                    cumulativeX = cumX,
                    cumulativeY = cumY
                )
            )
            elapsed += tickMs
        }
        return points
    }

    fun computeSingleStep(
        profile: RecoilProfileEntity,
        elapsedFireMs: Long,
        scopeFactor: Float,
        isCrouching: Boolean
    ): Pair<Float, Float> {
        if (!profile.isEnabled) return 0f to 0f
        val crouchFactor = if (isCrouching) profile.crouchMultiplier else 1.0f
        val stageGain = when {
            elapsedFireMs <= profile.initialKickMs -> 1.28f
            elapsedFireMs <= 750L -> 1.0f
            else -> 0.88f
        }
        val dtScale = profile.tickIntervalMs.coerceIn(8, 50) / 100f
        val dy = profile.verticalStrength * scopeFactor * crouchFactor * stageGain * dtScale
        val dx = profile.horizontalDrift * scopeFactor * crouchFactor * dtScale
        return dx to dy
    }
}
