package com.nbp.cobblemon_smartphone.social

import com.google.gson.Gson
import com.nbp.cobblemon_smartphone.client.social.SocialClientSession
import com.nbp.cobblemon_smartphone.config.SmartphoneConfig
import com.nbp.cobblemon_smartphone.network.packet.SaveSocialMutePacket
import com.nbp.cobblemon_smartphone.network.packet.SocialCapabilitiesPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSocialMutePacket
import io.netty.buffer.Unpooled
import net.minecraft.core.RegistryAccess
import net.minecraft.network.RegistryFriendlyByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CallGroupTypeTest {

    private fun createBuf(): RegistryFriendlyByteBuf =
        RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)

    @Test
    fun `fromConfig parses valid values case-insensitively and falls back to NORMAL`() {
        assertEquals(CallGroupType.NORMAL, CallGroupType.fromConfig("normal"))
        assertEquals(CallGroupType.OPEN, CallGroupType.fromConfig("OPEN"))
        assertEquals(CallGroupType.ISOLATED, CallGroupType.fromConfig("  Isolated  "))
        assertEquals(CallGroupType.NORMAL, CallGroupType.fromConfig(null))
        assertEquals(CallGroupType.NORMAL, CallGroupType.fromConfig(""))
        assertEquals(CallGroupType.NORMAL, CallGroupType.fromConfig("unknown_mode"))
    }

    @Test
    fun `byOrdinal falls back to NORMAL when out of range`() {
        assertEquals(CallGroupType.NORMAL, CallGroupType.byOrdinal(0))
        assertEquals(CallGroupType.OPEN, CallGroupType.byOrdinal(1))
        assertEquals(CallGroupType.ISOLATED, CallGroupType.byOrdinal(2))
        assertEquals(CallGroupType.NORMAL, CallGroupType.byOrdinal(-1))
        assertEquals(CallGroupType.NORMAL, CallGroupType.byOrdinal(99))
    }

    @Test
    fun `SocialNotificationPrefs preserves callGroupType and other flags in bitmask`() {
        val values = listOf(null, CallGroupType.NORMAL, CallGroupType.OPEN, CallGroupType.ISOLATED)
        for (groupType in values) {
            val prefs = SocialNotificationPrefs(
                doNotDisturb = true,
                dms = false,
                calls = true,
                likes = false,
                comments = true,
                follows = false,
                mentions = true,
                sounds = false,
                callGroupType = groupType
            )
            val restored = SocialNotificationPrefs.fromBitmask(prefs.toBitmask())
            assertEquals(prefs, restored)
        }
    }

    @Test
    fun `legacy 8-bit SocialNotificationPrefs bitmask decodes with null callGroupType and inherits server default`() {
        // Only bits 0..7 set (as saved by versions before callGroupType existed)
        val legacyMask = 0xFE // all flags except DND
        val restored = SocialNotificationPrefs.fromBitmask(legacyMask)

        assertNull(restored.callGroupType)
        assertEquals(CallGroupType.OPEN, restored.effectiveCallGroupType(CallGroupType.OPEN))
        assertEquals(CallGroupType.ISOLATED, restored.effectiveCallGroupType(CallGroupType.ISOLATED))

        val explicit = restored.copy(callGroupType = CallGroupType.NORMAL)
        assertEquals(CallGroupType.NORMAL, explicit.effectiveCallGroupType(CallGroupType.OPEN))
    }

    @Test
    fun `SaveSocialMutePacket and SyncSocialMutePacket round-trip callGroupType`() {
        val prefs = SocialNotificationPrefs(callGroupType = CallGroupType.OPEN)

        val saveBuf = createBuf()
        SaveSocialMutePacket(prefs).encode(saveBuf)
        assertEquals(CallGroupType.OPEN, SaveSocialMutePacket.decode(saveBuf).prefs.callGroupType)

        val syncBuf = createBuf()
        SyncSocialMutePacket(prefs).encode(syncBuf)
        assertEquals(CallGroupType.OPEN, SyncSocialMutePacket.decode(syncBuf).prefs.callGroupType)
    }

    @Test
    fun `SocialCapabilitiesPacket round-trips defaultCallGroupType and handles legacy buffer`() {
        val caps = SocialClientSession.Capabilities(
            enabled = true,
            callsEnabled = true,
            battleEnabled = true,
            tradeEnabled = true,
            maxPostLength = 280,
            maxMessageLength = 280,
            postCooldownSeconds = 30,
            messageCooldownSeconds = 1,
            threadPageSize = 30,
            allowCustomDisplayNames = true,
            defaultCallGroupType = CallGroupType.OPEN
        )
        val buf = createBuf()
        SocialCapabilitiesPacket(caps).encode(buf)
        val decoded = SocialCapabilitiesPacket.decode(buf)
        assertEquals(CallGroupType.OPEN, decoded.capabilities.defaultCallGroupType)

        // Legacy buffer without trailing defaultCallGroupType field
        val legacyBuf = createBuf()
        legacyBuf.writeBoolean(true)
        legacyBuf.writeBoolean(true)
        legacyBuf.writeBoolean(true)
        legacyBuf.writeBoolean(true)
        legacyBuf.writeVarInt(280)
        legacyBuf.writeVarInt(280)
        legacyBuf.writeVarInt(30)
        legacyBuf.writeVarInt(1)
        legacyBuf.writeVarInt(30)
        legacyBuf.writeBoolean(true)
        val decodedLegacy = SocialCapabilitiesPacket.decode(legacyBuf)
        assertEquals(CallGroupType.NORMAL, decodedLegacy.capabilities.defaultCallGroupType)
    }

    @Test
    fun `SmartphoneConfig Gson handles missing, null, valid, and invalid callGroupType safely`() {
        val gson = Gson()

        val missing = gson.fromJson("{}", SmartphoneConfig::class.java)
        assertEquals(CallGroupType.NORMAL, CallGroupType.fromConfig(missing.social.callGroupType))

        val explicitNull = gson.fromJson("""{"social":{"callGroupType":null}}""", SmartphoneConfig::class.java)
        assertEquals(CallGroupType.NORMAL, CallGroupType.fromConfig(explicitNull.social.callGroupType))

        val open = gson.fromJson("""{"social":{"callGroupType":"open"}}""", SmartphoneConfig::class.java)
        assertEquals(CallGroupType.OPEN, CallGroupType.fromConfig(open.social.callGroupType))

        val isolated = gson.fromJson("""{"social":{"callGroupType":"ISOLATED"}}""", SmartphoneConfig::class.java)
        assertEquals(CallGroupType.ISOLATED, CallGroupType.fromConfig(isolated.social.callGroupType))

        val invalid = gson.fromJson("""{"social":{"callGroupType":"bogus"}}""", SmartphoneConfig::class.java)
        assertEquals(CallGroupType.NORMAL, CallGroupType.fromConfig(invalid.social.callGroupType))
    }

    @Test
    fun `SocialNotificationPrefs handles extreme bitmasks without crashing`() {
        val extremeMasks = listOf(0, -1, Int.MIN_VALUE, Int.MAX_VALUE, 0xFFFF)
        for (mask in extremeMasks) {
            val prefs = SocialNotificationPrefs.fromBitmask(mask)
            val reencoded = SocialNotificationPrefs.fromBitmask(prefs.toBitmask())
            assertEquals(prefs, reencoded)
        }
    }
}
