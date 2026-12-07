package com.nbp.cobblemon_smartphone.rotom

import com.nbp.cobblemon_smartphone.client.RotomDialogueClientState
import com.nbp.cobblemon_smartphone.network.packet.SaveRotomRadarPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomRadarPacket
import io.netty.buffer.Unpooled
import net.minecraft.core.RegistryAccess
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class RotomAutoCloseTest {

    private fun createBuf(): RegistryFriendlyByteBuf {
        return RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)
    }

    @Test
    fun `auto-close config defaults, clamps bounds, and round trips through NBT`() {
        val defaultCfg = RotomRadarConfig()
        assertTrue(defaultCfg.autoCloseDialogue)
        assertEquals(RotomRadarConfig.DEFAULT_AUTO_CLOSE_SECONDS, defaultCfg.autoCloseSeconds)
        assertEquals(RotomRadarConfig.DEFAULT_AUTO_CLOSE_SECONDS * 1000L, defaultCfg.autoCloseDurationMs)

        val customCfg = RotomRadarConfig(
            autoCloseDialogue = false,
            autoCloseSeconds = 8
        )
        val restored = RotomRadarConfig.fromTag(customCfg.toTag())
        assertFalse(restored.autoCloseDialogue)
        assertEquals(8, restored.autoCloseSeconds)
        assertEquals(8_000L, restored.autoCloseDurationMs)

        // Clamping out-of-range values on NBT read
        val lowTag = CompoundTag().apply { putInt("autoCloseSeconds", 0) }
        assertEquals(RotomRadarConfig.MIN_AUTO_CLOSE_SECONDS, RotomRadarConfig.fromTag(lowTag).autoCloseSeconds)

        val highTag = CompoundTag().apply { putInt("autoCloseSeconds", 999) }
        assertEquals(RotomRadarConfig.MAX_AUTO_CLOSE_SECONDS, RotomRadarConfig.fromTag(highTag).autoCloseSeconds)

        // Backwards compatibility when tags are absent
        val legacyRestored = RotomRadarConfig.fromTag(CompoundTag())
        assertTrue(legacyRestored.autoCloseDialogue)
        assertEquals(RotomRadarConfig.DEFAULT_AUTO_CLOSE_SECONDS, legacyRestored.autoCloseSeconds)
    }

    @Test
    fun `auto-close settings round trip through Save and Sync radar packets`() {
        val cfg = RotomRadarConfig(
            autoCloseDialogue = false,
            autoCloseSeconds = 12
        )

        val saveBuf = createBuf()
        SaveRotomRadarPacket(cfg).encode(saveBuf)
        val decodedSave = SaveRotomRadarPacket.decode(saveBuf)
        assertFalse(decodedSave.config.autoCloseDialogue)
        assertEquals(12, decodedSave.config.autoCloseSeconds)

        val syncBuf = createBuf()
        SyncRotomRadarPacket(cfg).encode(syncBuf)
        val decodedSync = SyncRotomRadarPacket.decode(syncBuf)
        assertFalse(decodedSync.config.autoCloseDialogue)
        assertEquals(12, decodedSync.config.autoCloseSeconds)
    }

    @Test
    fun `active dialogue respects custom auto-close enabled flag and duration`() {
        val uuid = UUID.randomUUID()
        val now = System.currentTimeMillis()

        val customTimed = RotomDialogueClientState.ActiveDialogue(
            scannerUuid = uuid,
            speciesName = "cobblemon:eevee",
            nationalDexId = 133,
            pokedexNumber = "#0133",
            curiosityTitle = "Eevee",
            curiosityText = "Unstable genetic makeup.",
            startTimeMs = now,
            isBriefMode = false,
            autoCloseEnabled = true,
            autoCloseDurationMs = 7_000L
        )
        assertTrue(customTimed.hasAutoClose)
        assertEquals(7_000L, customTimed.maxDurationMs)

        val manualOnly = customTimed.copy(autoCloseEnabled = false)
        assertFalse(manualOnly.hasAutoClose)
        assertEquals(Long.MAX_VALUE, manualOnly.maxDurationMs)

        // Brief mode always auto-closes after 4.5s regardless of full-mode autoCloseEnabled
        val brief = manualOnly.copy(isBriefMode = true)
        assertTrue(brief.hasAutoClose)
        assertEquals(4500L, brief.maxDurationMs)
    }
}
