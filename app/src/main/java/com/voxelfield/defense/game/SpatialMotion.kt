package com.voxelfield.defense.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Unified scope-calibrated motion system modeled on ArenaOpening's cubic rhythm:
 * - Larger scope (multi-module scene transitions) -> slower, stately cadence (0.42s - 0.55s)
 * - Medium scope (modals, 18-item deck, curved draft arc) -> balanced cadence (0.28s - 0.38s)
 * - Small scope (segment focus, tab switch, node sprout) -> crisp cadence (0.22s - 0.30s)
 * - Micro scope (card highlight, pill selection, button press) -> snappy cadence (0.14s - 0.18s)
 *
 * Every transition animates both Enter AND Exit smoothly — zero hard cuts.
 */
object MotionCadence {
    // Micro: single control / card highlight / selection
    const val MICRO_SEC = 0.16f
    const val MICRO_MS = 160

    // Small: single segment focus, tab content switch, hopper badge
    const val SMALL_SEC = 0.24f
    const val SMALL_MS = 240

    // Medium: modal popup, 18-item expanded deck, curved draft arc, node sprout
    const val MEDIUM_IN_SEC = 0.36f
    const val MEDIUM_OUT_SEC = 0.24f
    const val MEDIUM_MS = 340

    // Large: multi-module mode transition (Home <-> Tree, Battle <-> Workshop / Ambient)
    const val LARGE_IN_SEC = 0.48f
    const val LARGE_OUT_SEC = 0.32f
    const val LARGE_MS = 440

    // Stagger between individual curved draft slates
    const val DRAFT_CARD_STAGGER = 0.14f

    fun easeOutCubic(t: Float): Float {
        val u = 1f - t.coerceIn(0f, 1f)
        return 1f - u * u * u
    }

    fun easeInCubic(t: Float): Float {
        val u = t.coerceIn(0f, 1f)
        return u * u * u
    }

    fun easeInOutCubic(t: Float): Float {
        val u = t.coerceIn(0f, 1f)
        return if (u < 0.5f) 4f * u * u * u else 1f - 4f * (1f - u) * (1f - u) * (1f - u)
    }

    /** Computes staggered 0..1 progress for item [index] inside a shared [raw] progress. */
    fun staggered(raw: Float, index: Int, count: Int, spread: Float = 0.28f): Float {
        if (count <= 1) return easeOutCubic(raw)
        val step = spread / max(1, count - 1)
        val start = index * step
        val span = (1f - spread).coerceAtLeast(0.35f)
        return easeOutCubic(((raw - start) / span).coerceIn(0f, 1f))
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

/**
 * Linearly tracks a 0..1 normalized progress channel with asymmetric enter/exit durations,
 * returning cubic-eased visual progress so transitions share ArenaOpening's exact tactile feel.
 */
class MotionChannel(
    private val inDuration: Float,
    private val outDuration: Float = inDuration * 0.72f,
    initial: Float = 0f,
) {
    var raw: Float = initial.coerceIn(0f, 1f)
        private set
    var target: Float = initial.coerceIn(0f, 1f)
        private set
    private var lastDirUp: Boolean = true

    fun setTarget(active: Boolean) {
        val next = if (active) 1f else 0f
        if (next != target) {
            lastDirUp = next > target
            target = next
        }
    }

    fun snap(value: Float) {
        raw = value.coerceIn(0f, 1f)
        target = raw
    }

    /** Advances [raw] by [dt]; returns true if value changed this frame. */
    fun step(dt: Float): Boolean {
        if (raw == target) return false
        val safeDt = dt.coerceIn(0f, 0.08f)
        val prev = raw
        if (target > raw) {
            raw = min(target, raw + safeDt / max(0.01f, inDuration))
        } else {
            raw = max(target, raw - safeDt / max(0.01f, outDuration))
        }
        if (abs(raw - target) < 0.001f) raw = target
        return raw != prev
    }

    val isMoving: Boolean get() = raw != target
    val isVisible: Boolean get() = raw > 0.005f

    /** Smoothly eased 0..1 curve (easeOutCubic on enter, easeInOutCubic on exit). */
    val eased: Float
        get() = if (lastDirUp) MotionCadence.easeOutCubic(raw) else MotionCadence.easeInOutCubic(raw)

    /** Symmetric cubic S-curve (ideal for physical 3D transforms like tower explosion & shrink). */
    val smooth: Float
        get() = MotionCadence.easeInOutCubic(raw)
}

/** Smooth continuous float scalar tween (used for Workshop focus halo Y gliding between segments). */
class ScalarTween(
    private val duration: Float,
    initial: Float,
) {
    private var startVal = initial
    private var endVal = initial
    private var elapsed = duration
    var value: Float = initial
        private set

    fun animateTo(next: Float) {
        if (abs(next - endVal) < 0.001f) return
        startVal = value
        endVal = next
        elapsed = 0f
    }

    fun snap(v: Float) {
        startVal = v; endVal = v; value = v; elapsed = duration
    }

    fun step(dt: Float): Boolean {
        if (elapsed >= duration) return false
        elapsed = min(duration, elapsed + dt.coerceIn(0f, 0.08f))
        val t = MotionCadence.easeInOutCubic(elapsed / duration)
        value = MotionCadence.lerp(startVal, endVal, t)
        return true
    }
}

/** Snapshot of eased 0..1 visibility values published to Compose AttachmentPanels for smooth alpha fades. */
data class PanelMotionState(
    val openingVis: Float = 1f,
    val frontRailVis: Float = 0f,
    val expandedDeckVis: Float = 0f,
    val hopperBadgeVis: Float = 0f,
    val offlinePopupVis: Float = 0f,
    val workshopVis: Float = 0f,
    val draftVis: Float = 0f,
    val draftCardVis0: Float = 0f,
    val draftCardVis1: Float = 0f,
    val draftCardVis2: Float = 0f,
    val draftCardVis3: Float = 0f,
    val ambientVis: Float = 0f,
    val resultPopupVis: Float = 0f,
    val tutorialChecklistVis: Float = 0f,
    val alertBannerVis: Float = 0f,
    val draftBuffBarVis: Float = 0f,
    val draftSummaryVis: Float = 0f,
) {
    fun draftCardVis(idx: Int): Float = when (idx) {
        0 -> draftCardVis0
        1 -> draftCardVis1
        2 -> draftCardVis2
        else -> draftCardVis3
    }
}
