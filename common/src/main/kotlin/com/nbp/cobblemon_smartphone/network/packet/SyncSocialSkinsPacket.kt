package com.nbp.cobblemon_smartphone.network.packet

import com.nbp.cobblemon_smartphone.social.SocialSkinCache
import com.nbp.cobblemon_smartphone.util.smartphoneResource
import net.minecraft.network.RegistryFriendlyByteBuf
import java.util.UUID

/**
 * Pushes newly resolved or updated player skin URLs from the server cache to clients so open
 * Social screens can display offline face icons live without waiting for a manual refresh.
 */
class SyncSocialSkinsPacket(
    val skins: Map<UUID, String>
) : CobblemonSmartphoneNetworkPacket<SyncSocialSkinsPacket> {
    companion object {
        const val MAX_ENTRIES = 256
        val ID = smartphoneResource("sync_social_skins")

        fun decode(buffer: RegistryFriendlyByteBuf): SyncSocialSkinsPacket {
            val count = buffer.readVarInt().coerceIn(0, MAX_ENTRIES)
            val map = LinkedHashMap<UUID, String>(count)
            repeat(count) {
                val uuid = buffer.readUUID()
                val rawUrl = buffer.readUtf(SocialSkinCache.MAX_URL_LENGTH)
                SocialSkinCache.sanitizeUrl(rawUrl)?.let { map[uuid] = it }
            }
            return SyncSocialSkinsPacket(map)
        }
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        val valid = skins.entries
            .mapNotNull { (uuid, rawUrl) -> SocialSkinCache.sanitizeUrl(rawUrl)?.let { uuid to it } }
            .take(MAX_ENTRIES)
        buffer.writeVarInt(valid.size)
        valid.forEach { (uuid, url) ->
            buffer.writeUUID(uuid)
            buffer.writeUtf(url, SocialSkinCache.MAX_URL_LENGTH)
        }
    }
}
