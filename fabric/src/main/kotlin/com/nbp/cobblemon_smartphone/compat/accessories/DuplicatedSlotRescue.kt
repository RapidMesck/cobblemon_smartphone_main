package com.nbp.cobblemon_smartphone.compat.accessories

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.server.TickTask
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack

/**
 * The Trinkets layer of Accessories used to turn our Trinkets slots into a second smartphone slot
 * and a second smartwatch slot. Those slots are gone (see `trinkets_slots` in the resources), and
 * Accessories deletes the items of a slot that no longer exists. So the items leave the old slots
 * here, in the saved player data, before Accessories reads it.
 */
object DuplicatedSlotRescue {
    private val OLD_TO_OWN_SLOT = mapOf(
        "trinket_group_legs-smartphone" to "smartphone",
        "trinket_group_offhand-smartwatch" to "smartwatch"
    )

    @JvmStatic
    fun rescue(player: ServerPlayer, playerData: CompoundTag) {
        // The layer also writes a copy of the items for Trinkets, which gives them back when
        // Accessories is gone. Rescuing them too would duplicate them.
        if (!FabricLoader.getInstance().isModLoaded("accessories")) return

        val slots = playerData.getCompound("fabric:attachments")
            .getCompound("accessories:inventory_holder")
            .getCompound("accessories_containers")

        for ((oldName, ownName) in OLD_TO_OWN_SLOT) {
            val oldSlot = slots.getCompound(oldName)
            slots.remove(oldName)
            for (item in oldSlot.items("items") + oldSlot.items("cosmetics")) {
                CobblemonSmartphone.LOGGER.info("Moving ${item.getString("id")} of ${player.scoreboardName} out of the removed slot $oldName")
                if (!moveToOwnSlot(slots, ownName, item) && !moveToInventory(playerData, item)) {
                    dropAfterJoin(player, item)
                }
            }
        }
    }

    private fun moveToOwnSlot(slots: CompoundTag, name: String, item: CompoundTag): Boolean {
        if (!slots.contains(name) || slots.getCompound(name).items("items").isNotEmpty()) return false
        item.putInt("Slot", 0)
        slots.getCompound(name).put("items", ListTag().apply { add(item) })
        return true
    }

    private fun moveToInventory(playerData: CompoundTag, item: CompoundTag): Boolean {
        val inventory = playerData.items("Inventory")
        val used = inventory.map { it.getByte("Slot").toInt() }
        val free = (0 until 36).firstOrNull { it !in used } ?: return false
        item.putByte("Slot", free.toByte())
        playerData.put("Inventory", ListTag().apply { addAll(inventory + item) })
        return true
    }

    /**
     * The player is still loading, so the item can only be dropped in the next server task.
     * Mods that show the inventory of an offline player load it without joining, and may do so many
     * times: those must not drop anything.
     */
    private fun dropAfterJoin(player: ServerPlayer, item: CompoundTag) {
        val stack = ItemStack.parseOptional(player.registryAccess(), item)
        val server = player.server
        server.tell(TickTask(server.tickCount) {
            if (server.playerList.getPlayer(player.uuid) === player) player.drop(stack, false)
        })
    }

    private fun CompoundTag.items(key: String): List<CompoundTag> =
        getList(key, Tag.TAG_COMPOUND.toInt()).map { it as CompoundTag }
}
