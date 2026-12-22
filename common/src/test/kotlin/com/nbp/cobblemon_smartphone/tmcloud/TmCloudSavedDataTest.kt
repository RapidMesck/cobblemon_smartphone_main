package com.nbp.cobblemon_smartphone.tmcloud

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class TmCloudSavedDataTest {

    @Test
    fun `addBlank and removeBlank never duplicate, underflow, or overflow`() {
        val data = TmCloudSavedData()
        val player = UUID.randomUUID()

        assertEquals(0, data.addBlank(player, 0))
        assertEquals(0, data.addBlank(player, -5))
        assertEquals(0, data.getBlankCount(player))

        assertEquals(12, data.addBlank(player, 12))
        assertEquals(12, data.getBlankCount(player))
        assertEquals(0, data.addBlank(player, 0))
        assertEquals(12, data.getBlankCount(player))

        // Clamp at Int.MAX_VALUE without wrapping negative
        val maxAdded = data.addBlank(player, Int.MAX_VALUE)
        assertEquals(Int.MAX_VALUE - 12, maxAdded)
        assertEquals(Int.MAX_VALUE, data.getBlankCount(player))
        assertEquals(0, data.addBlank(player, 10))

        // Withdrawals never exceed stored count
        assertEquals(0, data.removeBlank(player, 0))
        assertEquals(0, data.removeBlank(player, -1))
        assertEquals(64, data.removeBlank(player, 64))
        assertEquals(Int.MAX_VALUE - 64, data.getBlankCount(player))
    }

    @Test
    fun `addMove and removeMove normalize keys, isolate players, and prune zero entries`() {
        val data = TmCloudSavedData()
        val alice = UUID.randomUUID()
        val bob = UUID.randomUUID()

        assertEquals(0, data.addMove(alice, "   ", 5))
        assertEquals(0, data.addMove(alice, "earthquake", 0))
        assertEquals(0, data.addMove(alice, "earthquake", -3))

        assertEquals(2, data.addMove(alice, "  EarthQuake ", 2))
        assertEquals(1, data.addMove(alice, "earthquake", 1))
        assertEquals(3, data.getMoveCount(alice, "EARTHQUAKE"))
        assertEquals(0, data.getMoveCount(bob, "earthquake"))

        // Removing more than owned only removes what is actually stored
        assertEquals(3, data.removeMove(alice, "earthquake", 10))
        assertEquals(0, data.getMoveCount(alice, "earthquake"))
        assertFalse(data.getOrCreate(alice).tmCounts.containsKey("earthquake"))
        assertEquals(0, data.removeMove(alice, "earthquake", 1))

        // Overflow safety on move counts
        assertEquals(Int.MAX_VALUE, data.addMove(bob, "surf", Int.MAX_VALUE))
        assertEquals(0, data.addMove(bob, "surf", 5))
        assertTrue(data.getMoveCount(bob, "surf") == Int.MAX_VALUE)
    }
}
