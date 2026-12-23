package com.nbp.cobblemon_smartphone.network

import com.nbp.cobblemon_smartphone.network.packet.AnswerInvitePacket
import com.nbp.cobblemon_smartphone.network.packet.InviteClosedPacket
import com.nbp.cobblemon_smartphone.network.packet.InvitePacket
import com.nbp.cobblemon_smartphone.network.packet.SmartphoneNoticePacket
import com.nbp.cobblemon_smartphone.social.InteractionInvite
import com.nbp.cobblemon_smartphone.social.InteractionType
import com.nbp.cobblemon_smartphone.social.InviteAnswer
import com.nbp.cobblemon_smartphone.social.InviteOutcome
import io.netty.buffer.Unpooled
import java.util.UUID
import net.minecraft.SharedConstants
import net.minecraft.core.RegistryAccess
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

class InvitePacketTest {
    private fun buffer() = RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)

    @Test
    fun `invites survive the trip`() {
        for (type in InteractionType.entries) for (incoming in listOf(true, false)) {
            val invite = InteractionInvite(UUID.randomUUID(), type, incoming, UUID.randomUUID(), "Ash Ketchum", 30_000L)
            val buffer = buffer()
            InvitePacket(invite).encode(buffer)
            assertEquals(invite, InvitePacket.decode(buffer).invite)
            assertEquals(0, buffer.readableBytes())
        }
    }

    @Test
    fun `answers and outcomes survive the trip`() {
        val id = UUID.randomUUID()
        for (answer in InviteAnswer.entries) {
            val decoded = buffer().also { AnswerInvitePacket(id, answer).encode(it) }.let(AnswerInvitePacket::decode)
            assertEquals(id to answer, decoded.inviteId to decoded.answer)
        }
        for (outcome in InviteOutcome.entries) {
            val decoded = buffer().also { InviteClosedPacket(id, outcome).encode(it) }.let(InviteClosedPacket::decode)
            assertEquals(id to outcome, decoded.inviteId to decoded.outcome)
        }
    }

    @Test
    fun `an unknown answer never accepts`() {
        val buffer = buffer()
        buffer.writeUUID(UUID.randomUUID())
        buffer.writeVarInt(99)
        assertEquals(InviteAnswer.DECLINE, AnswerInvitePacket.decode(buffer).answer)
    }

    @Test
    fun `notices survive the trip`() {
        val text = Component.translatable("message.nbp.social.target_offline")
        val decoded = buffer().also { SmartphoneNoticePacket(SmartphoneNoticePacket.Topic.CALL, text).encode(it) }
            .let(SmartphoneNoticePacket::decode)
        assertEquals(SmartphoneNoticePacket.Topic.CALL, decoded.topic)
        assertEquals(text, decoded.text)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun setUp() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }
}
