package com.nbp.cobblemon_smartphone.network.packet

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.client.smartwatch.WheelPages
import com.nbp.cobblemon_smartphone.item.SmartphoneColor
import com.nbp.cobblemon_smartphone.util.smartphoneResource
import net.minecraft.network.RegistryFriendlyByteBuf
import java.util.UUID

/**
 * What other players can see of an open app wheel: the aimed [sector] and the [color] of the hologram.
 * The apps on it are never sent.
 */
data class SmartwatchHologram(val sector: Int?, val color: Int) {
    fun write(buffer: RegistryFriendlyByteBuf) {
        buffer.writeByte(sector ?: NO_VALUE)
        buffer.writeMedium(color)
    }

    companion object {
        private const val RGB = 0xFFFFFF

        fun read(buffer: RegistryFriendlyByteBuf): SmartwatchHologram {
            val sector = buffer.readByte().toInt().takeIf { it in 0 until WheelPages.SECTORS }
            return SmartwatchHologram(sector, buffer.readMedium() and RGB)
        }

        fun writeOptional(buffer: RegistryFriendlyByteBuf, hologram: SmartwatchHologram?) {
            buffer.writeBoolean(hologram != null)
            hologram?.write(buffer)
        }

        fun readOptional(buffer: RegistryFriendlyByteBuf): SmartwatchHologram? =
            if (buffer.readBoolean()) read(buffer) else null
    }
}

private const val NO_VALUE = -1

/** Client -> server: the player opened, aimed or closed (null) the app wheel. */
class SetSmartwatchHologramPacket(val hologram: SmartwatchHologram?) : CobblemonSmartphoneNetworkPacket<SetSmartwatchHologramPacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) = SmartwatchHologram.writeOptional(buffer, hologram)

    companion object {
        val ID = smartphoneResource("set_smartwatch_hologram")

        fun decode(buffer: RegistryFriendlyByteBuf) = SetSmartwatchHologramPacket(SmartwatchHologram.readOptional(buffer))
    }
}

/** Server -> client: the smartwatch on the arm of [playerUuid] (null = none) and its hologram (null = closed). */
class SyncSmartwatchPacket(
    val playerUuid: UUID,
    val watchColor: SmartphoneColor?,
    val hologram: SmartwatchHologram?
) : CobblemonSmartphoneNetworkPacket<SyncSmartwatchPacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeUUID(playerUuid)
        buffer.writeByte(watchColor?.ordinal ?: NO_VALUE)
        SmartwatchHologram.writeOptional(buffer, hologram)
    }

    companion object {
        val ID = smartphoneResource("sync_smartwatch")

        fun decode(buffer: RegistryFriendlyByteBuf) = SyncSmartwatchPacket(
            playerUuid = buffer.readUUID(),
            watchColor = SmartphoneColor.entries.getOrNull(buffer.readByte().toInt()),
            hologram = SmartwatchHologram.readOptional(buffer)
        )
    }
}

/** Server -> client, on join: whether this server allows the smartwatch. */
class SyncSmartwatchConfigPacket(val enabled: Boolean) : CobblemonSmartphoneNetworkPacket<SyncSmartwatchConfigPacket> {
    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeBoolean(enabled)
    }

    companion object {
        val ID = smartphoneResource("sync_smartwatch_config")

        fun decode(buffer: RegistryFriendlyByteBuf) = SyncSmartwatchConfigPacket(buffer.readBoolean())

        fun fromServerConfig() = SyncSmartwatchConfigPacket(CobblemonSmartphone.config.features.enableSmartwatch)
    }
}
