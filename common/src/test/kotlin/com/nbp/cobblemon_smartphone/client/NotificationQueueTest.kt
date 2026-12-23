package com.nbp.cobblemon_smartphone.client

import com.nbp.cobblemon_smartphone.client.notification.NotificationCard
import com.nbp.cobblemon_smartphone.client.notification.NotificationKind
import com.nbp.cobblemon_smartphone.client.notification.NotificationQueue
import com.nbp.cobblemon_smartphone.client.notification.NotificationRank
import com.nbp.cobblemon_smartphone.client.notification.PhoneNotifications
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NotificationQueueTest {
    private val queue = NotificationQueue(maxVisible = 3)

    private fun card(
        key: String,
        rank: NotificationRank = NotificationRank.PASSING,
        lifetime: Long? = 1_000L,
        countdown: Boolean = false
    ) = NotificationCard(key, NotificationKind.MESSAGE, key, "", rank = rank, lifetimeMs = lifetime, countdown = countdown)

    private fun keys() = queue.all().map { it.card.key }
    private fun shown() = queue.visible().map { it.card.key }

    @Test
    fun `requests stay on top in the order they came`() {
        queue.show(card("news"))
        queue.show(card("call", NotificationRank.ONGOING))
        queue.show(card("battle", NotificationRank.REQUEST))
        queue.show(card("trade", NotificationRank.REQUEST))
        assertEquals(listOf("battle", "trade", "call", "news"), keys())
    }

    @Test
    fun `newest news comes first`() {
        listOf("a", "b", "c").forEach { queue.show(card(it)) }
        assertEquals(listOf("c", "b", "a"), keys())
        // Another message of the same conversation brings it back to the top
        queue.show(card("a"))
        assertEquals(listOf("a", "c", "b"), keys())
    }

    @Test
    fun `an ongoing card that changes keeps its place`() {
        queue.show(card("first", NotificationRank.ONGOING, lifetime = null))
        queue.show(card("second", NotificationRank.ONGOING, lifetime = null))
        val first = queue.find("first")
        queue.show(card("first", NotificationRank.ONGOING, lifetime = null))
        assertEquals(listOf("first", "second"), keys())
        assertSame(first, queue.find("first"))
        // Once it is over it is only news, and counts as another card for the keys
        queue.show(card("first"))
        assertEquals(listOf("second", "first"), keys())
        assertNotSame(first, queue.find("first"))
    }

    @Test
    fun `cards leave when their time is over`() {
        queue.show(card("call", NotificationRank.ONGOING, lifetime = null))
        queue.show(card("short", NotificationRank.ONGOING, lifetime = 500L))
        queue.show(card("long"))
        queue.advance(499L)
        assertEquals(1L, queue.find("short")!!.leftMs)
        queue.advance(1L)
        assertEquals(listOf("call", "long"), keys())
        queue.advance(1_000_000L)
        assertEquals(listOf("call"), keys())
    }

    @Test
    fun `news waits until it can be seen`() {
        listOf("a", "b", "c", "d").forEach { queue.show(card(it)) }
        assertEquals(listOf("d", "c"), shown())
        assertEquals(2, queue.hiddenCount())
        queue.advance(900L)
        assertEquals(1_000L, queue.find("b")!!.leftMs)
        queue.advance(200L)
        assertEquals(listOf("b", "a"), keys())
    }

    @Test
    fun `news makes room for what needs the player`() {
        listOf("a", "b").forEach { queue.show(card(it)) }
        assertEquals(listOf("b", "a"), shown())
        queue.newsLimit = 1
        assertEquals(listOf("b"), shown())
        queue.newsLimit = 2
        queue.show(card("call", NotificationRank.ONGOING))
        assertEquals(listOf("call", "b"), shown())
        assertEquals(1, queue.hiddenCount())
        queue.show(card("battle", NotificationRank.REQUEST))
        assertEquals(listOf("battle", "call", "b"), shown())
        listOf("trade", "other").forEach { queue.show(card(it, NotificationRank.REQUEST)) }
        assertEquals(listOf("battle", "trade", "other"), shown())
        assertEquals(3, queue.hiddenCount())
    }

    @Test
    fun `nothing stops the deadline of an invite`() {
        queue.show(card("news"))
        queue.show(card("invite", NotificationRank.REQUEST, countdown = true))
        queue.advance(600L) { true }
        assertEquals(1_000L, queue.find("news")!!.leftMs)
        assertEquals(400L, queue.find("invite")!!.leftMs)
        queue.advance(400L) { true }
        assertEquals(listOf("news"), keys())
    }

    @Test
    fun `cards can be removed`() {
        queue.show(card("a"))
        assertTrue(queue.remove("a"))
        assertFalse(queue.remove("a"))
        queue.show(card("b"))
        queue.clear()
        assertTrue(queue.all().isEmpty())
    }

    @Test
    fun `call clock`() {
        assertEquals("0:00", PhoneNotifications.clock(-5L))
        assertEquals("0:59", PhoneNotifications.clock(59_999L))
        assertEquals("61:01", PhoneNotifications.clock(3_661_000L))
    }
}
