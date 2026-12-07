package com.nbp.cobblemon_smartphone.network.packet

import com.nbp.cobblemon_smartphone.rotom.RotomRadarConfig
import com.nbp.cobblemon_smartphone.rotom.RotomTarget
import com.nbp.cobblemon_smartphone.util.smartphoneResource
import net.minecraft.network.RegistryFriendlyByteBuf

class SyncRotomRadarPacket(val config: RotomRadarConfig) : CobblemonSmartphoneNetworkPacket<SyncRotomRadarPacket> {
    companion object {
        val ID = smartphoneResource("sync_rotom_radar")

        fun decode(buffer: RegistryFriendlyByteBuf): SyncRotomRadarPacket {
            val enabled = buffer.readBoolean()
            val shinyAlert = buffer.readBoolean()
            val targetAlert = buffer.readBoolean()
            val soundAlert = buffer.readBoolean()
            val autoScanPokedex = if (buffer.isReadable) buffer.readBoolean() else true
            val targetsSize = buffer.readVarInt().coerceIn(0, 100)
            val targets = mutableListOf<RotomTarget>()
            for (i in 0 until targetsSize) {
                val id = buffer.readUtf(64)
                val species = buffer.readUtf(64)
                val minIv = buffer.readVarInt()
                val min31s = buffer.readVarInt()
                val nature = buffer.readUtf(64)
                val shinyOnly = buffer.readBoolean()
                val targetEnabled = buffer.readBoolean()
                targets.add(
                    RotomTarget(
                        id = id,
                        species = species,
                        minIvPercent = minIv,
                        minPerfectIvs = min31s,
                        nature = nature,
                        shinyOnly = shinyOnly,
                        enabled = targetEnabled
                    )
                )
            }
            val language = if (buffer.isReadable) buffer.readUtf(16) else "en"
            val scanDisplayMode = if (buffer.isReadable) buffer.readVarInt() else RotomRadarConfig.DISPLAY_FULL
            val hudTracker = if (buffer.isReadable) buffer.readBoolean() else true
            val invertCameraDirection = if (buffer.isReadable) buffer.readBoolean() else false
            val autoAdjustDirection = if (buffer.isReadable) buffer.readBoolean() else true
            val firstPersonBroadcast = if (buffer.isReadable) buffer.readBoolean() else true
            val autoCloseDialogue = if (buffer.isReadable) buffer.readBoolean() else true
            val autoCloseSeconds = if (buffer.isReadable) {
                buffer.readVarInt().coerceIn(RotomRadarConfig.MIN_AUTO_CLOSE_SECONDS, RotomRadarConfig.MAX_AUTO_CLOSE_SECONDS)
            } else {
                RotomRadarConfig.DEFAULT_AUTO_CLOSE_SECONDS
            }
            val invertSide = if (buffer.isReadable) buffer.readBoolean() else false
            return SyncRotomRadarPacket(
                RotomRadarConfig(
                    enabled = enabled,
                    shinyAlert = shinyAlert,
                    targetAlert = targetAlert,
                    soundAlert = soundAlert,
                    targets = targets,
                    autoScanPokedex = autoScanPokedex,
                    language = language,
                    scanDisplayMode = scanDisplayMode,
                    hudTracker = hudTracker,
                    invertCameraDirection = invertCameraDirection,
                    autoAdjustDirection = autoAdjustDirection,
                    invertSide = invertSide,
                    firstPersonBroadcast = firstPersonBroadcast,
                    autoCloseDialogue = autoCloseDialogue,
                    autoCloseSeconds = autoCloseSeconds
                )
            )
        }
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeBoolean(config.enabled)
        buffer.writeBoolean(config.shinyAlert)
        buffer.writeBoolean(config.targetAlert)
        buffer.writeBoolean(config.soundAlert)
        buffer.writeBoolean(config.autoScanPokedex)
        buffer.writeVarInt(config.targets.size)
        for (target in config.targets) {
            buffer.writeUtf(target.id, 64)
            buffer.writeUtf(target.species, 64)
            buffer.writeVarInt(target.minIvPercent)
            buffer.writeVarInt(target.minPerfectIvs)
            buffer.writeUtf(target.nature, 64)
            buffer.writeBoolean(target.shinyOnly)
            buffer.writeBoolean(target.enabled)
        }
        buffer.writeUtf(config.language, 16)
        buffer.writeVarInt(config.scanDisplayMode)
        buffer.writeBoolean(config.hudTracker)
        buffer.writeBoolean(config.invertCameraDirection)
        buffer.writeBoolean(config.autoAdjustDirection)
        buffer.writeBoolean(config.firstPersonBroadcast)
        buffer.writeBoolean(config.autoCloseDialogue)
        buffer.writeVarInt(
            config.autoCloseSeconds.coerceIn(
                RotomRadarConfig.MIN_AUTO_CLOSE_SECONDS,
                RotomRadarConfig.MAX_AUTO_CLOSE_SECONDS
            )
        )
        buffer.writeBoolean(config.invertSide)
    }
}
