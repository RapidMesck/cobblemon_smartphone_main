package com.nbp.cobblemon_smartphone.client.smartwatch

import com.nbp.cobblemon_smartphone.api.SmartphoneAction
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor

/**
 * One sector of the wheel. An empty slot has no [action]; a dimmed one has an action that can't be opened now.
 *
 * @param favorite which favorite this is, or null on the other pages
 */
data class WheelSlot(val action: SmartphoneAction?, val available: Boolean, val favorite: Int? = null) {
    /** A free favorite, where the player can put an app. */
    val isFreeFavorite: Boolean get() = action == null && favorite != null

    companion object {
        val EMPTY = WheelSlot(null, false)
    }
}

object WheelPages {
    const val SECTORS = 8

    /**
     * Splits the apps into pages of [SECTORS] slots.
     *
     * The first page holds the [favorites] (slot index -> action id), each always on the same sector so
     * the gesture can be memorized. The other enabled apps follow in home screen order. Without any known
     * favorite, the wheel starts directly on the home screen apps and the page to choose them comes last.
     *
     * @param enabled apps that can be opened now, in home screen order, including the hidden ones
     * @param registered finds an app even when it is disabled (missing upgrade), to show it dimmed
     */
    fun build(
        favorites: Map<Int, String>,
        enabled: List<SmartphoneAction>,
        isHidden: (String) -> Boolean,
        registered: (String) -> SmartphoneAction?
    ): List<List<WheelSlot>> {
        val enabledById = enabled.associateBy { it.id }
        val favoritePage = List(SECTORS) { index ->
            val id = favorites[index]
            val app = id?.let { enabledById[it] ?: registered(it) }
            WheelSlot(app, available = id in enabledById, favorite = index)
        }
        val favoriteIds = favoritePage.mapNotNull { it.action?.id }.toSet()

        val otherPages = enabled
            .filter { it.id !in favoriteIds && !isHidden(it.id) }
            .map { WheelSlot(it, true) }
            .chunked(SECTORS)
            .map { page -> page + List(SECTORS - page.size) { WheelSlot.EMPTY } }

        return if (favoriteIds.isEmpty()) otherPages.plusElement(favoritePage) else listOf(favoritePage) + otherPages
    }

    /** Sector in the direction ([x], [y]) from the center, clockwise from the top. +x is right and +y is down. */
    fun sectorAt(x: Float, y: Float): Int = floor(atan2(x, -y) / (2 * PI) * SECTORS + 0.5).toInt().mod(SECTORS)
}
