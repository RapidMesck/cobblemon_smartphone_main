package com.nbp.cobblemon_smartphone.compat.accessories

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.item.SmartphoneItem
import com.nbp.cobblemon_smartphone.item.SmartwatchItem
import com.nbp.cobblemon_smartphone.util.WornSmartwatch
import io.wispforest.accessories.api.AccessoriesCapability
import io.wispforest.accessories.api.slot.SlotEntryReference
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

/**
 * Accessories compatibility layer for Cobblemon Smartphone.
 * This class is only loaded when Accessories is present.
 *
 * Unlike Trinkets/Curios, Accessories is fully data-driven: smartphones are made
 * equippable through the `smartphone` slot definition plus the `accessories:smartphone`
 * item tag, so no code-side item registration is required. This layer only reads the
 * equipped state.
 */
object AccessoriesCompat {

    /**
     * @return the smartphone ItemStack equipped in any Accessories slot, or null.
     */
    fun getEquippedSmartphone(player: Player): ItemStack? = findEquipped(player) { it.item is SmartphoneItem }?.stack()

    /**
     * @return the smartwatch equipped in any Accessories slot, or null.
     */
    fun getEquippedSmartwatch(player: Player): WornSmartwatch? {
        val entry = findEquipped(player) { it.item is SmartwatchItem } ?: return null
        val slot = entry.reference()
        return WornSmartwatch(entry.stack(), visible = slot.slotContainer()?.shouldRender(slot.slot()) ?: true)
    }

    private fun findEquipped(player: Player, matches: (ItemStack) -> Boolean): SlotEntryReference? {
        return try {
            val capability = AccessoriesCapability.get(player) ?: return null
            capability.getFirstEquipped { stack -> matches(stack) }
        } catch (e: Exception) {
            CobblemonSmartphone.LOGGER.debug("Error reading Accessories slots: ${e.message}")
            null
        }
    }

    /**
     * @return true if a smartphone is equipped in any Accessories slot.
     */
    fun hasSmartphoneEquipped(player: Player): Boolean {
        return try {
            val capability = AccessoriesCapability.get(player) ?: return false
            capability.isEquipped { stack -> stack.item is SmartphoneItem }
        } catch (e: Exception) {
            CobblemonSmartphone.LOGGER.debug("Error checking Accessories: ${e.message}")
            false
        }
    }
}
