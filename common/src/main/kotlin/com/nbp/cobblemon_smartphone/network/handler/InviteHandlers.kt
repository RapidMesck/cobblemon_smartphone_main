package com.nbp.cobblemon_smartphone.network.handler

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.nbp.cobblemon_smartphone.client.notification.PhoneNotifications
import com.nbp.cobblemon_smartphone.network.SocialRequestLimiter
import com.nbp.cobblemon_smartphone.network.packet.AnswerInvitePacket
import com.nbp.cobblemon_smartphone.network.packet.InviteClosedPacket
import com.nbp.cobblemon_smartphone.network.packet.InvitePacket
import com.nbp.cobblemon_smartphone.network.packet.SmartphoneNoticePacket
import com.nbp.cobblemon_smartphone.social.InteractionType
import com.nbp.cobblemon_smartphone.social.InviteAnswer
import com.nbp.cobblemon_smartphone.social.SmartphoneInteractionManager
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

object InviteHandler : ClientNetworkPacketHandler<InvitePacket> {
    override fun handle(packet: InvitePacket, client: Minecraft) = PhoneNotifications.invite(packet.invite)
}

object InviteClosedHandler : ClientNetworkPacketHandler<InviteClosedPacket> {
    override fun handle(packet: InviteClosedPacket, client: Minecraft) =
        PhoneNotifications.inviteClosed(packet.inviteId, packet.outcome)
}

object SmartphoneNoticeHandler : ClientNetworkPacketHandler<SmartphoneNoticePacket> {
    override fun handle(packet: SmartphoneNoticePacket, client: Minecraft) =
        PhoneNotifications.notice(packet.topic, packet.text)
}

object AnswerInviteHandler : ServerNetworkPacketHandler<AnswerInvitePacket> {
    override fun handle(packet: AnswerInvitePacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            if (!SocialRequestLimiter.allow(player.uuid, SocialRequestLimiter.Action.INVITE_ANSWER)) return@execute
            when (packet.answer) {
                InviteAnswer.ACCEPT -> SmartphoneInteractionManager.acceptRequest(player, packet.inviteId)
                InviteAnswer.DECLINE -> SmartphoneInteractionManager.declineRequest(player, packet.inviteId)
                InviteAnswer.CANCEL -> SmartphoneInteractionManager.cancelRequest(player, packet.inviteId)
            }
        }
    }
}

internal fun sendInvite(player: ServerPlayer, targetUuid: UUID, type: InteractionType) {
    if (SocialRequestLimiter.allow(player.uuid, SocialRequestLimiter.Action.INVITE)) {
        SmartphoneInteractionManager.sendRequest(player, targetUuid, type)
    } else {
        val topic = when (type) {
            InteractionType.BATTLE -> SmartphoneNoticePacket.Topic.BATTLE
            InteractionType.TRADE -> SmartphoneNoticePacket.Topic.TRADE
        }
        SmartphoneNoticePacket(topic, Component.translatable("message.nbp.social.result.rate_limited")).sendToPlayer(player)
    }
}
