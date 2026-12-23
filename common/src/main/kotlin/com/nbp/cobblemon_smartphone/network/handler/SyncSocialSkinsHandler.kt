package com.nbp.cobblemon_smartphone.network.handler

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.nbp.cobblemon_smartphone.client.gui.PlayerHeads
import com.nbp.cobblemon_smartphone.network.packet.SyncSocialSkinsPacket
import net.minecraft.client.Minecraft

object SyncSocialSkinsHandler : ClientNetworkPacketHandler<SyncSocialSkinsPacket> {
    override fun handle(packet: SyncSocialSkinsPacket, client: Minecraft) {
        client.execute {
            PlayerHeads.rememberSkinUrls(packet.skins)
        }
    }
}
