package com.nbp.cobblemon_smartphone.network

import com.google.gson.Gson
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.client.smartwatch.WheelPages
import com.nbp.cobblemon_smartphone.config.SmartphoneConfig
import com.nbp.cobblemon_smartphone.item.SmartphoneColor
import com.nbp.cobblemon_smartphone.network.packet.SetSmartwatchHologramPacket
import com.nbp.cobblemon_smartphone.network.packet.SmartwatchHologram
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchConfigPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncSmartwatchPacket
import com.nbp.cobblemon_smartphone.server.SmartwatchServerManager.Appearance
import com.nbp.cobblemon_smartphone.util.SmartwatchHelper
import io.netty.buffer.Unpooled
import net.minecraft.core.RegistryAccess
import net.minecraft.network.RegistryFriendlyByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class SmartwatchPacketTest {
    private val blue = 0x3A96B6

    private fun buffer() = RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)

    private fun roundTrip(hologram: SmartwatchHologram?): SmartwatchHologram? {
        val buffer = buffer()
        SetSmartwatchHologramPacket(hologram).encode(buffer)
        return SetSmartwatchHologramPacket.decode(buffer).hologram.also { assertEquals(0, buffer.readableBytes()) }
    }

    @Test
    fun `hologram survives the trip`() {
        assertNull(roundTrip(null))
        assertEquals(SmartwatchHologram(null, blue), roundTrip(SmartwatchHologram(null, blue)))
        assertEquals(SmartwatchHologram(null, 0xFFFFFF), roundTrip(SmartwatchHologram(null, 0xFFFFFF)))
        for (sector in 0 until WheelPages.SECTORS) {
            assertEquals(SmartwatchHologram(sector, blue), roundTrip(SmartwatchHologram(sector, blue)))
        }
    }

    @Test
    fun `sectors that don't exist are ignored`() {
        for (sector in listOf(-128, -2, WheelPages.SECTORS, 127)) {
            assertNull(roundTrip(SmartwatchHologram(sector, blue))!!.sector, "Sector $sector")
        }
    }

    @Test
    fun `worn watch survives the trip`() {
        val player = UUID.randomUUID()
        for (color in SmartphoneColor.entries + null) {
            for (hologram in listOf(null, SmartwatchHologram(3, blue))) {
                val buffer = buffer()
                SyncSmartwatchPacket(player, color, hologram).encode(buffer)
                val decoded = SyncSmartwatchPacket.decode(buffer)
                assertEquals(player, decoded.playerUuid)
                assertEquals(color, decoded.watchColor)
                assertEquals(hologram, decoded.hologram)
                assertEquals(0, buffer.readableBytes())
            }
        }
    }

    @Test
    fun `unknown watch color is read as no watch`() {
        val buffer = buffer()
        buffer.writeUUID(UUID.randomUUID())
        buffer.writeByte(100)
        buffer.writeBoolean(false)
        assertNull(SyncSmartwatchPacket.decode(buffer).watchColor)
    }

    @Test
    fun `only a moved aim is a detail for nearby players`() {
        val color = SmartphoneColor.entries.first()
        val closed = Appearance(color, null)
        val open = Appearance(color, SmartwatchHologram(null, blue))
        val aiming = Appearance(color, SmartwatchHologram(2, blue))

        assertTrue(aiming.differsOnlyInAim(open))
        assertFalse(open.differsOnlyInAim(closed), "Opening must reach everyone")
        assertFalse(closed.differsOnlyInAim(aiming), "Closing must reach everyone")
        assertFalse(Appearance(SmartphoneColor.entries.last(), aiming.hologram).differsOnlyInAim(open), "A new watch must reach everyone")
        assertFalse(Appearance.NONE.differsOnlyInAim(aiming))
    }

    @Test
    fun `the server decides whether the smartwatch is enabled`() {
        try {
            SmartwatchHelper.syncedEnabled = sentByServer(watchConfig(enabled = false))
            CobblemonSmartphone.config = SmartphoneConfig()
            assertFalse(SmartwatchHelper.isEnabled())
            assertTrue(SmartwatchHelper.isEnabled(isClientSide = false), "What a client receives must not change its own server")

            SmartwatchHelper.syncedEnabled = sentByServer(SmartphoneConfig())
            CobblemonSmartphone.config = watchConfig(enabled = false)
            assertTrue(SmartwatchHelper.isEnabled(), "The client's own config doesn't count on a server")
            assertFalse(SmartwatchHelper.isEnabled(isClientSide = false))

            SmartwatchHelper.syncedEnabled = null
            assertFalse(SmartwatchHelper.isEnabled())
        } finally {
            SmartwatchHelper.syncedEnabled = null
            CobblemonSmartphone.config = SmartphoneConfig()
        }
    }

    private fun watchConfig(enabled: Boolean): SmartphoneConfig =
        Gson().fromJson("""{"features":{"enableSmartwatch":$enabled}}""", SmartphoneConfig::class.java)

    private fun sentByServer(config: SmartphoneConfig): Boolean {
        CobblemonSmartphone.config = config
        val buffer = buffer()
        SyncSmartwatchConfigPacket.fromServerConfig().encode(buffer)
        return SyncSmartwatchConfigPacket.decode(buffer).enabled.also { assertEquals(0, buffer.readableBytes()) }
    }
}
