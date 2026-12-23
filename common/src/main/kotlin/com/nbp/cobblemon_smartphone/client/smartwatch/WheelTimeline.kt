package com.nbp.cobblemon_smartphone.client.smartwatch

/** Progress of the arm and hologram animation. Closing halfway through the opening reverses it without a jump. */
class WheelTimeline(private val openMillis: Float, private val closeMillis: Float) {
    var isOpen = false
        private set
    private var start = 0f
    private var since = 0L

    fun set(open: Boolean, now: Long) {
        if (open == isOpen) return
        start = progress(now)
        since = now
        isOpen = open
    }

    fun reset() {
        isOpen = false
        start = 0f
        since = 0L
    }

    /** 0 = arm down, 1 = hologram fully open. */
    fun progress(now: Long): Float {
        val elapsed = (now - since).toFloat()
        val value = if (isOpen) start + elapsed / openMillis else start - elapsed / closeMillis
        return value.coerceIn(0f, 1f)
    }

    companion object {
        // The arm leads and the hologram follows, overlapping a little so the gesture stays quick.
        private const val ARM_END = 0.6f
        private const val HOLOGRAM_START = 0.45f

        /** Arm height for [progress], eased: 0 = out of view, 1 = raised. */
        fun arm(progress: Float): Float = easeOut((progress / ARM_END).coerceIn(0f, 1f))

        /** Hologram strength for [progress]: 0 = off, 1 = fully projected. */
        fun hologram(progress: Float): Float =
            ((progress - HOLOGRAM_START) / (1f - HOLOGRAM_START)).coerceIn(0f, 1f)

        fun easeOut(value: Float): Float {
            val rest = 1f - value
            return 1f - rest * rest * rest
        }
    }
}
