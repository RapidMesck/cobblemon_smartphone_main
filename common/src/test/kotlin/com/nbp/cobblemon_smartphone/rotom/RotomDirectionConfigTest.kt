package com.nbp.cobblemon_smartphone.rotom

import com.nbp.cobblemon_smartphone.client.render.RotomPlayerRenderLayer
import com.nbp.cobblemon_smartphone.network.packet.SaveRotomRadarPacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomEquipStatePacket
import com.nbp.cobblemon_smartphone.network.packet.SyncRotomRadarPacket
import io.netty.buffer.Unpooled
import net.minecraft.client.CameraType
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class RotomDirectionConfigTest {

    @Test
    fun `config defaults and nbt round trip`() {
        val defaultCfg = RotomRadarConfig()
        assertFalse(defaultCfg.invertCameraDirection)
        assertTrue(defaultCfg.autoAdjustDirection)
        assertFalse(defaultCfg.invertSide)

        val customCfg = RotomRadarConfig(
            invertCameraDirection = true,
            autoAdjustDirection = false,
            invertSide = true
        )
        val restored = RotomRadarConfig.fromTag(customCfg.toTag())
        assertTrue(restored.invertCameraDirection)
        assertFalse(restored.autoAdjustDirection)
        assertTrue(restored.invertSide)

        // Backwards compatibility when tags are absent
        val legacyRestored = RotomRadarConfig.fromTag(CompoundTag())
        assertFalse(legacyRestored.invertCameraDirection)
        assertTrue(legacyRestored.autoAdjustDirection)
        assertFalse(legacyRestored.invertSide)
    }

    @Test
    fun `computeCameraGaze respects invertCameraDirection when autoAdjustDirection is enabled`() {
        val headYaw = 20.0f
        val headPitch = 10.0f

        // Default (not inverted)
        val (backYaw, backPitch) = RotomPlayerRenderLayer.computeCameraGaze(
            CameraType.THIRD_PERSON_BACK, headYaw, headPitch,
            invertCameraDirection = false, autoAdjustDirection = true
        )
        assertEquals(RotomPlayerRenderLayer.YAW_FACING_BACK - headYaw * 0.25f, backYaw, 0.001f)
        assertEquals(headPitch * 0.20f, backPitch, 0.001f)

        val (frontYaw, frontPitch) = RotomPlayerRenderLayer.computeCameraGaze(
            CameraType.THIRD_PERSON_FRONT, headYaw, headPitch,
            invertCameraDirection = false, autoAdjustDirection = true
        )
        assertEquals(RotomPlayerRenderLayer.YAW_FACING_FRONT + headYaw * 0.25f, frontYaw, 0.001f)
        assertEquals(-headPitch * 0.20f, frontPitch, 0.001f)

        // Inverted (looks away from camera)
        val (invBackYaw, invBackPitch) = RotomPlayerRenderLayer.computeCameraGaze(
            CameraType.THIRD_PERSON_BACK, headYaw, headPitch,
            invertCameraDirection = true, autoAdjustDirection = true
        )
        assertEquals(RotomPlayerRenderLayer.YAW_FACING_FRONT + headYaw * 0.25f, invBackYaw, 0.001f)
        assertEquals(-headPitch * 0.20f, invBackPitch, 0.001f)

        val (invFrontYaw, invFrontPitch) = RotomPlayerRenderLayer.computeCameraGaze(
            CameraType.THIRD_PERSON_FRONT, headYaw, headPitch,
            invertCameraDirection = true, autoAdjustDirection = true
        )
        assertEquals(RotomPlayerRenderLayer.YAW_FACING_BACK - headYaw * 0.25f, invFrontYaw, 0.001f)
        assertEquals(headPitch * 0.20f, invFrontPitch, 0.001f)
    }

    @Test
    fun `computeCameraGaze locks to configured axis when autoAdjustDirection is disabled`() {
        for (cameraType in CameraType.entries) {
            val (normalYaw, normalPitch) = RotomPlayerRenderLayer.computeCameraGaze(
                cameraType, netHeadYaw = 30.0f, headPitch = 15.0f,
                invertCameraDirection = false, autoAdjustDirection = false
            )
            assertEquals(RotomPlayerRenderLayer.YAW_FACING_BACK, normalYaw, 0.001f)
            assertEquals(0.0f, normalPitch, 0.001f)

            val (invertedYaw, invertedPitch) = RotomPlayerRenderLayer.computeCameraGaze(
                cameraType, netHeadYaw = 30.0f, headPitch = 15.0f,
                invertCameraDirection = true, autoAdjustDirection = false
            )
            assertEquals(RotomPlayerRenderLayer.YAW_FACING_FRONT, invertedYaw, 0.001f)
            assertEquals(0.0f, invertedPitch, 0.001f)
        }
    }

    @Test
    fun `computeCameraGaze handles first person and null camera types without enum switch`() {
        val headYaw = 20.0f
        val headPitch = 10.0f

        val (fpYaw, fpPitch) = RotomPlayerRenderLayer.computeCameraGaze(
            CameraType.FIRST_PERSON, headYaw, headPitch,
            invertCameraDirection = false, autoAdjustDirection = true
        )
        assertEquals(RotomPlayerRenderLayer.YAW_FACING_BACK - headYaw * 0.20f, fpYaw, 0.001f)
        assertEquals(headPitch * 0.15f, fpPitch, 0.001f)

        // Null fallback (and by extension any non-vanilla CameraType without triggering Kotlin enum switch)
        val (nullYaw, nullPitch) = RotomPlayerRenderLayer.computeCameraGaze(
            null, headYaw, headPitch,
            invertCameraDirection = false, autoAdjustDirection = true
        )
        assertEquals(RotomPlayerRenderLayer.YAW_FACING_BACK - headYaw * 0.25f, nullYaw, 0.001f)
        assertEquals(headPitch * 0.20f, nullPitch, 0.001f)

        // Ensure no synthetic WhenMappings class is generated for RotomPlayerRenderLayer.Companion
        val hasWhenMappings = RotomPlayerRenderLayer.Companion::class.java.declaredClasses.any {
            it.simpleName == "WhenMappings"
        }
        assertFalse(hasWhenMappings, "computeCameraGaze must not use an exhaustive enum switch on CameraType")
    }

    @Test
    fun `computeShoulderX flips shoulder side when invertSide is enabled`() {
        assertEquals(RotomPlayerRenderLayer.X_SHOULDER, RotomPlayerRenderLayer.computeShoulderX(false), 0.001f)
        assertEquals(-RotomPlayerRenderLayer.X_SHOULDER, RotomPlayerRenderLayer.computeShoulderX(true), 0.001f)
    }

    @Test
    fun `radar and equip packets preserve invertSide and remain backwards compatible`() {
        val cfg = RotomRadarConfig(invertSide = true, invertCameraDirection = true, autoAdjustDirection = false)

        val saveBuf = RegistryFriendlyByteBuf(Unpooled.buffer(), null)
        SaveRotomRadarPacket(cfg).encode(saveBuf)
        val decodedSave = SaveRotomRadarPacket.decode(saveBuf)
        assertTrue(decodedSave.config.invertSide)
        assertTrue(decodedSave.config.invertCameraDirection)
        assertFalse(decodedSave.config.autoAdjustDirection)

        val syncBuf = RegistryFriendlyByteBuf(Unpooled.buffer(), null)
        SyncRotomRadarPacket(cfg).encode(syncBuf)
        val decodedSync = SyncRotomRadarPacket.decode(syncBuf)
        assertTrue(decodedSync.config.invertSide)

        val playerUuid = UUID.randomUUID()
        val equipBuf = RegistryFriendlyByteBuf(Unpooled.buffer(), null)
        SyncRotomEquipStatePacket(playerUuid, true, "RED", "bow", "pink", invertSide = true).encode(equipBuf)
        val decodedEquip = SyncRotomEquipStatePacket.decode(equipBuf)
        assertEquals(playerUuid, decodedEquip.playerUuid)
        assertTrue(decodedEquip.hasRotom)
        assertTrue(decodedEquip.invertSide)

        // Legacy SyncRotomEquipStatePacket without trailing invertSide boolean
        val legacyEquipBuf = RegistryFriendlyByteBuf(Unpooled.buffer(), null)
        legacyEquipBuf.writeUUID(playerUuid)
        legacyEquipBuf.writeBoolean(true)
        legacyEquipBuf.writeUtf("RED")
        legacyEquipBuf.writeUtf("")
        legacyEquipBuf.writeUtf("")
        val decodedLegacyEquip = SyncRotomEquipStatePacket.decode(legacyEquipBuf)
        assertFalse(decodedLegacyEquip.invertSide)
    }
}
