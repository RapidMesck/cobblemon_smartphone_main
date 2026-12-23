package com.nbp.cobblemon_smartphone.client.smartwatch

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FavoriteSlotsTest {
    private val bindings = mutableMapOf(0 to "bag", 3 to "map")
    private val slots = FavoriteSlots(bindings)

    @Test
    fun `an app can only be on one slot`() {
        slots.put(5, "bag")
        assertEquals(mapOf(3 to "map", 5 to "bag"), bindings)
        assertEquals(5, slots.slotOf("bag"))
        assertEquals(2, slots.count)
    }

    @Test
    fun `an app moved over another trades places with it`() {
        slots.put(3, "bag")
        assertEquals(mapOf(0 to "map", 3 to "bag"), bindings)
    }

    @Test
    fun `a new app replaces the one on the slot`() {
        slots.put(3, "radio")
        assertEquals(mapOf(0 to "bag", 3 to "radio"), bindings)
        assertNull(slots.slotOf("map"))
    }

    @Test
    fun `putting an app where it already is changes nothing`() {
        slots.put(3, "map")
        assertEquals(mapOf(0 to "bag", 3 to "map"), bindings)
    }

    @Test
    fun `free slots are found clockwise and around the top`() {
        assertEquals(1, slots.nextFree())
        assertEquals(4, slots.nextFree(3))
        for (slot in 4..7) slots.put(slot, "app$slot")
        assertEquals(1, slots.nextFree(3))
    }

    @Test
    fun `filling keeps the favorites and skips the apps already there`() {
        slots.fill(listOf("map", "a", "b", "bag", "c", "d", "e", "f", "g", "h"))
        assertEquals(listOf("bag", "a", "b", "map", "c", "d", "e", "f"), (0 until 8).map { slots[it] })
        assertNull(slots.nextFree())
    }

    @Test
    fun `clearing can be undone`() {
        val before = slots.snapshot()
        slots.restore(emptyMap())
        assertEquals(0, slots.count)
        slots.restore(before)
        assertEquals(mapOf(0 to "bag", 3 to "map"), bindings)
    }

    @Test
    fun `the slot of a removed app is free`() {
        val slots = FavoriteSlots(bindings) { it != "map" }
        assertNull(slots[3])
        assertEquals(1, slots.count)
        slots.put(3, "bag")
        assertEquals(mapOf(3 to "bag"), bindings)
    }
}
