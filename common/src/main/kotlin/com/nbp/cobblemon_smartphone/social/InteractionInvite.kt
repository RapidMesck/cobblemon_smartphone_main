package com.nbp.cobblemon_smartphone.social

import net.minecraft.network.RegistryFriendlyByteBuf
import java.util.UUID

/** What two players can do together from their phones. */
enum class InteractionType {
    BATTLE,
    TRADE;

    companion object {
        fun byId(id: Int): InteractionType = entries.getOrElse(id) { BATTLE }
    }
}

/** What a player does with an invite: the invited one accepts or declines, the other one can cancel. */
enum class InviteAnswer {
    ACCEPT,
    DECLINE,
    CANCEL;

    companion object {
        fun byId(id: Int): InviteAnswer = entries.getOrElse(id) { DECLINE }
    }
}

/** How an invite ended. [FAILED] means it was accepted but can't happen, and a notice tells why. */
enum class InviteOutcome {
    ACCEPTED,
    DECLINED,
    CANCELLED,
    EXPIRED,
    LEFT_GAME,
    FAILED;

    companion object {
        fun byId(id: Int): InviteOutcome = entries.getOrElse(id) { FAILED }
    }
}

/** An invite as one of its two players sees it. */
data class InteractionInvite(
    val id: UUID,
    val type: InteractionType,
    val incoming: Boolean,
    val otherUuid: UUID,
    val otherName: String,
    val lifetimeMs: Long
) {
    fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeUUID(id)
        buffer.writeVarInt(type.ordinal)
        buffer.writeBoolean(incoming)
        buffer.writeUUID(otherUuid)
        buffer.writeUtf(otherName)
        buffer.writeVarLong(lifetimeMs)
    }

    companion object {
        fun decode(buffer: RegistryFriendlyByteBuf) = InteractionInvite(
            id = buffer.readUUID(),
            type = InteractionType.byId(buffer.readVarInt()),
            incoming = buffer.readBoolean(),
            otherUuid = buffer.readUUID(),
            otherName = buffer.readUtf(),
            lifetimeMs = buffer.readVarLong()
        )
    }
}
