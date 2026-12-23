package com.nbp.cobblemon_smartphone.network.handler

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.cobblemon.mod.common.api.net.ServerNetworkPacketHandler
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWearers
import com.nbp.cobblemon_smartphone.network.packet.SetSmartwatchHologramPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchConfigPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchPacket
import com.nbp.cobblemon_smartphone.server.SmartwatchServerManager
import com.nbp.cobblemon_smartphone.util.SmartwatchHelper
import net.minecraft.client.Minecraft
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object SetSmartwatchHologramHandler : ServerNetworkPacketHandler<SetSmartwatchHologramPacket> {
    override fun handle(packet: SetSmartwatchHologramPacket, server: MinecraftServer, player: ServerPlayer) {
        server.execute {
            SmartwatchServerManager.onHologramChanged(player, packet.hologram)
        }
    }
}

object SyncSmartwatchHandler : ClientNetworkPacketHandler<SyncSmartwatchPacket> {
    override fun handle(packet: SyncSmartwatchPacket, client: Minecraft) {
        client.execute {
            SmartwatchWearers.apply(packet)
        }
    }
}

object SyncSmartwatchConfigHandler : ClientNetworkPacketHandler<SyncSmartwatchConfigPacket> {
    override fun handle(packet: SyncSmartwatchConfigPacket, client: Minecraft) {
        client.execute {
            SmartwatchHelper.syncedEnabled = packet.enabled
        }
    }
}
