package com.nbp.cobblemon_smartphone.compat.xaero

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.isModLoaded
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen

/**
 * Opens the map screen of Xaero's World Map the same way its own key does.
 *
 * The mod has no API for this, so its classes are only reached through reflection and this object
 * is always safe to load, including on setups without the mod.
 */
object XaeroWorldMapBridge {
    private const val MOD_ID = "xaeroworldmap"
    private const val SESSION_CLASS = "xaero.map.WorldMapSession"
    private const val MAP_SCREEN_CLASS = "xaero.map.gui.GuiMap"

    val isAvailable: Boolean by lazy { isModLoaded(MOD_ID) }

    /** Returns false if the map could not be opened, which includes a map that is still loading. */
    fun openMap(): Boolean {
        val minecraft = Minecraft.getInstance()
        return try {
            val sessionClass = Class.forName(SESSION_CLASS)
            val session = sessionClass.getMethod("getCurrentSession").invoke(null) ?: return false
            if (sessionClass.getMethod("isUsable").invoke(session) != true) return false

            // GuiMap(Screen parent, Screen escape, MapProcessor mapProcessor, Entity player)
            val screen = Class.forName(MAP_SCREEN_CLASS).constructors.first { it.parameterCount == 4 }.newInstance(
                null, null, sessionClass.getMethod("getMapProcessor").invoke(session), minecraft.cameraEntity
            )
            minecraft.setScreen(screen as Screen)
            true
        } catch (e: Exception) {
            CobblemonSmartphone.LOGGER.error("Failed to open Xaero's World Map", e)
            false
        }
    }
}
