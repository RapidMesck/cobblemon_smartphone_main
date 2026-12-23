package com.nbp.cobblemon_smartphone.compat.controlify

import com.nbp.cobblemon_smartphone.CobblemonSmartphone
import com.nbp.cobblemon_smartphone.client.gui.SmartphoneScreen
import com.nbp.cobblemon_smartphone.client.keybind.SmartphoneKeybinds
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWheel
import com.nbp.cobblemon_smartphone.client.ui.hd.HdPhoneScreen
import dev.isxander.controlify.api.ControlifyApi
import dev.isxander.controlify.api.bind.ControlifyBindApi
import dev.isxander.controlify.api.bind.InputBindingSupplier
import dev.isxander.controlify.api.entrypoint.ControlifyEntrypoint
import dev.isxander.controlify.api.entrypoint.InitContext
import dev.isxander.controlify.api.entrypoint.PreInitContext
import dev.isxander.controlify.api.event.ControlifyEvents
import dev.isxander.controlify.api.ingameinput.LookInputModifier
import dev.isxander.controlify.bindings.BindContext
import dev.isxander.controlify.bindings.ControlifyBindings
import dev.isxander.controlify.bindings.input.ButtonInput
import dev.isxander.controlify.controller.input.GamepadInputs
import dev.isxander.controlify.screenop.ScreenProcessor
import dev.isxander.controlify.screenop.ScreenProcessorProvider
import dev.isxander.controlify.virtualmouse.VirtualMouseBehaviour
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import kotlin.math.hypot

/**
 * Controller support for the smartwatch wheel, through the optional Controlify mod: the camera stick aims
 * at an app and a button of its own closes the wheel. The bumpers and triggers need nothing from here, they
 * reach the wheel through the vanilla hotbar, attack and use actions.
 *
 * Only Controlify may load this class. It finds it through the "controlify" entrypoint on Fabric and
 * through META-INF/services on NeoForge.
 */
class ControlifyCompat : ControlifyEntrypoint {
    private var closeWheel: InputBindingSupplier? = null

    /** Kept after the wheel closes until the stick rests, or the camera would turn to where the player was aiming. */
    private var cameraLocked = false

    override fun onControlifyPreInit(context: PreInitContext) = register(context.bindings())

    /** Controlify 2.2 and older call this one, which is no longer part of the interface. */
    @Suppress("unused")
    fun onControlifyInit(controlify: ControlifyApi) = register(ControlifyBindApi.get())

    override fun onControlifyInit(context: InitContext) = Unit

    override fun onControllersDiscovered(controlify: ControlifyApi) = Unit

    private fun register(bindings: ControlifyBindApi) {
        ControlifyEvents.LOOK_INPUT_MODIFIER.register(::onLook)
        ScreenProcessorProvider.registerProvider(SmartphoneScreen::class.java, ::PhoneScreenProcessor)
        ScreenProcessorProvider.registerProvider(HdPhoneScreen::class.java, ::PhoneScreenProcessor)

        // These come last because Controlify 2.2 refuses them. There the player can still use the binding that
        // Controlify makes for every key, and only the button that closes the wheel is missing.
        val wheelOpen = BindContext(
            ResourceLocation.fromNamespaceAndPath(CobblemonSmartphone.ID, "smartwatch_wheel")
        ) { SmartwatchWheel.isOpen() }
        bindings.registerBindContext(wheelOpen)

        // Every button already has a function in game, so the player chooses the one that opens the wheel.
        // It is not offered to Controlify's radial menu, which can't hold a button.
        bindings.registerBinding {
            it.id(CobblemonSmartphone.ID, "smartwatch")
                .name(Component.translatable("key.cobblemon_smartphone.smartwatch"))
                .description(Component.translatable("controlify.binding.cobblemon_smartphone.smartwatch.desc"))
                .category(CATEGORY)
                .allowedContexts(BindContext.IN_GAME)
                .keyEmulation(SmartphoneKeybinds.SMARTWATCH)
                .addKeyCorrelation(SmartphoneKeybinds.SMARTWATCH)
        }
        closeWheel = bindings.registerBinding {
            it.id(CobblemonSmartphone.ID, "smartwatch_close")
                .name(Component.translatable("controlify.binding.cobblemon_smartphone.smartwatch_close"))
                .description(Component.translatable("controlify.binding.cobblemon_smartphone.smartwatch_close.desc"))
                .category(CATEGORY)
                .allowedContexts(wheelOpen)
                .defaultInput(ButtonInput(GamepadInputs.EAST_BUTTON))
        }
    }

    /** Runs once per tick in game, while the controller is the device in use. */
    private fun onLook(event: LookInputModifier) {
        val controller = event.controller()
        // Read from the bindings because the event's own value already has the camera's sensitivity and inversion
        val x = ControlifyBindings.LOOK_RIGHT.on(controller).analogueNow() - ControlifyBindings.LOOK_LEFT.on(controller).analogueNow()
        val y = ControlifyBindings.LOOK_DOWN.on(controller).analogueNow() - ControlifyBindings.LOOK_UP.on(controller).analogueNow()

        if (SmartwatchWheel.isOpen()) {
            cameraLocked = true
            if (closeWheel?.on(controller)?.justPressed() == true) SmartwatchWheel.cancel() else SmartwatchWheel.onStick(x, y)
        } else if (hypot(x, y) < STICK_REST) {
            cameraLocked = false
        }
        if (cameraLocked) event.lookInput().zero()
    }

    /** The phone's screens draw their own controls, which only a cursor can reach. */
    private class PhoneScreenProcessor<T : Screen>(screen: T) : ScreenProcessor<T>(screen) {
        override fun virtualMouseBehaviour(): VirtualMouseBehaviour = VirtualMouseBehaviour.ENABLED
    }

    private companion object {
        const val STICK_REST = 0.15f
        val CATEGORY: Component = Component.translatable("key.categories.cobblemon_smartphone")
    }
}
