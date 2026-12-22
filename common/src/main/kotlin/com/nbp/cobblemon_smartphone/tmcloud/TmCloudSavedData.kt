package com.nbp.cobblemon_smartphone.tmcloud

import net.minecraft.core.HolderLookup
import net.minecraft.core.NonNullList
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.server.MinecraftServer
import net.minecraft.world.ContainerHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.saveddata.SavedData
import java.util.UUID

/**
 * World-level store for each player's TM Cloud storage and virtual TM Machine state,
 * persisted in `data/cobblemon_smartphone_tm_cloud.dat`.
 */
class TmCloudSavedData : SavedData() {

    class PlayerEntry {
        var blankTmCount: Int = 0
        val tmCounts: MutableMap<String, Int> = linkedMapOf()

        // Virtual TM Machine state (5 slots: 0=result, 1=blank TM, 2..4=ingredients)
        var machineMove: String = ""
        var machineBurnActive: Boolean = false
        var machineBurnProgress: Int = 0
        var machineRepeat: Boolean = false
        val machineItems: NonNullList<ItemStack> = NonNullList.withSize(MACHINE_SLOTS, ItemStack.EMPTY)

        fun snapshotCounts(): Map<String, Int> = LinkedHashMap(tmCounts)
    }

    private val players = mutableMapOf<UUID, PlayerEntry>()

    fun getOrCreate(playerUuid: UUID): PlayerEntry {
        return players.getOrPut(playerUuid) { PlayerEntry() }
    }

    fun getBlankCount(playerUuid: UUID): Int = players[playerUuid]?.blankTmCount ?: 0

    fun getMoveCount(playerUuid: UUID, moveName: String): Int {
        val key = normalizeMove(moveName)
        return players[playerUuid]?.tmCounts?.get(key) ?: 0
    }

    fun addBlank(playerUuid: UUID, delta: Int): Int {
        if (delta <= 0) return 0
        val entry = getOrCreate(playerUuid)
        val next = (entry.blankTmCount.toLong() + delta.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val added = next - entry.blankTmCount
        entry.blankTmCount = next
        if (added > 0) setDirty()
        return added
    }

    fun removeBlank(playerUuid: UUID, amount: Int): Int {
        if (amount <= 0) return 0
        val entry = players[playerUuid] ?: return 0
        val taken = amount.coerceAtMost(entry.blankTmCount)
        if (taken > 0) {
            entry.blankTmCount -= taken
            setDirty()
        }
        return taken
    }

    fun addMove(playerUuid: UUID, moveName: String, delta: Int): Int {
        val key = normalizeMove(moveName)
        if (key.isEmpty() || delta <= 0) return 0
        val entry = getOrCreate(playerUuid)
        val current = entry.tmCounts[key] ?: 0
        val next = (current.toLong() + delta.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val added = next - current
        if (added > 0) {
            entry.tmCounts[key] = next
            setDirty()
        }
        return added
    }

    fun removeMove(playerUuid: UUID, moveName: String, amount: Int): Int {
        val key = normalizeMove(moveName)
        if (key.isEmpty() || amount <= 0) return 0
        val entry = players[playerUuid] ?: return 0
        val current = entry.tmCounts[key] ?: 0
        val taken = amount.coerceAtMost(current)
        if (taken > 0) {
            val remaining = current - taken
            if (remaining <= 0) entry.tmCounts.remove(key) else entry.tmCounts[key] = remaining
            setDirty()
        }
        return taken
    }

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        val list = ListTag()
        for ((uuid, entry) in players) {
            val pTag = CompoundTag()
            pTag.putUUID(KEY_UUID, uuid)
            pTag.putInt(KEY_BLANK_COUNT, entry.blankTmCount)

            val tmsTag = CompoundTag()
            for ((move, count) in entry.tmCounts) {
                if (count > 0) tmsTag.putInt(move, count)
            }
            pTag.put(KEY_TMS, tmsTag)

            val machineTag = CompoundTag()
            machineTag.putString(KEY_MACHINE_MOVE, entry.machineMove)
            machineTag.putBoolean(KEY_MACHINE_ACTIVE, entry.machineBurnActive)
            machineTag.putInt(KEY_MACHINE_PROGRESS, entry.machineBurnProgress)
            machineTag.putBoolean(KEY_MACHINE_REPEAT, entry.machineRepeat)
            ContainerHelper.saveAllItems(machineTag, entry.machineItems, registries)
            pTag.put(KEY_MACHINE, machineTag)

            list.add(pTag)
        }
        tag.put(KEY_PLAYERS, list)
        return tag
    }

    companion object {
        const val NAME = "cobblemon_smartphone_tm_cloud"
        const val MACHINE_SLOTS = 6

        private const val KEY_PLAYERS = "players"
        private const val KEY_UUID = "uuid"
        private const val KEY_BLANK_COUNT = "blankTmCount"
        private const val KEY_TMS = "tms"
        private const val KEY_MACHINE = "machine"
        private const val KEY_MACHINE_MOVE = "activeMove"
        private const val KEY_MACHINE_ACTIVE = "burnActive"
        private const val KEY_MACHINE_PROGRESS = "burnProgress"
        private const val KEY_MACHINE_REPEAT = "repeatProcess"

        fun normalizeMove(name: String): String = name.trim().lowercase()

        private fun load(tag: CompoundTag, registries: HolderLookup.Provider): TmCloudSavedData {
            val data = TmCloudSavedData()
            val list = tag.getList(KEY_PLAYERS, Tag.TAG_COMPOUND.toInt())
            for (i in 0 until list.size) {
                val pTag = list.getCompound(i)
                if (!pTag.hasUUID(KEY_UUID)) continue
                val uuid = pTag.getUUID(KEY_UUID)
                val entry = PlayerEntry()
                entry.blankTmCount = pTag.getInt(KEY_BLANK_COUNT).coerceAtLeast(0)

                val tmsTag = pTag.getCompound(KEY_TMS)
                for (key in tmsTag.allKeys) {
                    val count = tmsTag.getInt(key)
                    if (count > 0) entry.tmCounts[normalizeMove(key)] = count
                }

                if (pTag.contains(KEY_MACHINE, Tag.TAG_COMPOUND.toInt())) {
                    val machineTag = pTag.getCompound(KEY_MACHINE)
                    entry.machineMove = machineTag.getString(KEY_MACHINE_MOVE)
                    entry.machineBurnActive = machineTag.getBoolean(KEY_MACHINE_ACTIVE)
                    entry.machineBurnProgress = machineTag.getInt(KEY_MACHINE_PROGRESS).coerceAtLeast(0)
                    entry.machineRepeat = machineTag.getBoolean(KEY_MACHINE_REPEAT)
                    ContainerHelper.loadAllItems(machineTag, entry.machineItems, registries)
                }

                data.players[uuid] = entry
            }
            return data
        }

        private val FACTORY = Factory(
            { TmCloudSavedData() },
            { tag, registries -> load(tag, registries) },
            null
        )

        fun get(server: MinecraftServer): TmCloudSavedData {
            return server.overworld().dataStorage.computeIfAbsent(FACTORY, NAME)
        }
    }
}
