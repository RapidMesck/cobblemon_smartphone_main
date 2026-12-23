package com.nbp.cobblemon_smartphone.client.smartwatch

import com.nbp.cobblemon_smartphone.api.QuickActionBindings
import com.nbp.cobblemon_smartphone.api.SmartphoneActionOrder
import com.nbp.cobblemon_smartphone.api.SmartphoneActionRegistry
import com.nbp.cobblemon_smartphone.api.SmartphoneHiddenActions
import com.nbp.cobblemon_smartphone.client.RotomDroneClientManager
import com.nbp.cobblemon_smartphone.client.gui.SmartphoneSettingsScreen
import com.nbp.cobblemon_smartphone.client.keybind.QuickActionDispatcher
import com.nbp.cobblemon_smartphone.client.keybind.SmartphoneKeybinds
import com.nbp.cobblemon_smartphone.client.scanner.ScannerManager
import com.nbp.cobblemon_smartphone.client.social.SocialPhotoClient
import com.nbp.cobblemon_smartphone.item.SmartphoneItem
import com.nbp.cobblemon_smartphone.network.packet.SetSmartwatchHologramPacket
import com.nbp.cobblemon_smartphone.network.packet.SmartwatchHologram
import com.nbp.cobblemon_smartphone.theme.SmartphoneTheme
import com.nbp.cobblemon_smartphone.theme.SmartphoneThemeHelper
import com.nbp.cobblemon_smartphone.theme.SmartphoneThemeRegistry
import com.nbp.cobblemon_smartphone.util.SmartphoneHelper
import com.nbp.cobblemon_smartphone.util.SmartwatchHelper
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import kotlin.math.pow
import kotlin.math.sign

/**
 * State of the smartwatch app wheel. Holding the key raises the arm and projects the hologram, the
 * mouse or a controller stick aims at an app and releasing the key opens it. The game keeps running and the player can walk;
 * only the camera is locked.
 *
 * [SmartwatchArmRenderer] and [SmartwatchHologramRenderer] draw it.
 */
object SmartwatchWheel {
    const val OPEN_MILLIS = 320f
    const val CLOSE_MILLIS = 220f
    private const val ERROR_COLOR = 0xfd0100

    private val timeline = WheelTimeline(OPEN_MILLIS, CLOSE_MILLIS)
    val cursor = WheelCursor()

    private var keyWasDown = false
    private var pages: List<List<WheelSlot>> = emptyList()

    /** Last state sent to the server, which shows it to the other players. */
    private var sharedHologram: SmartwatchHologram? = null

    var watch: ItemStack = ItemStack.EMPTY
        private set
    var phone: ItemStack? = null
        private set
    var theme: SmartphoneTheme? = null
        private set
    var page = 0
        private set
    var aimedSector: Int? = null
        private set

    val pageCount: Int get() = pages.size
    val slots: List<WheelSlot> get() = pages.getOrElse(page) { emptyList() }
    val aimedSlot: WheelSlot? get() = aimedSector?.let(slots::getOrNull)

    /** True while the wheel takes the mouse. The closing animation still runs after this turns false. */
    @JvmStatic
    fun isOpen(): Boolean = timeline.isOpen

    @JvmStatic
    fun isVisible(): Boolean = progress() > 0f

    fun progress(): Float = timeline.progress(Util.getMillis())

    /** How far the arm covers the off hand, from 0 to 1. */
    @JvmStatic
    fun armProgress(): Float = WheelTimeline.arm(progress())

    fun tick() {
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return reset()
        val keyDown = SmartphoneKeybinds.SMARTWATCH.isDown
        val pressed = keyDown && !keyWasDown
        keyWasDown = keyDown

        if (isOpen()) {
            phone = SmartphoneHelper.getSmartphone(player)
            when {
                !canUse(minecraft, player) || SmartwatchHelper.getSmartwatch(player) == null -> cancel()
                !keyDown -> confirm()
            }
        } else if (pressed && canUse(minecraft, player)) {
            open(minecraft, player)
        }
        shareHologram()
    }

    private fun shareHologram() {
        val colors = theme?.colors
        val hologram = if (isOpen() && colors != null) {
            SmartwatchHologram(aimedSector, (if (phone != null) colors.primary else colors.danger) and 0xFFFFFF)
        } else {
            null
        }
        if (hologram == sharedHologram) return
        sharedHologram = hologram
        SetSmartwatchHologramPacket(hologram).sendToServer()
    }

    private fun canUse(minecraft: Minecraft, player: LocalPlayer): Boolean =
        minecraft.screen == null &&
            minecraft.isWindowActive &&
            !minecraft.options.hideGui &&
            player.isAlive &&
            !player.isSpectator &&
            !player.isSleeping &&
            !player.isUsingItem &&
            !ScannerManager.isActive &&
            !SocialPhotoClient.isCameraActive() &&
            !RotomDroneClientManager.isActive()

    private fun open(minecraft: Minecraft, player: LocalPlayer) {
        if (!SmartwatchHelper.isEnabled()) {
            if (SmartwatchHelper.findSmartwatch(player) != null) {
                player.displayClientMessage(Component.translatable("message.nbp.smartwatch.disabled").withColor(ERROR_COLOR), true)
            }
            return
        }
        watch = SmartwatchHelper.getSmartwatch(player) ?: return
        phone = SmartphoneHelper.getSmartphone(player)
        SmartphoneThemeRegistry.ensureLoaded(minecraft.resourceManager)
        theme = SmartphoneThemeHelper.resolveCurrentTheme(phone)
        pages = WheelPages.build(
            favorites = QuickActionBindings.currentBindings(),
            enabled = SmartphoneActionOrder.apply(SmartphoneActionRegistry.getEnabledActions()),
            isHidden = SmartphoneHiddenActions::isHidden,
            registered = SmartphoneActionRegistry::getActionById
        )
        page = 0
        cursor.reset()
        aimedSector = null
        minecraft.gameMode?.stopDestroyBlock()
        timeline.set(true, Util.getMillis())
        if (phone == null) SmartwatchSounds.denied()
    }

    /**
     * Opens the aimed app, or the favorites editor from a free favorite. Does nothing but close the wheel
     * when the pointer is in the center.
     */
    private fun confirm() {
        val slot = aimedSlot
        val phone = phone
        when {
            slot == null || phone == null || !slot.isUsable -> cancel()
            slot.action != null -> {
                close()
                // Opening an app may take a moment, so the sound goes first
                QuickActionDispatcher.launch(slot.action.id) { opened ->
                    if (opened) SmartwatchSounds.select() else SmartwatchSounds.denied()
                }
            }
            else -> {
                close()
                openEditor(phone, slot.favorite)
            }
        }
    }

    private val WheelSlot.isUsable: Boolean get() = action != null || isFreeFavorite

    private fun openEditor(phone: ItemStack, slot: Int?) {
        val color = (phone.item as? SmartphoneItem)?.getColor() ?: return
        Minecraft.getInstance().setScreen(
            SmartphoneSettingsScreen(color, phone, SmartphoneSettingsScreen.SettingsTab.WATCH, favoriteSlot = slot)
        )
        SmartwatchSounds.select()
    }

    @JvmStatic
    fun cancel() {
        if (!isOpen()) return
        close()
        SmartwatchSounds.close()
    }

    private fun close() = timeline.set(false, Util.getMillis())

    fun reset() {
        timeline.reset()
        cursor.reset()
        keyWasDown = false
        pages = emptyList()
        watch = ItemStack.EMPTY
        phone = null
        theme = null
        aimedSector = null
        sharedHologram = null
    }

    // --- Mouse and controller, forwarded by the mixins and by Controlify while the wheel is open ---

    @JvmStatic
    fun onMouseMove(dx: Double, dy: Double) {
        // The key is only checked once per tick: freeze the aim right when it is released
        if (!SmartphoneKeybinds.SMARTWATCH.isDown || phone == null) return
        // Same response as the camera at the player's sensitivity
        val sensitivity = Minecraft.getInstance().options.sensitivity().get() * 0.6 + 0.2
        val scale = sensitivity.pow(3) * 8.0
        cursor.move(dx * scale, dy * scale)
        aimedSector = cursor.sector()
    }

    /** Position of the camera stick, once per tick while a controller is in use. See [WheelCursor.point]. */
    fun onStick(x: Float, y: Float) {
        if (!SmartphoneKeybinds.SMARTWATCH.isDown || phone == null) return
        cursor.point(x, y)
        aimedSector = cursor.sector()
    }

    @JvmStatic
    fun onScroll(amount: Double) {
        if (amount == 0.0 || pageCount < 2) return
        page = (page - amount.sign.toInt()).mod(pageCount)
        SmartwatchSounds.page(forward = amount < 0)
    }

    /** Left click opens the aimed app without waiting for the key; right click closes the wheel. */
    @JvmStatic
    fun onMousePress(button: Int) {
        when (button) {
            0 -> if (aimedSlot?.isUsable == true) confirm()
            1 -> cancel()
        }
    }
}
