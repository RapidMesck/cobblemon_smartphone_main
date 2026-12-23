package com.nbp.cobblemon_smartphone.client.smartwatch

/**
 * Favorites of the wheel while the player edits them. Each app is on the wheel at most once.
 *
 * @param bindings slot -> action id, changed in place
 * @param isKnown false for apps that no longer exist: their slots count as free
 */
class FavoriteSlots(private val bindings: MutableMap<Int, String>, private val isKnown: (String) -> Boolean = { true }) {
    val count: Int get() = SLOTS.count { this[it] != null }

    operator fun get(slot: Int): String? = bindings[slot]?.takeIf(isKnown)

    fun slotOf(app: String): Int? = SLOTS.firstOrNull { this[it] == app }

    /** First free slot, clockwise from [start]. */
    fun nextFree(start: Int = 0): Int? = SLOTS.map { (start + it).mod(SLOTS.count()) }.firstOrNull { this[it] == null }

    /** Puts [app] on [slot]. When it comes from another slot, the two trade places. */
    fun put(slot: Int, app: String) {
        val origin = slotOf(app)
        val replaced = this[slot]
        if (origin != null) bindings.remove(origin)
        bindings[slot] = app
        if (origin != null && origin != slot && replaced != null) bindings[origin] = replaced
    }

    fun remove(slot: Int) {
        bindings.remove(slot)
    }

    /** Puts the first [apps] that aren't on the wheel yet on its free slots. */
    fun fill(apps: List<String>) {
        for (app in apps.filter { slotOf(it) == null }) put(nextFree() ?: return, app)
    }

    fun snapshot(): Map<Int, String> = bindings.toMap()

    fun restore(snapshot: Map<Int, String>) {
        bindings.clear()
        bindings.putAll(snapshot)
    }

    private companion object {
        val SLOTS = 0 until WheelPages.SECTORS
    }
}
