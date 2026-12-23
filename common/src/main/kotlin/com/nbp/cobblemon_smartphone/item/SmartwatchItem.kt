package com.nbp.cobblemon_smartphone.item

import com.nbp.cobblemon_smartphone.registry.CobblemonSmartphoneItems
import com.nbp.cobblemon_smartphone.util.SmartwatchHelper
import com.nbp.cobblemon_smartphone.util.smartphoneResource
import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag

/**
 * Wrist companion of the smartphone. A single item covers the 16 colors: the color lives in the
 * vanilla `minecraft:base_color` component and is applied by tinting (see [SmartwatchPalette]).
 */
class SmartwatchItem : Item(Properties().stacksTo(1)) {

    override fun getName(stack: ItemStack): Component =
        Component.translatable("item.cobblemon_smartphone.smartwatch.colored", super.getName(stack), colorName(stack))

    override fun appendHoverText(
        stack: ItemStack,
        context: TooltipContext,
        tooltipComponents: MutableList<Component>,
        tooltipFlag: TooltipFlag
    ) {
        tooltipComponents.add(
            Component.translatable("tooltip.cobblemon_smartphone.smartwatch.desc").withStyle(ChatFormatting.GRAY)
        )
        tooltipComponents.add(
            if (SmartwatchHelper.isEnabled()) {
                Component.translatable(
                    "tooltip.cobblemon_smartphone.smartwatch.use_hint",
                    Component.keybind("key.cobblemon_smartphone.smartwatch").withStyle(ChatFormatting.AQUA)
                ).withStyle(ChatFormatting.GRAY)
            } else {
                Component.translatable("message.nbp.smartwatch.disabled").withStyle(ChatFormatting.RED)
            }
        )
        tooltipComponents.add(
            Component.translatable("tooltip.cobblemon_smartphone.smartwatch.dye_hint").withStyle(ChatFormatting.DARK_GRAY)
        )
    }

    private fun colorName(stack: ItemStack): MutableComponent =
        Component.translatable("color.minecraft.${stack.getSmartwatchColor().modelName}")

    companion object {
        val DEFAULT_COLOR = SmartphoneColor.BLACK

        /** 3D model, used when the watch is held. The inventory keeps the flat icon. */
        @JvmField
        val HAND_MODEL: ResourceLocation = smartphoneResource("item/smartwatch_3d")

        fun createColored(color: SmartphoneColor): ItemStack =
            ItemStack(CobblemonSmartphoneItems.SMARTWATCH).apply { setSmartwatchColor(color) }

        fun getTintColor(stack: ItemStack, tintIndex: Int): Int =
            SmartwatchPalette.tint(stack.getSmartwatchColor(), tintIndex)
    }
}

/** Colors without a smartphone equivalent (added by other mods) fall back to the default one. */
fun ItemStack.getSmartwatchColor(): SmartphoneColor =
    get(DataComponents.BASE_COLOR)?.let(SmartphoneColor::fromDyeColorOrNull) ?: SmartwatchItem.DEFAULT_COLOR

fun ItemStack.setSmartwatchColor(color: SmartphoneColor) {
    set(DataComponents.BASE_COLOR, color.toDyeColor())
}
