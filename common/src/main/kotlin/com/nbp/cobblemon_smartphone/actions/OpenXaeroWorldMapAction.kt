package com.nbp.cobblemon_smartphone.actions

import com.cobblemon.mod.common.CobblemonSounds
import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.api.SmartphoneAction
import com.nbp.cobblemon_smartphone.compat.xaero.XaeroWorldMapBridge
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

object OpenXaeroWorldMapAction : SmartphoneAction {
    override val id = "${CobblemonSmartphone.ID}:xaero_world_map"
    override val texture = ResourceLocation.fromNamespaceAndPath(CobblemonSmartphone.ID, "textures/gui/buttons/world_map.png")
    override val hoverTexture = ResourceLocation.fromNamespaceAndPath(CobblemonSmartphone.ID, "textures/gui/buttons/world_map_hover.png")
    override val glyph: ResourceLocation = ResourceLocation.fromNamespaceAndPath(CobblemonSmartphone.ID, "textures/gui/buttons/glyphs/world_map.png")

    override fun onClick() {
        val player = Minecraft.getInstance().player ?: return
        player.playSound(CobblemonSounds.POKEDEX_CLICK, 0.5f, 1f)
        if (!XaeroWorldMapBridge.openMap()) {
            Minecraft.getInstance().setScreen(null)
            player.displayClientMessage(Component.translatable("message.nbp.world_map.open_failed").withColor(0xfd0100), true)
        }
    }

    override fun isEnabled(): Boolean =
        CobblemonSmartphone.config.features.enableXaeroWorldMap && XaeroWorldMapBridge.isAvailable
}
