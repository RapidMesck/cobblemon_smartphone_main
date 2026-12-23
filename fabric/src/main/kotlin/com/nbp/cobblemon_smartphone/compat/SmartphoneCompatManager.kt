package com.nbp.cobblemon_smartphone.compat

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.actions.OpenRefinedStorageAction
import com.nbp.cobblemon_smartphone.api.SmartphoneStorageLinkRegistry
import com.nbp.cobblemon_smartphone.compat.accessories.AccessoriesCompat
import com.nbp.cobblemon_smartphone.compat.refinedstorage.RefinedStorageAccessHolder
import com.nbp.cobblemon_smartphone.compat.refinedstorage.RefinedStorageAccessImpl
import com.nbp.cobblemon_smartphone.compat.refinedstorage.RefinedStorageLink
import com.nbp.cobblemon_smartphone.compat.trinkets.TrinketsCompat
import com.nbp.cobblemon_smartphone.item.SmartphoneItem
import com.nbp.cobblemon_smartphone.util.WornSmartwatch
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

/**
 * Manages optional mod compatibility for Cobblemon Smartphone.
 */
object SmartphoneCompatManager {

    private var trinketsLoaded: Boolean = false
    private var accessoriesLoaded: Boolean = false

    /**
     * Initializes all optional mod compatibilities.
     * Should be called during mod initialization.
     */
    fun init() {
        trinketsLoaded = FabricLoader.getInstance().isModLoaded("trinkets")
        accessoriesLoaded = FabricLoader.getInstance().isModLoaded("accessories")

        if (trinketsLoaded) {
            try {
                TrinketsCompat.register()
                CobblemonSmartphone.LOGGER.info("Trinkets compatibility initialized successfully")
            } catch (e: Throwable) {
                CobblemonSmartphone.LOGGER.error("Failed to initialize Trinkets compatibility", e)
                trinketsLoaded = false
            }
        }

        // Accessories is fully data-driven (slot + item tag), so no code registration is needed.
        if (accessoriesLoaded) {
            CobblemonSmartphone.LOGGER.info("Accessories compatibility initialized successfully")
        }

        if (FabricLoader.getInstance().isModLoaded(OpenRefinedStorageAction.MOD_ID)) {
            try {
                SmartphoneStorageLinkRegistry.register(RefinedStorageLink)
                RefinedStorageAccessHolder.instance = RefinedStorageAccessImpl
                CobblemonSmartphone.LOGGER.info("Refined Storage compatibility initialized successfully")
            } catch (e: Throwable) {
                CobblemonSmartphone.LOGGER.error("Failed to initialize Refined Storage compatibility", e)
            }
        }

        if (FabricLoader.getInstance().isModLoaded("team_reborn_energy")) {
            try {
                com.nbp.cobblemon_smartphone.compat.energy.SmartphoneFabricEnergyStorage.register()
                CobblemonSmartphone.LOGGER.info("TeamReborn Energy compatibility initialized successfully")
            } catch (e: Throwable) {
                CobblemonSmartphone.LOGGER.error("Failed to initialize TeamReborn Energy compatibility", e)
            }
        }
    }

    /**
     * Checks if Trinkets mod is loaded and available.
     */
    fun isTrinketsLoaded(): Boolean = trinketsLoaded

    /**
     * Checks if Accessories mod is loaded and available.
     */
    fun isAccessoriesLoaded(): Boolean = accessoriesLoaded

    /**
     * Gets a smartphone from Trinkets slots if available.
     * @param player The player to check
     * @return The smartphone ItemStack if found in Trinkets slots, null otherwise
     */
    fun getSmartphoneFromTrinkets(player: Player): ItemStack? {
        if (!trinketsLoaded) return null
        return try {
            TrinketsCompat.getEquippedSmartphone(player)
        } catch (e: Throwable) {
            CobblemonSmartphone.LOGGER.error("Error checking Trinkets slots", e)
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
     * Trinkets and Accessories slots are checked first if available.
     * @param player The player to check
     * @return The smartphone ItemStack if found, null otherwise
     */
    fun getSmartphone(player: Player): ItemStack? {
        // First check Trinkets slots if available
        if (trinketsLoaded) {
            val trinketsSmartphone = getSmartphoneFromTrinkets(player)
            if (trinketsSmartphone != null) {
                return trinketsSmartphone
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
    fun hasWristSlot(): Boolean = trinketsLoaded || accessoriesLoaded

    /** Gets the smartwatch worn in an accessory slot, or null. The inventory is not checked. */
    fun getWornSmartwatch(player: Player): WornSmartwatch? {
        return try {
            (if (trinketsLoaded) TrinketsCompat.getEquippedSmartwatch(player) else null)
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
