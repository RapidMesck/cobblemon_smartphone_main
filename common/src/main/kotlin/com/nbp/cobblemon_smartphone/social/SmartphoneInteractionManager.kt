package com.nbp.cobblemon_smartphone.social

import com.cobblemon.mod.common.CobblemonNetwork.sendPacket
import com.cobblemon.mod.common.api.scheduling.afterOnServer
import com.cobblemon.mod.common.battles.BattleBuilder
import com.cobblemon.mod.common.battles.ErroredBattleStart
import com.cobblemon.mod.common.net.messages.client.trade.TradeStartedPacket
import com.cobblemon.mod.common.trade.ActiveTrade
import com.cobblemon.mod.common.trade.PlayerTradeParticipant
import com.cobblemon.mod.common.trade.TradeManager
import com.cobblemon.mod.common.util.isInBattle
import com.cobblemon.mod.common.util.party
import com.mojang.brigadier.context.CommandContext
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.network.packet.InviteClosedPacket
import com.nbp.cobblemon_smartphone.network.packet.InvitePacket
import com.nbp.cobblemon_smartphone.network.packet.SmartphoneNoticePacket
import com.nbp.cobblemon_smartphone.util.MutedPlayersStorage
import com.nbp.cobblemon_smartphone.util.SocialMuteStorage
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Battle and trade invites between two phones. The server owns every invite; the players only see them as
 * notification cards and send back an answer.
 */
object SmartphoneInteractionManager {
    private const val EXPIRY_SECONDS = 30L

    data class InteractionRequest(
        val id: UUID = UUID.randomUUID(),
        val type: InteractionType,
        val senderUuid: UUID,
        val senderName: String,
        val targetUuid: UUID,
        val targetName: String,
        val createdAt: Long = System.currentTimeMillis(),
        val expirySeconds: Long = EXPIRY_SECONDS
    ) {
        fun isExpired(): Boolean = System.currentTimeMillis() > createdAt + (expirySeconds * 1000L)
    }

    private val pendingRequests = ConcurrentHashMap<UUID, InteractionRequest>()

    fun onLogout(player: ServerPlayer) {
        val left = pendingRequests.values.filter { it.senderUuid == player.uuid || it.targetUuid == player.uuid }
        for (request in left) {
            if (pendingRequests.remove(request.id) == null) continue
            val other = if (request.senderUuid == player.uuid) request.targetUuid else request.senderUuid
            player.server.playerList.getPlayer(other)?.closeInvite(request, InviteOutcome.LEFT_GAME)
        }
    }

    fun sendRequest(sender: ServerPlayer, targetUuid: UUID, type: InteractionType) {
        val server = sender.server ?: return

        if (!isInteractionEnabled(sender, type)) return

        if (sender.uuid == targetUuid) return

        val target = server.playerList.getPlayer(targetUuid)
            ?: return sender.notice(type, "message.nbp.social.target_offline")

        // Mutual follow requirement: both players must follow each other
        val socialData = SocialData.get(server)
        if (!socialData.isMutualFollow(sender.uuid, target.uuid)) {
            return sender.notice(type, "message.nbp.social.mutual_follow_required")
        }

        // The other player can refuse every invite, only this player's, or be in Do Not Disturb
        if (socialData.findProfile(target.uuid)?.acceptInteractions == false ||
            !SocialMuteStorage.readPrefs(target).allowsInvites() ||
            MutedPlayersStorage.isMuted(target, sender.uuid)
        ) {
            return sender.notice(type, "message.nbp.social.interactions_disabled_target")
        }

        obstacle(type, sender, target)?.let { return sender.notice(type, it) }

        val pending = pendingRequests.values.filter { it.type == type && !it.isExpired() }
        if (pending.any { it.senderUuid == sender.uuid && it.targetUuid == target.uuid }) {
            return sender.notice(type, "message.nbp.social.request_already_sent")
        }

        // Both invited each other, so there is nothing left to ask
        val mutual = pending.firstOrNull { it.senderUuid == target.uuid && it.targetUuid == sender.uuid }
        if (mutual != null) {
            acceptRequest(sender, mutual.id)
            return
        }

        val allowCustomNames = CobblemonSmartphone.config.social.allowCustomDisplayNames
        val request = InteractionRequest(
            type = type,
            senderUuid = sender.uuid,
            senderName = socialData.resolveDisplayName(sender.uuid, sender.gameProfile.name, allowCustomNames),
            targetUuid = target.uuid,
            targetName = socialData.resolveDisplayName(target.uuid, target.gameProfile.name, allowCustomNames)
        )
        pendingRequests[request.id] = request
        val lifetime = request.expirySeconds * 1000L
        InvitePacket(InteractionInvite(request.id, type, false, target.uuid, request.targetName, lifetime)).sendToPlayer(sender)
        InvitePacket(InteractionInvite(request.id, type, true, sender.uuid, request.senderName, lifetime)).sendToPlayer(target)

        afterOnServer(seconds = EXPIRY_SECONDS.toFloat()) {
            if (pendingRequests.remove(request.id) != null) closeForBoth(server, request, InviteOutcome.EXPIRED)
        }
    }

    /** Accepts the invite [requestId], or the newest one this player got. */
    fun acceptRequest(acceptingPlayer: ServerPlayer, requestId: UUID?): Boolean {
        val server = acceptingPlayer.server ?: return false
        val request = take(requestId) { it.targetUuid == acceptingPlayer.uuid }
        if (request == null) {
            acceptingPlayer.notice(InteractionType.BATTLE, "message.nbp.social.request_expired")
            return false
        }

        val started = start(server, acceptingPlayer, request)
        closeForBoth(server, request, if (started) InviteOutcome.ACCEPTED else InviteOutcome.FAILED)
        return started
    }

    private fun start(server: MinecraftServer, acceptingPlayer: ServerPlayer, request: InteractionRequest): Boolean {
        if (!isInteractionEnabled(acceptingPlayer, request.type)) return false

        val sender = server.playerList.getPlayer(request.senderUuid)
        if (sender == null) {
            acceptingPlayer.notice(request.type, "message.nbp.social.target_offline")
            return false
        }

        // Mutual follow requirement: both players must still follow each other
        if (!SocialData.get(server).isMutualFollow(sender.uuid, acceptingPlayer.uuid)) {
            acceptingPlayer.notice(request.type, "message.nbp.social.mutual_follow_required")
            return false
        }

        val obstacle = obstacle(request.type, acceptingPlayer, sender)
        if (obstacle != null) {
            acceptingPlayer.notice(request.type, obstacle)
            obstacle(request.type, sender, acceptingPlayer)?.let { sender.notice(request.type, it) }
            return false
        }

        return when (request.type) {
            InteractionType.BATTLE -> {
                val result = BattleBuilder.pvp1v1(sender, acceptingPlayer)
                if (result is ErroredBattleStart) {
                    result.sendTo(sender)
                    result.sendTo(acceptingPlayer)
                }
                result !is ErroredBattleStart
            }
            InteractionType.TRADE -> startRemoteTrade(sender, acceptingPlayer)
        }
    }

    private fun startRemoteTrade(sender: ServerPlayer, receiver: ServerPlayer): Boolean {
        return try {
            val trade = ActiveTrade(PlayerTradeParticipant(receiver), PlayerTradeParticipant(sender))
            val field = TradeManager::class.java.getDeclaredField("activeTrades").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val activeTrades = field.get(TradeManager) as MutableList<ActiveTrade>
            activeTrades.add(trade)

            sender.sendPacket(
                TradeStartedPacket(
                    sender.uuid,
                    receiver.name.plainCopy(),
                    trade.player1.party.mapNullPreserving(TradeStartedPacket::TradeablePokemon)
                )
            )
            receiver.sendPacket(
                TradeStartedPacket(
                    receiver.uuid,
                    sender.name.plainCopy(),
                    trade.player2.party.mapNullPreserving(TradeStartedPacket::TradeablePokemon)
                )
            )
            true
        } catch (e: Exception) {
            CobblemonSmartphone.LOGGER.error("Failed to start remote trade between ${sender.gameProfile.name} and ${receiver.gameProfile.name}", e)
            sender.notice(InteractionType.TRADE, "message.nbp.social.trade_error")
            receiver.notice(InteractionType.TRADE, "message.nbp.social.trade_error")
            false
        }
    }

    /** Declines the invite [requestId], or the newest one this player got. */
    fun declineRequest(decliningPlayer: ServerPlayer, requestId: UUID?): Boolean {
        val server = decliningPlayer.server ?: return false
        val request = take(requestId) { it.targetUuid == decliningPlayer.uuid }
        if (request == null) {
            decliningPlayer.notice(InteractionType.BATTLE, "message.nbp.social.request_expired")
            return false
        }
        closeForBoth(server, request, InviteOutcome.DECLINED)
        return true
    }

    /** Takes back an invite this player sent. */
    fun cancelRequest(sender: ServerPlayer, requestId: UUID) {
        val server = sender.server ?: return
        val request = take(requestId) { it.senderUuid == sender.uuid } ?: return
        closeForBoth(server, request, InviteOutcome.CANCELLED)
    }

    /** Removes the invite [requestId], or the newest one, as long as it is still valid and [allowed] for the player. */
    private fun take(requestId: UUID?, allowed: (InteractionRequest) -> Boolean): InteractionRequest? {
        val request = pendingRequests.values
            .filter { (requestId == null || it.id == requestId) && !it.isExpired() && allowed(it) }
            .maxByOrNull { it.createdAt } ?: return null
        return pendingRequests.remove(request.id)
    }

    /** Text key telling [viewer] why these two can't battle or trade now, or null when they can. */
    private fun obstacle(type: InteractionType, viewer: ServerPlayer, other: ServerPlayer): String? = when {
        viewer.isInBattle() || other.isInBattle() -> "message.nbp.social.already_in_battle"
        TradeManager.getActiveTrade(viewer.uuid) != null || TradeManager.getActiveTrade(other.uuid) != null ->
            "message.nbp.social.already_trading"
        type == InteractionType.BATTLE && viewer.party().none { it.currentHealth > 0 } -> "message.nbp.social.insufficient_pokemon_sender"
        type == InteractionType.BATTLE && other.party().none { it.currentHealth > 0 } -> "message.nbp.social.insufficient_pokemon_target"
        type == InteractionType.TRADE && viewer.party().none() -> "message.nbp.social.no_pokemon_sender"
        type == InteractionType.TRADE && other.party().none() -> "message.nbp.social.no_pokemon_target"
        else -> null
    }

    private fun isInteractionEnabled(player: ServerPlayer, type: InteractionType): Boolean {
        val cfg = CobblemonSmartphone.config
        val reason = when {
            !cfg.features.enableSocial -> "message.nbp.social.disabled"
            type == InteractionType.BATTLE && !cfg.social.enableRemoteBattle -> "message.nbp.social.battle_disabled"
            type == InteractionType.TRADE && !cfg.social.enableRemoteTrade -> "message.nbp.social.trade_disabled"
            else -> return true
        }
        player.notice(type, reason)
        return false
    }

    private fun closeForBoth(server: MinecraftServer, request: InteractionRequest, outcome: InviteOutcome) {
        server.playerList.getPlayer(request.senderUuid)?.closeInvite(request, outcome)
        server.playerList.getPlayer(request.targetUuid)?.closeInvite(request, outcome)
    }

    private fun ServerPlayer.closeInvite(request: InteractionRequest, outcome: InviteOutcome) =
        InviteClosedPacket(request.id, outcome).sendToPlayer(this)

    private fun ServerPlayer.notice(type: InteractionType, key: String) {
        val topic = when (type) {
            InteractionType.BATTLE -> SmartphoneNoticePacket.Topic.BATTLE
            InteractionType.TRADE -> SmartphoneNoticePacket.Topic.TRADE
        }
        SmartphoneNoticePacket(topic, Component.translatable(key)).sendToPlayer(this)
    }

    fun handleAcceptCommand(context: CommandContext<CommandSourceStack>, requestIdStr: String?): Int {
        val player = context.source.player ?: run {
            context.source.sendFailure(Component.literal("Only players can accept interaction requests."))
            return 0
        }
        val requestId = try {
            requestIdStr?.let { UUID.fromString(it) }
        } catch (_: Exception) {
            null
        }
        val success = acceptRequest(player, requestId)
        return if (success) 1 else 0
    }

    fun handleDeclineCommand(context: CommandContext<CommandSourceStack>, requestIdStr: String?): Int {
        val player = context.source.player ?: run {
            context.source.sendFailure(Component.literal("Only players can decline interaction requests."))
            return 0
        }
        val requestId = try {
            requestIdStr?.let { UUID.fromString(it) }
        } catch (_: Exception) {
            null
        }
        val success = declineRequest(player, requestId)
        return if (success) 1 else 0
    }
}
