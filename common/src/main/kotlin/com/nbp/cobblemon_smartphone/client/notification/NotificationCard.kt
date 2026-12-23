package com.nbp.cobblemon_smartphone.client.notification

import com.nbp.cobblemon_smartphone.client.ui.hd.HdColorSpec
import com.nbp.cobblemon_smartphone.client.ui.hd.HdIconAtlas
import java.util.UUID

/** What a notification is about, which gives its icon and color. */
enum class NotificationKind(val icon: HdIconAtlas.Icon, val accent: HdColorSpec) {
    MESSAGE(HdIconAtlas.Icon.MESSAGE, HdColorSpec.Token("primary")),
    BATTLE(HdIconAtlas.Icon.SWORDS, HdColorSpec.Fixed(0xFFE0563F.toInt())),
    TRADE(HdIconAtlas.Icon.TRADE, HdColorSpec.Fixed(0xFF9B6BDF.toInt())),
    CALL(HdIconAtlas.Icon.PHONE, HdColorSpec.Token("success")),
    LIKE(HdIconAtlas.Icon.HEART_FILLED, HdColorSpec.Fixed(0xFFE0315C.toInt())),
    COMMENT(HdIconAtlas.Icon.MESSAGE, HdColorSpec.Token("primary")),
    FOLLOW(HdIconAtlas.Icon.USER, HdColorSpec.Fixed(0xFFD99A1C.toInt())),
    MENTION(HdIconAtlas.Icon.BELL, HdColorSpec.Token("primary")),
    REMINDER(HdIconAtlas.Icon.BELL, HdColorSpec.Fixed(0xFFD99A1C.toInt()))
}

/** Which cards come first, and which of them wait for the player. */
enum class NotificationRank {
    /** Asks for an answer. The oldest stays on top, so a new one never slips under the player's finger. */
    REQUEST,

    /** Something the player started or takes part in, like an unanswered invite or a call. */
    ONGOING,

    /** Just tells something and goes away by itself. The newest is on top. */
    PASSING
}

/** The player a notification comes from. */
data class NotificationSender(val uuid: UUID, val name: String, val skinUrl: String? = null)

/**
 * @property hold the key must be held, so that a call isn't hung up by a slip
 */
class NotificationButton(
    val label: String,
    val icon: HdIconAtlas.Icon,
    val hold: Boolean = false,
    val press: () -> Unit
)

/**
 * One notification as shown on the screen. Cards are never changed: showing another one with the same [key]
 * takes the place of the first.
 *
 * @property lifetimeMs how long it stays, or null to stay until something removes it
 * @property countdown the lifetime is a deadline of the server, so it is shown and nothing stops it
 * @property clockFrom shows the time since then instead of [text]
 * @property count how many notifications this card stands for
 */
class NotificationCard(
    val key: String,
    val kind: NotificationKind,
    val title: String,
    val text: String,
    val sender: NotificationSender? = null,
    val rank: NotificationRank = NotificationRank.PASSING,
    val lifetimeMs: Long? = PASSING_MS,
    val countdown: Boolean = false,
    val clockFrom: Long? = null,
    val count: Int = 1,
    val accept: NotificationButton? = null,
    val decline: NotificationButton? = null,
    val onOpen: (() -> Unit)? = null
) {
    companion object {
        const val PASSING_MS = 6_000L
    }
}
