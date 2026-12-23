package com.nbp.cobblemon_smartphone.client.keybind

import com.cobblemon.mod.common.CobblemonSounds
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.actions.PokedexAction
import com.nbp.cobblemon_smartphone.api.QuickActionBindings
import com.nbp.cobblemon_smartphone.api.SmartphoneAction
import com.nbp.cobblemon_smartphone.api.SmartphoneActionRegistry
import com.nbp.cobblemon_smartphone.energy.hasEnoughEnergy
import com.nbp.cobblemon_smartphone.item.SmartphoneColor
import com.nbp.cobblemon_smartphone.item.SmartphoneItem
import com.nbp.cobblemon_smartphone.util.SmartphoneHelper
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

/**
 * Resolves and fires smartphone apps from a Quick Action hotkey slot or the smartwatch, without
 * requiring the smartphone screen to be open. Mirrors the context [SmartphoneScreen.init] normally sets up
 * (contextSmartphone/contextColor/PokedexAction.requestedPokedexType) since several actions'
 * onClick()/isEnabled() implementations depend on it.
 */
object QuickActionDispatcher {
    private const val ERROR_COLOR = 0xfd0100

    fun trigger(slot: Int) {
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return
        if (minecraft.screen != null) return
        if (!CobblemonSmartphone.config.features.enableQuickActions) return

        val actionId = QuickActionBindings.actionIdFor(slot)
        if (actionId == null) {
            player.displayClientMessage(
                Component.translatable("message.nbp.quick_action.unassigned").withColor(ERROR_COLOR),
                true
            )
            return
        }

        launch(actionId)
    }

    /**
     * Opens the app [actionId] on the smartphone the player carries, as if tapped on its home screen.
     * Tells the player why on the action bar when that isn't possible.
     *
     * @param onResult called right before the app opens, or with false when it can't be opened
     */
    fun launch(actionId: String, onResult: (opened: Boolean) -> Unit = {}) =
        withPhone(actionId, onResult) { action, _, _ -> action.onClick() }

    /** Opens the app [actionId] straight on one of its screens, with the same requirements as [launch]. */
    fun launchInto(actionId: String, screen: (SmartphoneColor, ItemStack) -> Screen) =
        withPhone(actionId) { _, color, phone ->
            if (color != null) Minecraft.getInstance().setScreen(screen(color, phone))
        }

    private fun withPhone(
        actionId: String,
        onResult: (opened: Boolean) -> Unit = {},
        open: (action: SmartphoneAction, color: SmartphoneColor?, phone: ItemStack) -> Unit
    ) {
        val player = Minecraft.getInstance().player ?: return
        val smartphoneStack = SmartphoneHelper.getSmartphone(player)
        if (smartphoneStack == null) {
            player.displayClientMessage(
                Component.translatable("message.nbp.quick_action.no_phone").withColor(ERROR_COLOR),
                true
            )
            return onResult(false)
        }

        val color = (smartphoneStack.item as? SmartphoneItem)?.getColor()
        SmartphoneHelper.contextSmartphone = smartphoneStack
        SmartphoneHelper.contextColor = color
        if (color != null) {
            PokedexAction.requestedPokedexType = color.toPokedexType()
        }

        try {
            val action = SmartphoneActionRegistry.getEnabledActions().firstOrNull { it.id == actionId }
            if (action == null) {
                player.displayClientMessage(
                    Component.translatable("message.nbp.quick_action.unavailable").withColor(ERROR_COLOR),
                    true
                )
                return onResult(false)
            }
            val cost = CobblemonSmartphone.config.energy.getCost(actionId)
            if (!smartphoneStack.hasEnoughEnergy(cost)) {
                player.playSound(CobblemonSounds.GUI_CLICK, 0.5f, 0.5f)
                player.displayClientMessage(
                    Component.translatable("message.cobblemon_smartphone.insufficient_energy", cost).withColor(ERROR_COLOR),
                    true
                )
                return onResult(false)
            }
            onResult(true)
            open(action, color, smartphoneStack)
        } finally {
            SmartphoneHelper.contextSmartphone = null
            SmartphoneHelper.contextColor = null
        }
    }
}
