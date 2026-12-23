package com.voxelfield.defense.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal object ArenaOpening {
    const val UI_SECONDS = 1f
    const val STAGE_SECONDS = 1f
    const val HEIGHT_START_SECONDS = STAGE_SECONDS - .5f
    const val COMPLETE_SECONDS = HEIGHT_START_SECONDS + 1f
    const val COLLAPSE_SECONDS = 1f
    const val RETURN_LEG_SECONDS = .5f
    const val REPLAY_SECONDS = COLLAPSE_SECONDS + 2f * RETURN_LEG_SECONDS
    private const val MAP_HEIGHT = 1f
    private const val LANDING_FLOOR_Y = -66f
    private const val BOTTOM_CLEARANCE_VX = 20f
    // Depths are meters from a fixed origin just inside the back plane.
    // The inset leaves space for the rotating panel's back edge.
    const val ORIGIN_INSET_METERS = .025f
    private const val PLAY_DEPTH_METERS = .1886f
    const val PREVIEW_DEPTH_METERS = .5f
    private const val PREVIEW_SCALE = .57f
    private const val FIT_MARGIN = .87f
    // Keep the photographed projection margin in addition to the 3D fit.
    private const val MIN_DEPTH_EXTENT = 56.5f

    data class Pose(val xDegrees: Float, val y: Float, val depthMeters: Float, val height: Float, val scale: Float = 1f)

    private fun easeInOutCubic(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        val a = if (t < .5f) 2f * t else 2f * (1f - t)
        return if (t < .5f) a * a * a / 2f else 1f - a * a * a / 2f
    }

    fun uiProgress(seconds: Float) = easeInOutCubic(seconds / UI_SECONDS)

    private fun remainingCubic(progress: Float): Float {
        val remaining = 1f - progress.coerceIn(0f, 1f)
        return remaining * remaining * remaining
    }
    private fun easeOutCubic(progress: Float) = 1f - remainingCubic(progress)

    /** Calibrated low tabletop landing Y: hugs the bottom of the 1400x760 SpatialView volume cleanly. */
    fun landingFloorY(halfY: Float, scale: Float): Float {
        if (scale <= 0f) return LANDING_FLOOR_Y
        return max(LANDING_FLOOR_Y, -(halfY / scale) + BOTTOM_CLEARANCE_VX).coerceAtMost(-24f)
    }

    fun pose(seconds: Float, landingY: Float = LANDING_FLOOR_Y): Pose {
        val move = easeInOutCubic(seconds / STAGE_SECONDS)
        val grow = easeOutCubic(seconds - HEIGHT_START_SECONDS)
        return Pose(
            90f * remainingCubic(seconds / STAGE_SECONDS),
            landingY * move,
            lerp(PREVIEW_DEPTH_METERS, PLAY_DEPTH_METERS, move),
            MAP_HEIGHT + (Grid.H - MAP_HEIGHT) * grow,
            // Keep the tilted near corner inside the projected view. Depth
            // translation and the preview scale are independent channels.
            lerp(PREVIEW_SCALE, 1f, easeInOutCubic((seconds - .40f) / .60f)),
        )
    }

    fun replayPose(seconds: Float, landingY: Float = LANDING_FLOOR_Y): Pose {
        if (seconds <= COLLAPSE_SECONDS) {
            val t = (seconds / COLLAPSE_SECONDS).coerceIn(0f, 1f)
            return pose(COMPLETE_SECONDS, landingY).copy(height = lerp(Grid.H.toFloat(), MAP_HEIGHT, t * t * t))
        }
        val restore = seconds - COLLAPSE_SECONDS
        val turn = easeOutCubic(restore / RETURN_LEG_SECONDS)
        val forward = easeOutCubic((restore - RETURN_LEG_SECONDS) / RETURN_LEG_SECONDS)
        return Pose(
            90f * turn,
            landingY * (1f - turn),
            PLAY_DEPTH_METERS * (1f - turn) + PREVIEW_DEPTH_METERS * forward,
            MAP_HEIGHT,
            lerp(1f, PREVIEW_SCALE, forward),
        )
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    fun fitScale(halfX: Float, halfY: Float, halfZ: Float): Float {
        var scale = FIT_MARGIN * minOf(halfX / (Grid.W / 2f), .192f / MIN_DEPTH_EXTENT)
        for (i in 0..128) {
            val start = pose(COMPLETE_SECONDS * i / 128f, -43.5f)
            val replay = replayPose(REPLAY_SECONDS * i / 128f, -43.5f)
            for (p in listOf(start, replay)) {
                val radians = p.xDegrees * (PI / 180)
                val s = sin(radians).toFloat()
                val c = cos(radians).toFloat()
                val d = Grid.D / 2f
                val extentY = (max(abs(p.y), abs(p.y + c * p.height)) + s * d) * p.scale
                val front = ORIGIN_INSET_METERS + p.depthMeters
                if (extentY > 0f) scale = min(scale, FIT_MARGIN * halfY / extentY)
                if (c > 0f) scale = min(scale, front / (c * d * p.scale))
                scale = min(scale, (2f * halfZ - front) / ((c * d + s * p.height) * p.scale))
            }
        }
        return scale.coerceAtLeast(0f)
    }
}
