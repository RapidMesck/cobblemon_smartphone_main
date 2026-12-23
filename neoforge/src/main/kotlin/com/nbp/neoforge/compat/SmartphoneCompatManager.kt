package com.nbp.neoforge.compat

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.actions.OpenAE2Action
import com.nbp.cobblemon_smartphone.actions.OpenRefinedStorageAction
import com.nbp.cobblemon_smartphone.api.SmartphoneStorageLinkRegistry
import com.nbp.cobblemon_smartphone.compat.ae2.AE2AccessHolder
import com.nbp.cobblemon_smartphone.compat.refinedstorage.RefinedStorageAccessHolder
import com.nbp.cobblemon_smartphone.item.SmartphoneItem
import com.nbp.cobblemon_smartphone.util.WornSmartwatch
import com.nbp.neoforge.compat.accessories.AccessoriesCompat
import com.nbp.neoforge.compat.ae2.AE2AccessImpl
import com.nbp.neoforge.compat.ae2.AE2Link
import com.nbp.neoforge.compat.curios.CuriosCompat
import com.nbp.neoforge.compat.refinedstorage.RefinedStorageAccessImpl
import com.nbp.neoforge.compat.refinedstorage.RefinedStorageLink
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.neoforged.fml.ModList

/**
 * Manages optional mod compatibility for Cobblemon Smartphone on NeoForge.
 */
object SmartphoneCompatManager {

    private var curiosLoaded: Boolean = false
    private var accessoriesLoaded: Boolean = false

    /**
     * Initializes all optional mod compatibilities.
     * Should be called during mod initialization.
     */
    fun init() {
        curiosLoaded = ModList.get().isLoaded("curios")
        accessoriesLoaded = ModList.get().isLoaded("accessories")

        if (curiosLoaded) {
            try {
                CuriosCompat.register()
                CobblemonSmartphone.LOGGER.info("Curios compatibility initialized successfully")
            } catch (e: Throwable) {
                CobblemonSmartphone.LOGGER.error("Failed to initialize Curios compatibility", e)
                curiosLoaded = false
            }
        }

        // Accessories is fully data-driven (slot + item tag), so no code registration is needed.
        if (accessoriesLoaded) {
            CobblemonSmartphone.LOGGER.info("Accessories compatibility initialized successfully")
        }

        if (ModList.get().isLoaded(OpenRefinedStorageAction.MOD_ID)) {
            try {
                SmartphoneStorageLinkRegistry.register(RefinedStorageLink)
                RefinedStorageAccessHolder.instance = RefinedStorageAccessImpl
                CobblemonSmartphone.LOGGER.info("Refined Storage compatibility initialized successfully")
            } catch (e: Throwable) {
                CobblemonSmartphone.LOGGER.error("Failed to initialize Refined Storage compatibility", e)
            }
        }

        if (ModList.get().isLoaded(OpenAE2Action.MOD_ID)) {
            try {
                SmartphoneStorageLinkRegistry.register(AE2Link)
                AE2AccessHolder.instance = AE2AccessImpl
                CobblemonSmartphone.LOGGER.info("Applied Energistics 2 compatibility initialized successfully")
            } catch (e: Throwable) {
                CobblemonSmartphone.LOGGER.error("Failed to initialize Applied Energistics 2 compatibility", e)
            }
        }
    }

    /**
     * Checks if Curios mod is loaded and available.
     */
    fun isCuriosLoaded(): Boolean = curiosLoaded

    /**
     * Checks if Accessories mod is loaded and available.
     */
    fun isAccessoriesLoaded(): Boolean = accessoriesLoaded

    /**
     * Gets a smartphone from Curios slots if available.
     * @param player The player to check
     * @return The smartphone ItemStack if found in Curios slots, null otherwise
     */
    fun getSmartphoneFromCurios(player: Player): ItemStack? {
        if (!curiosLoaded) return null
        return try {
            CuriosCompat.getEquippedSmartphone(player)
        } catch (e: Throwable) {
            CobblemonSmartphone.LOGGER.error("Error checking Curios slots", e)
            null
        }
    }

    /**
     * Gets a smartphone from Accessories slots if available.
     * @param player The player to check
     * @return The smartphone ItemStack if found in Accessories slots, null otherwise
     */
    fun getSmartphoneFromAccessories(player: Player): ItemStack? {
        if (!accessoriesLoaded) return null
        return try {
            AccessoriesCompat.getEquippedSmartphone(player)
        } catch (e: Throwable) {
            CobblemonSmartphone.LOGGER.error("Error checking Accessories slots", e)
            null
        }
    }

    /**
     * Gets a smartphone from the player's inventory or equipment slots.
     * Curios and Accessories slots are checked first if available.
     * @param player The player to check
     * @return The smartphone ItemStack if found, null otherwise
     */
    fun getSmartphone(player: Player): ItemStack? {
        // First check Curios slots if available
        if (curiosLoaded) {
            val curiosSmartphone = getSmartphoneFromCurios(player)
            if (curiosSmartphone != null) {
                return curiosSmartphone
            }
        }

        // Then check Accessories slots if available
        if (accessoriesLoaded) {
            val accessoriesSmartphone = getSmartphoneFromAccessories(player)
            if (accessoriesSmartphone != null) {
                return accessoriesSmartphone
            }
        }

        // Fallback to regular inventory check
        return player.inventory.items.firstOrNull { it.item is SmartphoneItem }
    }

    /** Whether any of the loaded mods adds the wrist slot of the smartwatch. */
    fun hasWristSlot(): Boolean = curiosLoaded || accessoriesLoaded

    /** Gets the smartwatch worn in an accessory slot, or null. The inventory is not checked. */
    fun getWornSmartwatch(player: Player): WornSmartwatch? {
        return try {
            (if (curiosLoaded) CuriosCompat.getEquippedSmartwatch(player) else null)
                ?: if (accessoriesLoaded) AccessoriesCompat.getEquippedSmartwatch(player) else null
        } catch (e: Throwable) {
            CobblemonSmartphone.LOGGER.error("Error checking accessory slots for a smartwatch", e)
            null
        }
    }

    /**
     * Gets the SmartphoneItem from the found smartphone, if any.
     * @param player The player to check
     * @return The SmartphoneItem if a smartphone was found, null otherwise
     */
    fun getSmartphoneItem(player: Player): SmartphoneItem? {
        return getSmartphone(player)?.item as? SmartphoneItem
    }
}
