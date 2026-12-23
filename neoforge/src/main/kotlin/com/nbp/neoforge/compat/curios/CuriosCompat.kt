package com.nbp.neoforge.compat.curios

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.item.SmartphoneItem
import com.nbp.cobblemon_smartphone.item.SmartwatchItem
import com.nbp.cobblemon_smartphone.util.WornSmartwatch
import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneItems
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import top.theillusivec4.curios.api.CuriosApi
import top.theillusivec4.curios.api.SlotContext
import top.theillusivec4.curios.api.SlotResult
import top.theillusivec4.curios.api.type.capability.ICurioItem

/**
 * Empty ICurioItem implementation for smartphones.
 * No special behavior needed - just allows the item to be equipped in curio slots.
 */
class SmartphoneCurio : ICurioItem

/**
 * The smartwatch has no use action of its own, so right-clicking puts it on.
 * The slot is null when Accessories' compatibility layer makes the call.
 */
class SmartwatchCurio : ICurioItem {
    override fun canEquipFromUse(slotContext: SlotContext?, stack: ItemStack): Boolean = true
}

/**
 * Curios compatibility layer for Cobblemon Smartphone.
 * This class is only loaded when Curios is present.
 */
object CuriosCompat {
    
    private val smartphoneCurio = SmartphoneCurio()
    private val smartwatchCurio = SmartwatchCurio()

    /**
     * Checks if the player has a smartphone equipped in any Curios slot.
     * @param player The player to check
     * @return The smartphone ItemStack if found, null otherwise
     */
    fun getEquippedSmartphone(player: Player): ItemStack? = findEquipped(player) { it.item is SmartphoneItem }?.stack()

    /** The smartwatch equipped in any Curios slot, or null. */
    fun getEquippedSmartwatch(player: Player): WornSmartwatch? =
        findEquipped(player) { it.item is SmartwatchItem }?.let { WornSmartwatch(it.stack(), it.slotContext().visible()) }

    private fun findEquipped(player: Player, matches: (ItemStack) -> Boolean): SlotResult? {
        return try {
            val curiosOpt = CuriosApi.getCuriosInventory(player)
            if (curiosOpt.isPresent) {
                val curios = curiosOpt.get()
                val slot = curios.findFirstCurio { stack -> matches(stack) }
                if (slot.isPresent) {
                    return slot.get()
                }
            }
            null
        } catch (e: Exception) {
            CobblemonSmartphone.LOGGER.debug("Error reading Curios slots: ${e.message}")
            null
        }
    }

    /**
     * Checks if the player has a smartphone equipped in any Curios slot.
     * @param player The player to check
     * @return true if a smartphone is equipped in a Curios slot
     */
    fun hasSmartphoneEquipped(player: Player): Boolean {
        return try {
            val curiosOpt = CuriosApi.getCuriosInventory(player)
            if (curiosOpt.isPresent) {
                val curios = curiosOpt.get()
                curios.findFirstCurio { stack -> stack.item is SmartphoneItem }.isPresent
            } else {
                false
            }
        } catch (e: Exception) {
            CobblemonSmartphone.LOGGER.debug("Error checking Curios: ${e.message}")
            false
        }
    }

    /**
     * Registers all smartphones as curios using the ICurioItem interface implementation
     */
    fun register() {
        // Register all smartphone items as valid curios
        CobblemonSmartphoneItems.all().forEach { item ->
            CuriosApi.registerCurio(item, if (item is SmartwatchItem) smartwatchCurio else smartphoneCurio)
        }
        
        CobblemonSmartphone.LOGGER.info("Curios integration enabled - registered ${CobblemonSmartphoneItems.all().size} smartphones")
    }
}
