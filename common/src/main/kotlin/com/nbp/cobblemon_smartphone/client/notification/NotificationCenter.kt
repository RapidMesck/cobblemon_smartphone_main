package com.nbp.cobblemon_smartphone.client.notification

import com.cobblemon.mod.common.CobblemonSounds
import com.nbp.cobblemon_smartphone.client.keybind.SmartphoneKeybinds
import com.nbp.cobblemon_smartphone.client.notification.NotificationQueue.Entry
import net.minecraft.Util
import net.minecraft.client.Minecraft

/**
 * Every notification of the phone goes through here: messages, invites, calls, social alerts and reminders.
 * [NotificationOverlay] draws them, and two keys answer whichever card needs it.
 */
object NotificationCenter {
    /** How long the decline key is held to press a [NotificationButton.hold] button. */
    const val HOLD_MS = 700L

    /** A key pressed this soon after its card came up was meant for something else. */
    private const val REACTION_MS = 350L

    private val queue = NotificationQueue()
    private var lastTick = 0L

    private val acceptKey = KeyTarget { it.card.accept != null || it.card.onOpen != null }
    private val declineKey = KeyTarget { it.card.decline?.hold == false }

    private var held: Entry? = null
    private var heldFrom = 0L

    /** The card that answers to a key, and since when. */
    private class KeyTarget(private val answers: (Entry) -> Boolean) {
        private var known: Entry? = null
        private var readyAt = 0L

        fun current(): Entry? = queue.visible().firstOrNull(answers)

        fun update(now: Long, blocked: Boolean) {
            val target = current()
            if (target !== known || blocked) readyAt = now + REACTION_MS
            known = target
        }

        /** The card, as long as the player had the time to see it. */
        fun ready(now: Long): Entry? = current()?.takeIf { it === known && now >= readyAt }
    }

    fun visible(): List<Entry> = queue.visible()
    fun hiddenCount(): Int = queue.hiddenCount()
    fun find(key: String): NotificationCard? = queue.find(key)?.card

    /** The cards the two keys act on now. The overlay only shows a key on them. */
    fun acceptTarget(): Entry? = acceptKey.current()
    fun declineTarget(): Entry? = declineKey.current() ?: queue.visible().firstOrNull { it.card.decline != null }

    fun show(card: NotificationCard) = queue.show(card)

    fun dismiss(key: String) {
        queue.remove(key)
    }

    fun clear() {
        queue.clear()
        held = null
        lastTick = 0L
    }

    /** How much of the hold on [entry]'s button is done, from 0 to 1. */
    fun holdProgress(entry: Entry): Float =
        if (held !== entry) 0f else ((Util.getMillis() - heldFrom).toFloat() / HOLD_MS).coerceIn(0f, 1f)

    fun tick() {
        val minecraft = Minecraft.getInstance()
        if (minecraft.player == null) return
        val now = Util.getMillis()
        val elapsed = if (lastTick == 0L) 0L else now - lastTick
        lastTick = now

        // Less of the menu is covered
        queue.newsLimit = if (minecraft.screen == null) NotificationQueue.MAX_NEWS else 1

        // A player who is away or hid the HUD still gets to see the news later
        val shown = NotificationOverlay.isShown()
        val unseen = !minecraft.isWindowActive || minecraft.isPaused || !shown
        queue.advance(elapsed) { unseen || NotificationOverlay.isHovered(it) }

        // The key that sent a chat message or closed a menu must not answer a card as well, nor one out of sight
        val blocked = minecraft.screen != null || !shown
        acceptKey.update(now, blocked)
        declineKey.update(now, blocked)
        tickHold(now)
    }

    /** Accept key: takes the first request, or opens the news on top. */
    fun pressAccept() {
        if (!NotificationOverlay.isShown()) return
        val entry = acceptKey.ready(Util.getMillis()) ?: return
        activate(entry)
    }

    /** Decline key: refuses or cancels, hangs up when held, and otherwise puts away the news on top. */
    fun pressDecline() {
        if (!NotificationOverlay.isShown()) return
        val now = Util.getMillis()
        if (declineKey.current() != null) {
            declineKey.ready(now)?.card?.decline?.let(::press)
            return
        }
        if (held != null) return
        val holdable = queue.visible().firstOrNull { it.card.decline?.hold == true }
        if (holdable != null) {
            held = holdable
            heldFrom = now
        } else {
            dismissNews()
        }
    }

    private fun tickHold(now: Long) {
        val entry = held ?: return
        val button = entry.card.decline
        when {
            button == null || queue.visible().none { it === entry } -> held = null
            now - heldFrom >= HOLD_MS -> {
                held = null
                press(button)
            }
            !SmartphoneKeybinds.NOTIFICATION_DECLINE.isDown -> {
                held = null
                dismissNews()
            }
        }
    }

    private fun dismissNews() {
        queue.visible().firstOrNull { it.card.rank == NotificationRank.PASSING }?.let { queue.remove(it.card.key) }
    }

    /** Presses the main button of [entry], or opens it. */
    fun activate(entry: Entry) {
        val card = entry.card
        when {
            card.accept != null -> press(card.accept)
            card.onOpen != null -> {
                queue.remove(card.key)
                card.onOpen.invoke()
            }
        }
    }

    fun press(button: NotificationButton) {
        Minecraft.getInstance().player?.playSound(CobblemonSounds.POKEDEX_CLICK, 0.5f, 1f)
        button.press()
    }
}
