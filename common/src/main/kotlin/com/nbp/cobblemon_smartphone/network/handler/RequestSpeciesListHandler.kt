package com.nbp.cobblemon_smartphone.network.handler

import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.network.PokeInfoRequestLimiter
import com.nbp.cobblemon_smartphone.network.packet.RequestSpeciesListPacket
import com.nbp.cobblemon_smartphone.network.packet.SpeciesListResponsePacket
import com.nbp.cobblemon_smartphone.util.PokeInfoDataProvider
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object RequestSpeciesListHandler : ServerNetworkPacketHandler<RequestSpeciesListPacket> {
    private val limiter = PokeInfoRequestLimiter(500L)

    override fun handle(packet: RequestSpeciesListPacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            if (!CobblemonSmartphone.config.features.enablePokeInfo) return@execute

            if (!limiter.tryAcquire(player.uuid)) {
                SpeciesListResponsePacket(packet.requestId, SpeciesListResponsePacket.Status.RATE_LIMITED, emptyList())
                    .sendToPlayer(player)
                return@execute
            }
            val response = runCatching { PokeInfoDataProvider.all() }
                .onFailure { e ->
                    CobblemonSmartphone.LOGGER.error(
                        "[PokeInfo] Failed to build species list for player {}",
                        player.scoreboardName,
                        e
                    )
                }
            val species = response.getOrDefault(emptyList())
            if (response.isSuccess && species.isEmpty()) {
                CobblemonSmartphone.LOGGER.warn(
                    "[PokeInfo] Species list is empty for player {} (requestId={})",
                    player.scoreboardName,
                    packet.requestId
                )
            }
            SpeciesListResponsePacket(
                packet.requestId,
                if (response.isSuccess) SpeciesListResponsePacket.Status.SUCCESS else SpeciesListResponsePacket.Status.ERROR,
                species
            ).sendToPlayer(player)
        }
    }
}
