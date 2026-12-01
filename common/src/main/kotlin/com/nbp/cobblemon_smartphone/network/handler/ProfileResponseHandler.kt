package com.nbp.cobblemon_smartphone.network.handler

import com.cobblemon.mod.common.api.net.ClientNetworkPacketHandler
import com.nbp.cobblemon_smartphone.client.social.SocialFeedCache
import com.nbp.cobblemon_smartphone.client.social.SocialProfileCache
import com.nbp.cobblemon_smartphone.network.packet.ProfileResponsePacket
import net.minecraft.client.Minecraft

object ProfileResponseHandler : ClientNetworkPacketHandler<ProfileResponsePacket> {
    override fun handle(packet: ProfileResponsePacket, client: Minecraft) {
        client.execute {
            SocialProfileCache.accept(packet.profile, packet.posts)
            SocialFeedCache.updateAuthorProfile(packet.profile.uuid, packet.profile.displayName, packet.profile.status)
        }
    }
}
