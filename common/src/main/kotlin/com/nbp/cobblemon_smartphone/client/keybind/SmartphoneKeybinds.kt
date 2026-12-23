package com.nbp.cobblemon_smartphone.client.keybind

import com.cobblemon.mod.common.CobblemonSounds
import com.nbp.cobblemon_smartphone.client.gui.SmartphoneScreen
import com.nbp.cobblemon_smartphone.client.smartwatch.WheelPages
import com.nbp.cobblemon_smartphone.item.SmartphoneItem
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import org.lwjgl.glfw.GLFW

object SmartphoneKeybinds {
    private const val CATEGORY = "key.categories.cobblemon_smartphone"

    val OPEN_SMARTPHONE: KeyMapping = KeyMapping(
        "key.cobblemon_smartphone.open",
        GLFW.GLFW_KEY_K,
        CATEGORY
    )

    val SCANNER: KeyMapping = KeyMapping(
        "key.cobblemon_smartphone.scanner",
        GLFW.GLFW_KEY_C,
        CATEGORY
    )

    val DISMISS_DIALOGUE: KeyMapping = KeyMapping(
        "key.cobblemon_smartphone.dismiss_dialogue",
        GLFW.GLFW_KEY_Y,
        CATEGORY
    )

    val ROTOM_DRONE: KeyMapping = KeyMapping(
        "key.cobblemon_smartphone.rotom_drone",
        GLFW.GLFW_KEY_UNKNOWN,
        CATEGORY
    )

    /** Held to raise the smartwatch and aim at an app, released to open it. */
    val SMARTWATCH: KeyMapping = KeyMapping(
        "key.cobblemon_smartphone.smartwatch",
        GLFW.GLFW_KEY_Z,
        CATEGORY
    )

    /** Accepts the invite or call on the screen, or opens the notification on top. */
    val NOTIFICATION_ACCEPT: KeyMapping = KeyMapping(
        "key.cobblemon_smartphone.notification_accept",
        GLFW.GLFW_KEY_ENTER,
        CATEGORY
    )

    /** Declines or cancels it, hangs up when held, or puts the notification on top away. */
    val NOTIFICATION_DECLINE: KeyMapping = KeyMapping(
        "key.cobblemon_smartphone.notification_decline",
        GLFW.GLFW_KEY_BACKSPACE,
        CATEGORY
    )

    /** One per sector of the smartwatch wheel, which shows the same slots as its favorites. */
    const val QUICK_ACTION_SLOT_COUNT = WheelPages.SECTORS

    val QUICK_ACTION_SLOTS: List<KeyMapping> = (0 until QUICK_ACTION_SLOT_COUNT).map { index ->
        KeyMapping(
            "key.cobblemon_smartphone.quick_action_${index + 1}",
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
        )
    }

    fun handleKeybinds() {
            val player = Minecraft.getInstance().player ?: return

        // Verifica se o jogador tem um smartphone no inventário
        val smartphone = player.inventory.items.firstOrNull { it.item is SmartphoneItem }
            ?: (if (player.offhandItem.item is SmartphoneItem) player.offhandItem else null)
        if (smartphone != null) {
            val smartphoneItem = smartphone.item as SmartphoneItem
            Minecraft.getInstance().setScreen(SmartphoneScreen(smartphoneItem.getColor(), smartphone))
            player.playSound(CobblemonSounds.POKEDEX_OPEN, 0.5f, 1f)
        }
    }
}
