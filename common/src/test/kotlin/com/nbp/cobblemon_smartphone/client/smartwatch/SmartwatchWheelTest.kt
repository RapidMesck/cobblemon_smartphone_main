package com.nbp.cobblemon_smartphone.client.smartwatch

import com.nbp.cobblemon_smartphone.api.SmartphoneAction
import net.minecraft.resources.ResourceLocation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class SmartwatchWheelTest {
    private class FakeApp(override val id: String) : SmartphoneAction {
        override val texture: ResourceLocation = ResourceLocation.fromNamespaceAndPath("test", id)
        override val hoverTexture: ResourceLocation = texture
        override fun onClick() = Unit
    }

    private val apps = (1..11).map { FakeApp("app$it") }

    private fun build(
        favorites: Map<Int, String> = emptyMap(),
        enabled: List<SmartphoneAction> = apps,
        hidden: Set<String> = emptySet()
    ) = WheelPages.build(favorites, enabled, { it in hidden }, { id -> apps.firstOrNull { it.id == id } })

    private fun List<WheelSlot>.ids() = map { it.action?.id }

    // --- Pages ---

    @Test
    fun `favorites keep their own sector and are not repeated on the next pages`() {
        val pages = build(favorites = mapOf(0 to "app5", 6 to "app2"))

        assertEquals(listOf("app5", null, null, null, null, null, "app2", null), pages[0].ids())
        assertEquals(listOf("app1", "app3", "app4", "app6", "app7", "app8", "app9", "app10"), pages[1].ids())
        assertEquals(listOf("app11") + List(7) { null }, pages[2].ids())
        assertEquals(3, pages.size)
        assertTrue(pages.all { it.size == WheelPages.SECTORS })
    }

    @Test
    fun `without favorites the wheel starts on the home screen apps and ends on the page to choose them`() {
        val pages = build()

        assertEquals((1..8).map { "app$it" }, pages[0].ids())
        assertEquals(3, pages.size)
        assertTrue(pages[2].all { it.isFreeFavorite })
    }

    @Test
    fun `only the free favorites can receive an app`() {
        val pages = build(favorites = mapOf(0 to "app5", 6 to "app2"))

        assertEquals(listOf(1, 2, 3, 4, 5, 7), pages[0].filter { it.isFreeFavorite }.map { it.favorite })
        assertTrue(pages.drop(1).flatten().none { it.isFreeFavorite })
    }

    @Test
    fun `a favorite without its upgrade is shown but unavailable`() {
        val pages = build(favorites = mapOf(1 to "app3"), enabled = apps - apps[2])

        assertEquals("app3", pages[0][1].action?.id)
        assertFalse(pages[0][1].available)
        assertTrue(pages[1].none { it.action?.id == "app3" })
    }

    @Test
    fun `a favorite of a removed app and a slot past the wheel are ignored`() {
        assertEquals((1..8).map { "app$it" }, build(favorites = mapOf(0 to "gone:app", 9 to "app1"))[0].ids())
    }

    @Test
    fun `hidden apps only appear when they are favorites`() {
        val pages = build(favorites = mapOf(0 to "app1"), hidden = setOf("app1", "app2"))

        assertEquals("app1", pages[0][0].action?.id)
        assertTrue(pages.flatten().none { it.action?.id == "app2" })
    }

    @Test
    fun `there is always one page`() {
        val pages = build(enabled = emptyList())
        assertEquals(1, pages.size)
        assertTrue(pages[0].all { it.isFreeFavorite })
    }

    // --- Selection ---

    @Test
    fun `resting in the center selects nothing`() {
        val cursor = WheelCursor()
        assertNull(cursor.sector())
        cursor.move(WheelCursor.RADIUS * 0.3, 0.0)
        assertNull(cursor.sector())
    }

    @Test
    fun `sectors go clockwise from the top and switch halfway between two icons`() {
        for (sector in 0 until 8) {
            for (offset in listOf(-22.0, 0.0, 22.0)) {
                val angle = (sector * 45 + offset) * PI / 180
                val cursor = WheelCursor()
                cursor.move(sin(angle) * WheelCursor.RADIUS, -cos(angle) * WheelCursor.RADIUS)
                assertEquals(sector, cursor.sector(), "sector $sector, offset $offset")
            }
        }
    }

    @Test
    fun `reversing the mouse after a long swipe reaches the other side`() {
        val cursor = WheelCursor()
        cursor.move(5000.0, 0.0)
        assertEquals(2, cursor.sector())
        cursor.move(-1.5 * WheelCursor.RADIUS, 0.0)
        assertEquals(6, cursor.sector())
    }

    // --- Controller stick ---

    private fun WheelCursor.pointFor(ticks: Int, x: Float, y: Float) = repeat(ticks) { point(x, y) }

    @Test
    fun `the stick aims where it points without having to reach the edge`() {
        val cursor = WheelCursor()
        cursor.point(0.6f, 0f)
        assertEquals(2, cursor.sector())
        cursor.point(0f, 0.6f)
        assertEquals(4, cursor.sector())
    }

    @Test
    fun `releasing the stick keeps the aim for a moment and then clears it`() {
        val cursor = WheelCursor()
        cursor.point(-1f, 0f)
        cursor.point(-0.3f, 0.3f)
        cursor.pointFor(WheelCursor.STICK_HOLD_TICKS - 2, 0f, 0f)
        assertEquals(6, cursor.sector())
        cursor.point(0f, 0f)
        assertNull(cursor.sector())
    }

    @Test
    fun `aiming again restarts the wait`() {
        val cursor = WheelCursor()
        repeat(3) {
            cursor.point(0f, -1f)
            cursor.pointFor(WheelCursor.STICK_HOLD_TICKS - 1, 0f, 0f)
        }
        assertEquals(0, cursor.sector())
    }

    @Test
    fun `a resting stick doesn't take the aim from the mouse`() {
        val cursor = WheelCursor()
        cursor.move(WheelCursor.RADIUS, 0.0)
        cursor.pointFor(50, 0f, 0f)
        assertEquals(2, cursor.sector())

        cursor.point(0f, 1f)
        cursor.move(0.0, -2 * WheelCursor.RADIUS)
        cursor.pointFor(50, 0f, 0f)
        assertEquals(0, cursor.sector())
    }

    @Test
    fun `a still mouse doesn't hold the aim of a released stick`() {
        val cursor = WheelCursor()
        cursor.point(1f, 0f)
        repeat(WheelCursor.STICK_HOLD_TICKS) {
            cursor.move(0.0, 0.0)
            cursor.point(0f, 0f)
        }
        assertNull(cursor.sector())
    }

    // --- Animation ---

    @Test
    fun `timeline opens, holds and closes`() {
        val timeline = WheelTimeline(300f, 200f)
        assertEquals(0f, timeline.progress(1_000))
        timeline.set(true, 1_000)
        assertEquals(0.5f, timeline.progress(1_150), 1e-4f)
        assertEquals(1f, timeline.progress(9_000))
        timeline.set(false, 9_000)
        assertEquals(0.5f, timeline.progress(9_100), 1e-4f)
        assertEquals(0f, timeline.progress(9_200))
    }

    @Test
    fun `closing halfway continues from the current position`() {
        val timeline = WheelTimeline(300f, 200f)
        timeline.set(true, 1_000)
        timeline.set(false, 1_150)
        assertEquals(0.5f, timeline.progress(1_150), 1e-4f)
        timeline.set(true, 1_200)
        assertEquals(0.25f, timeline.progress(1_200), 1e-4f)
    }

    @Test
    fun `the hologram only turns on once the arm is almost up`() {
        assertEquals(0f, WheelTimeline.hologram(0.45f))
        assertTrue(WheelTimeline.arm(0.45f) > 0.9f)
        assertEquals(1f, WheelTimeline.arm(1f))
        assertEquals(1f, WheelTimeline.hologram(1f))
    }
}
