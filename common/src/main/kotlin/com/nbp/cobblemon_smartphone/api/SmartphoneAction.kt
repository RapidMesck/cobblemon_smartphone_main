package com.nbp.cobblemon_smartphone.api

import net.minecraft.resources.ResourceLocation
import net.minecraft.network.chat.Component

interface SmartphoneAction {
    val id: String
    val texture: ResourceLocation
    val hoverTexture: ResourceLocation

    /**
     * Optional monochrome glyph mask (white on transparent, same size as [texture]). When set, the
     * icon is rendered dynamically: the glyph is tinted to the active theme and drawn over the
     * theme-tinted squircle, so [texture] / [hoverTexture] are not drawn. Return null (the default)
     * to draw [texture] / [hoverTexture] as finished icons.
     *
     * Theme `app_icons` / `app_hover_icons` overrides for this action still take priority.
     */
    val glyph: ResourceLocation?
        get() = null

    val displayName: Component
        get() = Component.translatable(
            "cobblemon_smartphone.action.${id.substringAfter(':').replace('/', '.')}"
        )
    fun onClick()
    fun isEnabled(): Boolean = true

    /**
     * Number shown as a notification badge on this app's home-screen icon. Return 0 (the default)
     * for no badge.
     *
     * Called on the render thread every frame — keep it a cheap read of already-synced client
     * state, never a network call or file I/O.
     */
    fun badgeCount(): Int = 0
}
