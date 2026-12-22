package com.nbp.cobblemon_smartphone.tmcloud

import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.tms.TechnicalMachines
import com.cobblemon.mod.common.block.entity.TMMachineBlockEntity
import com.cobblemon.mod.common.block.tmmachine.TMMachineMenu
import com.cobblemon.mod.common.item.components.TMMoveComponent
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundSource
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Blocks
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Virtual wrapper around Cobblemon's final [TMMachineBlockEntity], backed by [TmCloudSavedData].
 *
 * `blockEntity.level` stays `null` so no world blocks or chunks are ever mutated; progress and
 * crafting are driven by [TmMachineRemoteSession.tick].
 *
 * Deliberately avoids referencing client-only Cobblemon UI classes (such as `TMMachineScreen`)
 * so this class is 100% safe on dedicated servers.
 */
class VirtualTMMachineSession(
    private val data: TmCloudSavedData,
    private val entry: TmCloudSavedData.PlayerEntry
) {
    val blockEntity = TMMachineBlockEntity(
        VIRTUAL_POS,
        BuiltInRegistries.BLOCK.get(TM_MACHINE_BLOCK_ID).defaultBlockState()
    )

    init {
        loadFromEntry()
    }

    fun isBackedBy(savedData: TmCloudSavedData): Boolean = data === savedData

    private fun loadFromEntry() {
        blockEntity.activeMove = entry.machineMove
        blockEntity.burnActive = entry.machineBurnActive
        blockEntity.burnProgress = entry.machineBurnProgress
        blockEntity.repeatProcess = entry.machineRepeat
        for (i in 0 until TmCloudSavedData.MACHINE_SLOTS) {
            blockEntity.tmMachineInventory.setItem(i, entry.machineItems[i].copy())
        }
    }

    fun hasChangesComparedToEntry(): Boolean {
        if (entry.machineMove != blockEntity.activeMove ||
            entry.machineBurnActive != blockEntity.burnActive ||
            entry.machineBurnProgress != blockEntity.burnProgress ||
            entry.machineRepeat != blockEntity.repeatProcess
        ) {
            return true
        }
        val inv = blockEntity.tmMachineInventory
        for (i in 0 until TmCloudSavedData.MACHINE_SLOTS) {
            val saved = entry.machineItems[i]
            val current = inv.getItem(i)
            if (saved.count != current.count || !ItemStack.isSameItemSameComponents(saved, current)) {
                return true
            }
        }
        return false
    }

    fun persistIfChanged() {
        if (hasChangesComparedToEntry()) {
            persistToEntry()
        }
    }

    fun persistToEntry() {
        entry.machineMove = blockEntity.activeMove
        entry.machineBurnActive = blockEntity.burnActive
        entry.machineBurnProgress = blockEntity.burnProgress
        entry.machineRepeat = blockEntity.repeatProcess
        for (i in 0 until TmCloudSavedData.MACHINE_SLOTS) {
            entry.machineItems[i] = blockEntity.tmMachineInventory.getItem(i).copy()
        }
        data.setDirty()
    }

    private fun canCraftVirtual(): Boolean {
        val move = Moves.getByName(blockEntity.activeMove) ?: return false
        val tm = TechnicalMachines.moveToTM[move] ?: return false

        val inv = blockEntity.tmMachineInventory
        val resultStack = inv.getItem(TMMachineMenu.RESULT_SLOT)
        val craftedTmStack = ItemStack(CobblemonItems.TECHNICAL_MACHINE).also {
            TMMoveComponent.setTMMove(it, tm.moveName)
        }
        val outputOk = resultStack.isEmpty || (
            resultStack.count < resultStack.maxStackSize &&
                ItemStack.isSameItemSameComponents(resultStack, craftedTmStack)
            )
        if (!outputOk) return false

        val blankTmStack = inv.getItem(TMMachineMenu.BLANK_TM_SLOT)
        if (blankTmStack.isEmpty || blankTmStack.item != CobblemonItems.BLANK_TM) return false

        val recipes = tm.getClampedRecipe() ?: emptyList()
        for ((index, recipe) in recipes.withIndex()) {
            val slot = TMMachineMenu.INGREDIENT_SLOTS.first + index
            val provided = inv.getItem(slot)
            if (!recipe.ingredient.test(provided) || provided.count < recipe.count) return false
        }
        return true
    }

    fun tickCrafting(player: ServerPlayer?) {
        if (!blockEntity.burnActive) return

        // Before reaching the craft threshold, abort immediately if ingredients/output are no longer valid.
        if (blockEntity.burnProgress < TMMachineBlockEntity.BURN_TOTAL_TIME && !canCraftVirtual()) {
            blockEntity.burnActive = false
            blockEntity.burnProgress = 0
            persistToEntry()
            return
        }

        val currentProgress = blockEntity.burnProgress
        if (currentProgress < TMMachineBlockEntity.TOTAL_PROCESS_TIME) {
            val progressPerTick = if (currentProgress >= TMMachineBlockEntity.BURN_TOTAL_TIME) {
                1
            } else {
                TMMachineBlockEntity.BURN_PROGRESS_PER_TICK
            }
            blockEntity.burnProgress = currentProgress + progressPerTick
        }

        val postCraftTicks = if (blockEntity.burnProgress >= TMMachineBlockEntity.BURN_TOTAL_TIME) {
            blockEntity.burnProgress - TMMachineBlockEntity.BURN_TOTAL_TIME
        } else {
            0
        }
        if (postCraftTicks > 0) {
            if (postCraftTicks == CRAFT_TICKS) {
                craftVirtualTM(player)
            }
            if (postCraftTicks >= CRAFT_TICKS + RESET_DISC_TICKS) {
                blockEntity.burnProgress = 0
                blockEntity.burnActive = false
                persistToEntry()
            }
        }
    }

    private fun craftVirtualTM(player: ServerPlayer?) {
        if (!canCraftVirtual()) return
        val move = Moves.getByName(blockEntity.activeMove) ?: return
        val tm = TechnicalMachines.moveToTM[move] ?: return

        val inv = blockEntity.tmMachineInventory
        val resultStack = inv.getItem(TMMachineMenu.RESULT_SLOT)
        val craftedTmStack = ItemStack(CobblemonItems.TECHNICAL_MACHINE).also {
            TMMoveComponent.setTMMove(it, tm.moveName)
        }

        val blankTmStack = inv.getItem(TMMachineMenu.BLANK_TM_SLOT)
        val recipes = tm.getClampedRecipe() ?: emptyList()

        blankTmStack.shrink(1)
        for ((index, recipe) in recipes.withIndex()) {
            inv.getItem(TMMachineMenu.INGREDIENT_SLOTS.first + index).shrink(recipe.count)
        }

        if (resultStack.isEmpty) {
            inv.setItem(TMMachineMenu.RESULT_SLOT, craftedTmStack)
        } else {
            resultStack.grow(1)
        }

        player?.playNotifySound(CobblemonSounds.TM_MACHINE_CRAFT, SoundSource.BLOCKS, 1.0f, 1.0f)
        persistToEntry()
    }

    companion object {
        // Mirrors Cobblemon's TMMachineScreen.CRAFT_TICKS / RESET_DISC_TICKS without referencing client classes.
        private const val CRAFT_TICKS = 10
        private const val RESET_DISC_TICKS = 4

        // Off-world sentinel position so nothing ever targets a real block.
        private val VIRTUAL_POS = BlockPos(0, -256, 0)

        // Registry lookup avoids the Cobblemon 1.8.0-SNAPSHOT (getter) vs 1.8.2+ (@JvmField) ABI break on CobblemonBlocks.TM_MACHINE.
        internal val TM_MACHINE_BLOCK_ID = ResourceLocation.fromNamespaceAndPath("cobblemon", "tm_machine")
    }
}

object TmMachineRemoteSession {
    private val sessions = ConcurrentHashMap<UUID, VirtualTMMachineSession>()

    fun open(player: ServerPlayer) {
        val block = BuiltInRegistries.BLOCK.get(VirtualTMMachineSession.TM_MACHINE_BLOCK_ID)
        if (block === Blocks.AIR) return

        val data = TmCloudSavedData.get(player.server)
        val existing = sessions[player.uuid]

        // Already open on this exact session backed by the current world's SavedData.
        val currentMenu = player.containerMenu as? TMMachineMenu
        if (existing != null && existing.isBackedBy(data) && currentMenu?.tmMachineEntity === existing.blockEntity) {
            return
        }

        val session = if (existing != null && existing.isBackedBy(data)) {
            existing.persistIfChanged()
            existing
        } else {
            existing?.persistIfChanged()
            val entry = data.getOrCreate(player.uuid)
            VirtualTMMachineSession(data, entry).also { sessions[player.uuid] = it }
        }

        player.openMenu(
            SimpleMenuProvider(
                { syncId, inv, _ ->
                    TMMachineMenu(syncId, inv, session.blockEntity.tmMachineInventory, session.blockEntity.containerData)
                },
                session.blockEntity.displayName
            )
        )
    }

    fun tick(server: MinecraftServer) {
        if (sessions.isEmpty()) return
        val iter = sessions.entries.iterator()
        while (iter.hasNext()) {
            val (uuid, session) = iter.next()
            val player = server.playerList.getPlayer(uuid)
            val menu = player?.containerMenu as? TMMachineMenu
            val stillOpen = player != null && player.isAlive && !player.isSpectator && menu?.tmMachineEntity === session.blockEntity

            if (session.blockEntity.burnActive) {
                session.tickCrafting(player)
                if (stillOpen) {
                    menu?.broadcastChanges()
                }
            }

            if (!stillOpen) {
                session.persistIfChanged()
                if (!session.blockEntity.burnActive) {
                    iter.remove()
                }
            } else {
                // Only marks SavedData dirty when slots or burn state actually changed.
                session.persistIfChanged()
            }
        }
    }

    fun onPlayerDisconnect(playerUuid: UUID) {
        val session = sessions[playerUuid] ?: return
        session.persistIfChanged()
        if (!session.blockEntity.burnActive) {
            sessions.remove(playerUuid, session)
        }
    }

    fun clearAll() {
        sessions.values.forEach { it.persistToEntry() }
        sessions.clear()
    }
}
