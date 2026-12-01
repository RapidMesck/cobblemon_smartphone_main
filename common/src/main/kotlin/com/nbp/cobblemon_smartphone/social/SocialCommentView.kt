package com.nbp.cobblemon_smartphone.social

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.MinecraftServer
import java.util.UUID

/**
 * Client projection of a [SocialComment].
 */
data class SocialCommentView(
    val id: Long,
    val postId: Long,
    val authorUuid: UUID,
    val authorName: String,
    val text: String,
    val timestamp: Long,
    val skinUrl: String? = null,
    val authorDisplayName: String = ""
) {
    val effectiveAuthorName: String
        get() = authorDisplayName.ifBlank { authorName }

    val hasCustomAuthorDisplayName: Boolean
        get() = authorDisplayName.isNotBlank() && authorDisplayName != authorName

    fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeVarLong(id)
        buffer.writeVarLong(postId)
        buffer.writeUUID(authorUuid)
        buffer.writeUtf(authorName)
        buffer.writeUtf(text)
        buffer.writeLong(timestamp)
        buffer.writeBoolean(skinUrl != null)
        skinUrl?.let { buffer.writeUtf(it) }
        buffer.writeUtf(authorDisplayName, 64)
    }

    companion object {
        fun of(comment: SocialComment, server: MinecraftServer? = null): SocialCommentView {
            val allowCustom = server == null || CobblemonSmartphone.config.social.allowCustomDisplayNames
            val displayName = if (allowCustom) {
                server?.let { SocialData.get(it).findProfile(comment.authorUuid)?.displayName } ?: ""
            } else ""
            return SocialCommentView(
                id = comment.id,
                postId = comment.postId,
                authorUuid = comment.authorUuid,
                authorName = comment.authorName,
                text = comment.text,
                timestamp = comment.timestamp,
                skinUrl = server?.let { SkinUrlResolver.resolve(it, comment.authorUuid) },
                authorDisplayName = displayName
            )
        }

        fun decode(buffer: RegistryFriendlyByteBuf): SocialCommentView {
            val id = buffer.readVarLong()
            val postId = buffer.readVarLong()
            val authorUuid = buffer.readUUID()
            val authorName = buffer.readUtf()
            val text = buffer.readUtf()
            val timestamp = buffer.readLong()
            val skinUrl = if (buffer.readBoolean()) buffer.readUtf() else null
            val authorDisplayName = buffer.readUtf(64)
            return SocialCommentView(
                id = id,
                postId = postId,
                authorUuid = authorUuid,
                authorName = authorName,
                text = text,
                timestamp = timestamp,
                skinUrl = skinUrl,
                authorDisplayName = authorDisplayName
            )
        }
    }
}
