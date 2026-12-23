package com.nbp.cobblemon_smartphone.network.handler

import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.nbp.cobblemon_smartphone.network.packet.ChallengeBattlePacket
import com.nbp.cobblemon_smartphone.social.InteractionType
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object ChallengeBattleHandler : ServerNetworkPacketHandler<ChallengeBattlePacket> {
    override fun handle(packet: ChallengeBattlePacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute { sendInvite(player, packet.targetUuid, InteractionType.BATTLE) }
    }
}
