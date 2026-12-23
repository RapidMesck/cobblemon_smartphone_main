package com.nbp.cobblemon_smartphone.client.notification

import com.cobblemon.mod.common.CobblemonSounds
import com.nbp.cobblemon_smartphone.actions.CalendarAction
import com.nbp.cobblemon_smartphone.actions.SocialAction
import com.nbp.cobblemon_smartphone.client.gui.DmThreadScreen
import com.nbp.cobblemon_smartphone.client.gui.SocialComponents
import com.nbp.cobblemon_smartphone.client.gui.SocialPostDetailScreen
import com.nbp.cobblemon_smartphone.client.gui.SocialProfileScreen
import com.nbp.cobblemon_smartphone.client.gui.SocialScreen
import com.nbp.cobblemon_smartphone.client.keybind.QuickActionDispatcher
import com.nbp.cobblemon_smartphone.client.social.CallState
import com.nbp.cobblemon_smartphone.client.social.SocialFeedCache
import com.nbp.cobblemon_smartphone.client.social.SocialMute
import com.nbp.cobblemon_smartphone.client.ui.hd.HdIconAtlas
import com.nbp.cobblemon_smartphone.client.ui.hd.HdUiPreferences
import com.nbp.cobblemon_smartphone.item.SmartphoneColor
import com.nbp.cobblemon_smartphone.network.packet.AnswerInvitePacket
import com.nbp.cobblemon_smartphone.network.packet.CallActionPacket
import com.nbp.cobblemon_smartphone.network.packet.SmartphoneNoticePacket
import com.nbp.cobblemon_smartphone.social.CallStatus
import com.nbp.cobblemon_smartphone.social.DmMessage
import com.nbp.cobblemon_smartphone.social.InteractionInvite
import com.nbp.cobblemon_smartphone.social.InteractionType
import com.nbp.cobblemon_smartphone.social.InviteAnswer
import com.nbp.cobblemon_smartphone.social.InviteOutcome
import com.nbp.cobblemon_smartphone.social.SocialNotificationType
import com.nbp.cobblemon_smartphone.social.SocialNotificationView
import com.nbp.cobblemon_smartphone.util.SmartphoneHelper
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import java.util.UUID

/** Turns what happens in the phone's apps into cards of the [NotificationCenter]. */
object PhoneNotifications {
    private const val CALL_KEY = "call"
    private const val NOTICE_KEY = "notice"
    private const val RESULT_MS = 4_000L
    private const val REMINDER_MS = 12_000L

    /** The server ends an invite. This only keeps its card for a moment longer, in case the server is late. */
    const val INVITE_GRACE_MS = 3_000L

    // --- Messages and social alerts ---

    fun message(otherUuid: UUID, otherName: String, message: DmMessage) {
        val key = messageKey(otherUuid)
        NotificationCenter.show(
            NotificationCard(
                key = key,
                kind = NotificationKind.MESSAGE,
                title = otherName,
                text = previewOf(message),
                sender = NotificationSender(otherUuid, otherName),
                count = (NotificationCenter.find(key)?.count ?: 0) + 1,
                onOpen = opensPhone { openSocial { color, phone -> DmThreadScreen(color, phone, otherUuid, otherName) } }
            )
        )
        playAlert(0.4f, 1.4f)
    }

    /** The conversation is open, so its card has nothing new to tell. */
    fun messagesRead(otherUuid: UUID) = NotificationCenter.dismiss(messageKey(otherUuid))

    private fun messageKey(otherUuid: UUID) = "message:$otherUuid"

    private fun previewOf(message: DmMessage): String = when {
        !HdUiPreferences.isMessagePreviewEnabled() -> lang("message_hidden")
        message.text.isNotBlank() -> message.text
        message.photo != null -> lang("message_photo")
        message.attachment != null ->
            lang("message_pokemon", message.attachment.nickname ?: SocialComponents.speciesName(message.attachment.species))
        else -> lang("message_hidden")
    }

    fun social(alert: SocialNotificationView) {
        playAlert(0.35f, 1.5f)
        // The game tells the player about their own captures in chat
        if (alert.actorUuid == Minecraft.getInstance().player?.uuid) return

        val kind = when (alert.type) {
            SocialNotificationType.LIKE -> NotificationKind.LIKE
            SocialNotificationType.COMMENT -> NotificationKind.COMMENT
            SocialNotificationType.FOLLOW -> NotificationKind.FOLLOW
            SocialNotificationType.MENTION -> NotificationKind.MENTION
        }
        // Likes of the same post share a card, so a popular post doesn't fill the screen
        val key = when (alert.type) {
            SocialNotificationType.LIKE -> "like:${alert.referenceId}"
            else -> "social:${alert.id}"
        }
        NotificationCenter.show(
            NotificationCard(
                key = key,
                kind = kind,
                title = alert.effectiveActorName,
                text = when (alert.type) {
                    SocialNotificationType.LIKE -> SocialComponents.lang("notif_liked_desc")
                    SocialNotificationType.COMMENT -> lang("commented", alert.message)
                    SocialNotificationType.FOLLOW -> SocialComponents.lang("notif_followed_desc")
                    SocialNotificationType.MENTION -> lang("mentioned", alert.message)
                },
                sender = NotificationSender(alert.actorUuid, alert.actorName, alert.skinUrl),
                count = (NotificationCenter.find(key)?.count ?: 0) + 1,
                onOpen = opensPhone { openAlert(alert) }
            )
        )
    }

    private fun openAlert(alert: SocialNotificationView) = openSocial { color, phone ->
        val post = SocialFeedCache.posts().find { it.id == alert.referenceId }
        when {
            alert.type == SocialNotificationType.FOLLOW -> SocialProfileScreen(
                color = color,
                smartphoneStack = phone,
                targetUuid = alert.actorUuid,
                fallbackName = alert.actorName,
                returnScreen = { SocialScreen(color, phone, initialTab = SocialScreen.Tab.NOTIFICATIONS) }
            )
            post != null -> SocialPostDetailScreen(color, phone, post)
            else -> SocialScreen(color, phone, initialTab = SocialScreen.Tab.NOTIFICATIONS)
        }
    }

    fun reminder(eventId: String, title: String, text: String) {
        NotificationCenter.show(
            NotificationCard(
                key = "reminder:$eventId",
                kind = NotificationKind.REMINDER,
                title = title,
                text = text,
                lifetimeMs = REMINDER_MS,
                onOpen = opensPhone { QuickActionDispatcher.launch(CalendarAction.id) }
            )
        )
        Minecraft.getInstance().player?.playSound(CobblemonSounds.POKEDEX_CLICK, 0.7f, 1.2f)
    }

    // --- Battle and trade invites ---

    fun invite(invite: InteractionInvite) {
        val text = when (invite.type) {
            InteractionType.BATTLE -> if (invite.incoming) "battle_invite" else "battle_waiting"
            InteractionType.TRADE -> if (invite.incoming) "trade_invite" else "trade_waiting"
        }
        NotificationCenter.show(
            NotificationCard(
                key = inviteKey(invite.id),
                kind = kindOf(invite.type),
                title = invite.otherName,
                text = lang(text),
                sender = NotificationSender(invite.otherUuid, invite.otherName),
                rank = if (invite.incoming) NotificationRank.REQUEST else NotificationRank.ONGOING,
                lifetimeMs = invite.lifetimeMs + INVITE_GRACE_MS,
                countdown = true,
                accept = if (invite.incoming) answer(invite, InviteAnswer.ACCEPT, "accept", HdIconAtlas.Icon.CHECK) else null,
                decline = if (invite.incoming) {
                    answer(invite, InviteAnswer.DECLINE, "decline", HdIconAtlas.Icon.CLOSE)
                } else {
                    answer(invite, InviteAnswer.CANCEL, "cancel", HdIconAtlas.Icon.CLOSE)
                }
            )
        )
        if (invite.incoming) playAlert(0.6f, 1.2f)
    }

    private fun answer(invite: InteractionInvite, answer: InviteAnswer, label: String, icon: HdIconAtlas.Icon) =
        NotificationButton(lang(label), icon) {
            NotificationCenter.dismiss(inviteKey(invite.id))
            AnswerInvitePacket(invite.id, answer).sendToServer()
        }

    fun inviteClosed(id: UUID, outcome: InviteOutcome) {
        // Without a card the player already knows how it ended: the answer was theirs
        val card = NotificationCenter.find(inviteKey(id)) ?: return
        val incoming = card.rank == NotificationRank.REQUEST
        val text = when (outcome) {
            InviteOutcome.ACCEPTED -> if (incoming) null else "invite_accepted"
            InviteOutcome.DECLINED -> if (incoming) null else "invite_declined"
            InviteOutcome.CANCELLED -> if (incoming) "invite_cancelled" else null
            InviteOutcome.EXPIRED -> if (incoming) "invite_expired" else "invite_unanswered"
            InviteOutcome.LEFT_GAME -> "invite_left_game"
            InviteOutcome.FAILED -> null
        }
        if (text == null) NotificationCenter.dismiss(card.key) else NotificationCenter.show(resultOf(card, lang(text)))
    }

    private fun inviteKey(id: UUID) = "invite:$id"

    private fun kindOf(type: InteractionType) = when (type) {
        InteractionType.BATTLE -> NotificationKind.BATTLE
        InteractionType.TRADE -> NotificationKind.TRADE
    }

    /** [card] once it is over: only what came out of it, for a moment. */
    private fun resultOf(card: NotificationCard, text: String, key: String = card.key, onOpen: (() -> Unit)? = null) = NotificationCard(
        key = key,
        kind = card.kind,
        title = card.title,
        text = text,
        sender = card.sender,
        lifetimeMs = RESULT_MS,
        onOpen = onOpen
    )

    // --- Calls ---

    /** Follows the call from [before], its status until now, to the one in [CallState]. */
    fun call(before: CallStatus, status: CallStatus, otherUuid: UUID, otherName: String) {
        val lasted = NotificationCenter.find(CALL_KEY)?.clockFrom?.let { System.currentTimeMillis() - it }
        if (status == CallStatus.IDLE) {
            // The player ended it and the card is already gone
            val card = NotificationCenter.find(CALL_KEY) ?: return
            val text = when (before) {
                CallStatus.INCOMING -> lang("call_missed")
                CallStatus.OUTGOING -> lang("call_unanswered")
                else -> lang("call_ended", clock(lasted ?: 0L))
            }
            val opensChat = opensPhone { openSocial { color, phone -> DmThreadScreen(color, phone, otherUuid, otherName) } }
            NotificationCenter.dismiss(CALL_KEY)
            // A new call must be able to come in while the result of the last one is still there
            NotificationCenter.show(resultOf(card, text, "$CALL_KEY:$otherUuid", opensChat))
            return
        }

        NotificationCenter.dismiss("$CALL_KEY:$otherUuid")
        NotificationCenter.show(
            NotificationCard(
                key = CALL_KEY,
                kind = NotificationKind.CALL,
                title = otherName,
                text = lang(if (status == CallStatus.INCOMING) "call_incoming" else "call_outgoing"),
                sender = NotificationSender(otherUuid, otherName),
                rank = if (status == CallStatus.INCOMING) NotificationRank.REQUEST else NotificationRank.ONGOING,
                lifetimeMs = null,
                clockFrom = if (status == CallStatus.IN_CALL) System.currentTimeMillis() else null,
                accept = if (status != CallStatus.INCOMING) null else NotificationButton(lang("answer"), HdIconAtlas.Icon.PHONE) {
                    CallActionPacket(CallActionPacket.Action.ACCEPT, otherUuid).sendToServer()
                },
                decline = when (status) {
                    CallStatus.INCOMING -> endCall("decline", CallActionPacket.Action.DECLINE, otherUuid)
                    CallStatus.IN_CALL -> endCall("hang_up", CallActionPacket.Action.HANGUP, otherUuid, hold = true)
                    else -> endCall("cancel", CallActionPacket.Action.HANGUP, otherUuid)
                }
            )
        )
    }

    /** The player ended the call from another place, like the conversation. */
    fun callEndedHere() = NotificationCenter.dismiss(CALL_KEY)

    private fun endCall(label: String, action: CallActionPacket.Action, otherUuid: UUID, hold: Boolean = false) =
        NotificationButton(lang(label), HdIconAtlas.Icon.CLOSE, hold) {
            NotificationCenter.dismiss(CALL_KEY)
            CallState.reset()
            CallActionPacket(action, otherUuid).sendToServer()
        }

    /** Minutes and seconds of a call. */
    fun clock(ms: Long): String {
        val seconds = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }

    // --- Notices ---

    fun notice(topic: SmartphoneNoticePacket.Topic, text: Component) {
        val (kind, title) = when (topic) {
            SmartphoneNoticePacket.Topic.BATTLE -> NotificationKind.BATTLE to "battle"
            SmartphoneNoticePacket.Topic.TRADE -> NotificationKind.TRADE to "trade"
            SmartphoneNoticePacket.Topic.CALL -> NotificationKind.CALL to "call"
        }
        NotificationCenter.show(
            NotificationCard(key = NOTICE_KEY, kind = kind, title = lang(title), text = text.string, lifetimeMs = RESULT_MS)
        )
    }

    /** Shows where the notifications will be, right after the player chooses the side. */
    fun sample() = NotificationCenter.show(
        NotificationCard(
            key = NOTICE_KEY,
            kind = NotificationKind.MENTION,
            title = lang("sample_title"),
            text = lang("sample_text"),
            lifetimeMs = RESULT_MS
        )
    )

    // --- Opening the apps ---

    /** [open], or null while the player has no phone to open it on. */
    private fun opensPhone(open: () -> Unit): (() -> Unit)? {
        val player = Minecraft.getInstance().player ?: return null
        return open.takeIf { SmartphoneHelper.getSmartphone(player) != null }
    }

    private fun openSocial(screen: (SmartphoneColor, ItemStack) -> Screen) =
        QuickActionDispatcher.launchInto(SocialAction.id, screen)

    private fun playAlert(volume: Float, pitch: Float) {
        if (SocialMute.prefs.allowsSound()) {
            Minecraft.getInstance().player?.playSound(CobblemonSounds.POKEDEX_OPEN, volume, pitch)
        }
    }

    private fun lang(key: String, vararg args: Any): String =
        Component.translatable("cobblemon_smartphone.notification.$key", *args).string
}
