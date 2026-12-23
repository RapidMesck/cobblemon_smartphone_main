package com.nbp.cobblemon_smartphone.client.smartwatch

import kotlin.math.hypot

/**
 * Virtual pointer driven by the mouse or by a controller stick while the camera is locked. It is kept inside
 * a small circle, so reversing the mouse changes the aimed sector right away.
 */
class WheelCursor {
    /** Position in units of the circle radius, +x right and +y down. */
    var x = 0f
        private set
    var y = 0f
        private set

    /** Ticks since the stick that placed the pointer was released, up to [STICK_HOLD_TICKS]. */
    private var stickRest = STICK_HOLD_TICKS

    fun move(dx: Double, dy: Double) {
        if (dx == 0.0 && dy == 0.0) return
        stickRest = STICK_HOLD_TICKS
        x += (dx / RADIUS).toFloat()
        y += (dy / RADIUS).toFloat()
        val length = hypot(x, y)
        if (length > 1f) {
            x /= length
            y /= length
        }
    }

    /**
     * Follows a stick at ([x], [y]), each from -1 to 1, once per tick. A stick springs back to the center when
     * released, usually just before the button is, so the pointer waits for [STICK_HOLD_TICKS] before following it there.
     */
    fun point(x: Float, y: Float) {
        if (hypot(x, y) >= STICK_AIM) {
            this.x = x
            this.y = y
            stickRest = 0
        } else if (stickRest < STICK_HOLD_TICKS && ++stickRest == STICK_HOLD_TICKS) {
            reset()
        }
    }

    fun reset() {
        x = 0f
        y = 0f
        stickRest = STICK_HOLD_TICKS
    }

    /** Aimed sector, clockwise from the top, or null while the pointer rests in the center. */
    fun sector(): Int? = if (hypot(x, y) < DEAD_ZONE) null else WheelPages.sectorAt(x, y)

    companion object {
        /** Mouse travel from the center to the edge, in pixels at the default sensitivity. */
        const val RADIUS = 90.0
        const val DEAD_ZONE = 0.35f

        /** How far the stick has to be pushed to aim. More than [DEAD_ZONE], so the way back doesn't change the aim. */
        const val STICK_AIM = 0.5f
        const val STICK_HOLD_TICKS = 10
    }
}
