package com.nbp.cobblemon_smartphone.recipe

import com.nbp.cobblemon_smartphone.item.SmartphoneColor
import com.nbp.cobblemon_smartphone.item.SmartphoneItem
import com.nbp.cobblemon_smartphone.item.SmartwatchItem
import com.nbp.cobblemon_smartphone.item.getSmartwatchColor
import com.nbp.cobblemon_smartphone.item.setSmartwatchColor
import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneItems
import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneRecipeSerializers
import net.minecraft.core.HolderLookup
import net.minecraft.world.item.DyeItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingBookCategory
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CustomRecipe
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.level.Level

/**
 * Allows dyeing any crafted smartphone or smartwatch with a vanilla/modded [DyeItem] to change its
 * color while preserving all item data components (upgrades, battery capacity & charge, Rotom
 * fusion, accessories, skins, storage links, custom name, etc.).
 */
class SmartphoneDyeRecipe internal constructor(
    category: CraftingBookCategory,
    private val colorOf: (ItemStack) -> SmartphoneColor?,
    private val recolor: (ItemStack, SmartphoneColor) -> ItemStack
) : CustomRecipe(category) {

    constructor(category: CraftingBookCategory) : this(category, ::deviceColorOf, ::recolorDevice)

    override fun matches(input: CraftingInput, level: Level): Boolean {
        return findIngredients(input) != null
    }

    override fun assemble(input: CraftingInput, registries: HolderLookup.Provider): ItemStack {
        val (deviceStack, targetColor) = findIngredients(input) ?: return ItemStack.EMPTY
        return recolor(deviceStack, targetColor)
    }

    override fun canCraftInDimensions(width: Int, height: Int): Boolean = width * height >= 2

    override fun getSerializer(): RecipeSerializer<*> = CobblemonSmartphoneRecipeSerializers.SMARTPHONE_DYEING

    internal fun matchesInput(input: CraftingInput): Boolean = findIngredients(input) != null

    private fun findIngredients(input: CraftingInput): Pair<ItemStack, SmartphoneColor>? {
        var deviceStack: ItemStack? = null
        var deviceColor: SmartphoneColor? = null
        var dyeItem: DyeItem? = null

        for (slot in 0 until input.size()) {
            val stack = input.getItem(slot)
            if (stack.isEmpty) continue

            val item = stack.item
            val color = colorOf(stack)
            when {
                color != null -> {
                    if (deviceStack != null) return null
                    deviceStack = stack
                    deviceColor = color
                }
                item is DyeItem -> {
                    if (dyeItem != null) return null
                    dyeItem = item
                }
                else -> return null
            }
        }

        val device = deviceStack ?: return null
        val currentColor = deviceColor ?: return null
        val dye = dyeItem ?: return null
        val targetColor = SmartphoneColor.fromDyeColorOrNull(dye.dyeColor) ?: return null
        if (currentColor == targetColor) return null

        return device to targetColor
    }

    private companion object {
        fun deviceColorOf(stack: ItemStack): SmartphoneColor? = when (val item = stack.item) {
            is SmartphoneItem -> item.getColor()
            is SmartwatchItem -> stack.getSmartwatchColor()
            else -> null
        }

        /** Each phone color is its own item, while the watch keeps its color in a component. */
        fun recolorDevice(stack: ItemStack, color: SmartphoneColor): ItemStack =
            if (stack.item is SmartwatchItem) {
                stack.copyWithCount(1).apply { setSmartwatchColor(color) }
            } else {
                stack.transmuteCopy(CobblemonSmartphoneItems.getSmartphone(color), 1)
            }
    }
}
