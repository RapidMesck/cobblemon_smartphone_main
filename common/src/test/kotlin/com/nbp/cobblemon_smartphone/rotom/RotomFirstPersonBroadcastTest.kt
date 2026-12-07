package com.nbp.cobblemon_smartphone.rotom

import com.nbp.cobblemon_smartphone.client.RotomDialogueClientState
import com.nbp.cobblemon_smartphone.client.RotomRadarClientState
import com.nbp.cobblemon_smartphone.network.packet.SaveRotomRadarPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomRadarPacket
import io.netty.buffer.Unpooled
import net.minecraft.core.RegistryAccess
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class RotomFirstPersonBroadcastTest {

    @AfterEach
    fun tearDown() {
        RotomDialogueClientState.clearForTesting()
        RotomRadarClientState.updateConfig(RotomRadarConfig())
    }

    private fun createBuf(): RegistryFriendlyByteBuf {
        return RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)
    }

    @Test
    fun `firstPersonBroadcast defaults true and round trips through NBT`() {
        val defaultCfg = RotomRadarConfig()
        assertTrue(defaultCfg.firstPersonBroadcast)

        val disabledCfg = RotomRadarConfig(firstPersonBroadcast = false)
        val restored = RotomRadarConfig.fromTag(disabledCfg.toTag())
        assertFalse(restored.firstPersonBroadcast)

        // Backwards compatibility when tag is absent
        val legacyRestored = RotomRadarConfig.fromTag(CompoundTag())
        assertTrue(legacyRestored.firstPersonBroadcast)
    }

    @Test
    fun `firstPersonBroadcast round trips through Save and Sync radar packets`() {
        val cfg = RotomRadarConfig(firstPersonBroadcast = false)

        val saveBuf = createBuf()
        SaveRotomRadarPacket(cfg).encode(saveBuf)
        val decodedSave = SaveRotomRadarPacket.decode(saveBuf)
        assertFalse(decodedSave.config.firstPersonBroadcast)

        val syncBuf = createBuf()
        SyncRotomRadarPacket(cfg).encode(syncBuf)
        val decodedSync = SyncRotomRadarPacket.decode(syncBuf)
        assertFalse(decodedSync.config.firstPersonBroadcast)
    }

    @Test
    fun `dialogue state suppresses first person fly in front and dismiss when disabled`() {
        val uuid = UUID.randomUUID()
        val now = System.currentTimeMillis()
        val dialogue = RotomDialogueClientState.ActiveDialogue(
            scannerUuid = uuid,
            speciesName = "cobblemon:pikachu",
            nationalDexId = 25,
            pokedexNumber = "#0025",
            curiosityTitle = "Pikachu",
            curiosityText = "Stores electricity in its cheeks.",
            startTimeMs = now,
            isBriefMode = false,
            isDismissing = true,
            dismissStartTimeMs = now - 300L
        )
        RotomDialogueClientState.setDialogueForTesting(dialogue)

        // Enabled (default): flies in front in both 1st and 3rd person
        RotomRadarClientState.updateConfig(RotomRadarConfig(firstPersonBroadcast = true))
        assertTrue(RotomDialogueClientState.shouldRotomFlyInFront(uuid, isFirstPerson = true))
        assertTrue(RotomDialogueClientState.shouldRotomFlyInFront(uuid, isFirstPerson = false))
        assertTrue(RotomDialogueClientState.isDismissing(uuid, isFirstPerson = true))
        assertTrue(RotomDialogueClientState.getDismissProgress(uuid, isFirstPerson = true) > 0.0f)

        // Disabled: suppressed in 1st person, preserved in 3rd person and HUD dialogue state
        RotomRadarClientState.updateConfig(RotomRadarConfig(firstPersonBroadcast = false))
        assertFalse(RotomDialogueClientState.shouldRotomFlyInFront(uuid, isFirstPerson = true))
        assertFalse(RotomDialogueClientState.isDismissing(uuid, isFirstPerson = true))
        assertEquals(0.0f, RotomDialogueClientState.getDismissProgress(uuid, isFirstPerson = true), 0.0001f)

        assertTrue(RotomDialogueClientState.shouldRotomFlyInFront(uuid, isFirstPerson = false))
        assertTrue(RotomDialogueClientState.isDismissing(uuid, isFirstPerson = false))
        assertTrue(RotomDialogueClientState.hasActiveDialogue(uuid))
    }
}
