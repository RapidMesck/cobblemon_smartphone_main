package com.nbp.cobblemon_smartphone.network.packet

import com.nbp.cobblemon_smartphone.social.InteractionInvite
import com.nbp.cobblemon_smartphone.social.InviteAnswer
import com.nbp.cobblemon_smartphone.social.InviteOutcome
import com.nbp.cobblemon_smartphone.util.smartphoneResource
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import java.util.UUID

/** Server -> both players of a new battle or trade invite. */
class InvitePacket(val invite: InteractionInvite) : CobblemonSmartphoneNetworkPacket<InvitePacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) = invite.encode(buffer)

    companion object {
        val ID = smartphoneResource("invite")
        fun decode(buffer: RegistryFriendlyByteBuf) = InvitePacket(InteractionInvite.decode(buffer))
    }
}

/** Server -> player: an invite is over, so its card can go. */
class InviteClosedPacket(val inviteId: UUID, val outcome: InviteOutcome) : CobblemonSmartphoneNetworkPacket<InviteClosedPacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeUUID(inviteId)
        buffer.writeVarInt(outcome.ordinal)
    }

    companion object {
        val ID = smartphoneResource("invite_closed")
        fun decode(buffer: RegistryFriendlyByteBuf) =
            InviteClosedPacket(buffer.readUUID(), InviteOutcome.byId(buffer.readVarInt()))
    }
}

/** Client -> server: the answer to an invite. The server checks that this player may give it. */
class AnswerInvitePacket(val inviteId: UUID, val answer: InviteAnswer) : CobblemonSmartphoneNetworkPacket<AnswerInvitePacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeUUID(inviteId)
        buffer.writeVarInt(answer.ordinal)
    }

    companion object {
        val ID = smartphoneResource("answer_invite")
        fun decode(buffer: RegistryFriendlyByteBuf) =
            AnswerInvitePacket(buffer.readUUID(), InviteAnswer.byId(buffer.readVarInt()))
    }
}

/** Server -> client: why a battle, trade or call couldn't happen, shown as a card. */
class SmartphoneNoticePacket(val topic: Topic, val text: Component) : CobblemonSmartphoneNetworkPacket<SmartphoneNoticePacket> {
    enum class Topic {
        BATTLE,
        TRADE,
        CALL;

        companion object {
            fun byId(id: Int): Topic = entries.getOrElse(id) { BATTLE }
        }
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeVarInt(topic.ordinal)
        ComponentSerialization.STREAM_CODEC.encode(buffer, text)
    }

    companion object {
        val ID = smartphoneResource("notice")
        fun decode(buffer: RegistryFriendlyByteBuf) =
            SmartphoneNoticePacket(Topic.byId(buffer.readVarInt()), ComponentSerialization.STREAM_CODEC.decode(buffer))
    }
}
