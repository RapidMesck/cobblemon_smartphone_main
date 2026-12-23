package com.nbp.cobblemon_smartphone.util

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.item.SmartwatchItem
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

/** Smartwatch in the wrist slot. [visible] is false when the player turned off the display of that slot. */
class WornSmartwatch(val stack: ItemStack, val visible: Boolean = true)

object SmartwatchHelper {
    /** Reads the wrist slot added by the accessory mods. Set by each platform. */
    var getWornSmartwatchImpl: ((Player) -> WornSmartwatch?)? = null

    /** Whether an accessory mod adds a wrist slot. Set by each platform. */
    var hasWristSlotImpl: () -> Boolean = { false }

    /** `enableSmartwatch` of the server the client is on. Null outside a world and on a dedicated server. */
    @Volatile
    var syncedEnabled: Boolean? = null

    /** Whether the server allows the smartwatch. While it doesn't, the watch is an item that does nothing. */
    fun isEnabled(isClientSide: Boolean = true): Boolean =
        syncedEnabled.takeIf { isClientSide } ?: CobblemonSmartphone.config.features.enableSmartwatch

    /** The smartwatch the player can use: the one from [findSmartwatch], unless the server disabled it. */
    fun getSmartwatch(player: Player): ItemStack? =
        if (isEnabled(player.level().isClientSide)) findSmartwatch(player) else null

    /** The smartwatch on the wrist slot, or else the first one carried in the inventory. */
    fun findSmartwatch(player: Player): ItemStack? =
        getWornSmartwatchImpl?.invoke(player)?.stack
            ?: player.inventory.items.firstOrNull { it.item is SmartwatchItem }
            ?: player.offhandItem.takeIf { it.item is SmartwatchItem }

    /**
     * The smartwatch to show on the player's arm. With an accessory mod it has to be in the wrist slot;
     * without one, carrying it is wearing it, except while it is the item in the hand.
     */
    fun getDisplayedSmartwatch(player: Player): ItemStack? {
        if (!isEnabled(player.level().isClientSide)) return null
        if (hasWristSlotImpl()) {
            return getWornSmartwatchImpl?.invoke(player)?.takeIf { it.visible }?.stack
        }
        val held = player.mainHandItem
        return player.inventory.items.firstOrNull { it.item is SmartwatchItem && it !== held }
    }
}
