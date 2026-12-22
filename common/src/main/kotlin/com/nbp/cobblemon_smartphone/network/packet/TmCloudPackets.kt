package com.nbp.cobblemon_smartphone.network.packet

import com.cobblemon.mod.common.Cobblemon
import com.nbp.cobblemon_smartphone.tmcloud.TmCloudSavedData
import com.nbp.cobblemon_smartphone.util.smartphoneResource
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

class RequestTmCloudSyncPacket : CobblemonSmartphoneNetworkPacket<RequestTmCloudSyncPacket> {
    companion object {
        val ID = smartphoneResource("request_tm_cloud_sync")
        fun decode(@Suppress("UNUSED_PARAMETER") buffer: RegistryFriendlyByteBuf) = RequestTmCloudSyncPacket()
    }

    override val id = ID
    override fun encode(buffer: RegistryFriendlyByteBuf) {}
}

class SyncTmCloudPacket(
    val blankTmCount: Int,
    val tmCounts: Map<String, Int>,
    val infiniteTmUses: Boolean = false
) : CobblemonSmartphoneNetworkPacket<SyncTmCloudPacket> {
    companion object {
        val ID = smartphoneResource("sync_tm_cloud")

        fun fromData(player: ServerPlayer): SyncTmCloudPacket {
            val data = TmCloudSavedData.get(player.server)
            val entry = data.getOrCreate(player.uuid)
            return SyncTmCloudPacket(
                blankTmCount = entry.blankTmCount,
                tmCounts = entry.snapshotCounts(),
                infiniteTmUses = Cobblemon.config.infiniteTmUses
            )
        }

        fun decode(buffer: RegistryFriendlyByteBuf): SyncTmCloudPacket {
            val blankCount = buffer.readVarInt().coerceAtLeast(0)
            val infiniteUses = buffer.readBoolean()
            val size = buffer.readVarInt().coerceIn(0, 4096)
            val map = LinkedHashMap<String, Int>(size)
            repeat(size) {
                val move = buffer.readUtf(64)
                val count = buffer.readVarInt().coerceAtLeast(0)
                if (move.isNotEmpty() && count > 0) map[move] = count
            }
            return SyncTmCloudPacket(blankCount, map, infiniteUses)
        }
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeVarInt(blankTmCount.coerceAtLeast(0))
        buffer.writeBoolean(infiniteTmUses)
        val entries = tmCounts.entries.filter { it.key.isNotEmpty() && it.value > 0 }
        buffer.writeVarInt(entries.size)
        for ((move, count) in entries) {
            buffer.writeUtf(move, 64)
            buffer.writeVarInt(count)
        }
    }
}

class TmCloudDepositPacket(
    val mode: Mode,
    val moveName: String = "",
    val all: Boolean = false
) : CobblemonSmartphoneNetworkPacket<TmCloudDepositPacket> {
    enum class Mode {
        ALL,
        ALL_TMS,
        ALL_BLANKS,
        SINGLE_MOVE,
        SINGLE_BLANK
    }

    companion object {
        val ID = smartphoneResource("tm_cloud_deposit")

        fun decode(buffer: RegistryFriendlyByteBuf): TmCloudDepositPacket {
            val ordinal = buffer.readVarInt().coerceIn(0, Mode.entries.lastIndex)
            val mode = Mode.entries[ordinal]
            val moveName = buffer.readUtf(64)
            val all = buffer.readBoolean()
            return TmCloudDepositPacket(mode, moveName, all)
        }
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeVarInt(mode.ordinal)
        buffer.writeUtf(moveName, 64)
        buffer.writeBoolean(all)
    }
}

class TmCloudWithdrawPacket(
    val isBlank: Boolean,
    val moveName: String,
    val count: Int
) : CobblemonSmartphoneNetworkPacket<TmCloudWithdrawPacket> {
    companion object {
        val ID = smartphoneResource("tm_cloud_withdraw")

        fun decode(buffer: RegistryFriendlyByteBuf): TmCloudWithdrawPacket {
            val isBlank = buffer.readBoolean()
            val moveName = buffer.readUtf(64)
            val count = buffer.readVarInt().coerceIn(1, 64)
            return TmCloudWithdrawPacket(isBlank, moveName, count)
        }
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeBoolean(isBlank)
        buffer.writeUtf(moveName, 64)
        buffer.writeVarInt(count.coerceIn(1, 64))
    }
}

class TmCloudTeachPacket(
    val pokemonUuid: UUID,
    val moveName: String,
    val useInventoryFallback: Boolean = true
) : CobblemonSmartphoneNetworkPacket<TmCloudTeachPacket> {
    companion object {
        val ID = smartphoneResource("tm_cloud_teach")

        fun decode(buffer: RegistryFriendlyByteBuf): TmCloudTeachPacket {
            val uuid = buffer.readUUID()
            val moveName = buffer.readUtf(64)
            val fallback = buffer.readBoolean()
            return TmCloudTeachPacket(uuid, moveName, fallback)
        }
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeUUID(pokemonUuid)
        buffer.writeUtf(moveName, 64)
        buffer.writeBoolean(useInventoryFallback)
    }
}

class TmCloudTeachResultPacket(
    val status: Status,
    val pokemonName: String,
    val moveName: String,
    val benched: Boolean = false
) : CobblemonSmartphoneNetworkPacket<TmCloudTeachResultPacket> {
    enum class Status {
        SUCCESS,
        CANNOT_LEARN,
        ALREADY_KNOWN,
        NOT_OWNED,
        POKEMON_NOT_FOUND,
        IN_BATTLE
    }

    companion object {
        val ID = smartphoneResource("tm_cloud_teach_result")

        fun decode(buffer: RegistryFriendlyByteBuf): TmCloudTeachResultPacket {
            val ordinal = buffer.readVarInt().coerceIn(0, Status.entries.lastIndex)
            val status = Status.entries[ordinal]
            val pokemonName = buffer.readUtf(64)
            val moveName = buffer.readUtf(64)
            val benched = buffer.readBoolean()
            return TmCloudTeachResultPacket(status, pokemonName, moveName, benched)
        }
    }

    override val id = ID

    override fun encode(buffer: RegistryFriendlyByteBuf) {
        buffer.writeVarInt(status.ordinal)
        buffer.writeUtf(pokemonName, 64)
        buffer.writeUtf(moveName, 64)
        buffer.writeBoolean(benched)
    }
}
