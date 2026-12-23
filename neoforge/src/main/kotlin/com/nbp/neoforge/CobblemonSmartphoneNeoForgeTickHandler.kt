package com.nbp.neoforge

import com.nbp.cobblemon_smartphone.client.GpsClientState
import com.nbp.cobblemon_smartphone.client.RotomDroneClientManager
import com.nbp.cobblemon_smartphone.client.RotomScannerClientState
import com.nbp.cobblemon_smartphone.client.RotomTrackerClientState
import com.nbp.cobblemon_smartphone.client.StructureCompassClientState
import com.nbp.cobblemon_smartphone.client.gui.GpsCompassOverlay
import com.nbp.cobblemon_smartphone.client.gui.RotomDialogueOverlay
import com.nbp.cobblemon_smartphone.client.gui.RotomDroneOverlay
import com.nbp.cobblemon_smartphone.client.gui.RotomTrackerOverlay
import com.nbp.cobblemon_smartphone.client.gui.StructureCompassOverlay
import com.nbp.cobblemon_smartphone.client.keybind.QuickActionDispatcher
import com.nbp.cobblemon_smartphone.client.keybind.SmartphoneKeybinds
import com.nbp.cobblemon_smartphone.client.notification.NotificationCenter
import com.nbp.cobblemon_smartphone.client.notification.NotificationOverlay
import com.nbp.cobblemon_smartphone.client.render.RotomClientManager
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchHologramRenderer
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWearers
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWheel
import com.nbp.cobblemon_smartphone.client.social.CallClientTicker
import com.nbp.cobblemon_smartphone.client.social.SocialClientSession
import com.nbp.cobblemon_smartphone.client.social.SocialPhotoClient
import com.nbp.neoforge.keybind.NeoForgeSmartphoneKeybindHandler
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.fml.common.EventBusSubscriber.Bus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RenderGuiEvent
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent

@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = "cobblemon_smartphone", bus = Bus.GAME, value = [Dist.CLIENT])
object CobblemonSmartphoneNeoForgeTickHandler {
    @SubscribeEvent
    fun onClientTick(event: ClientTickEvent.Post) {
        while (SmartphoneKeybinds.OPEN_SMARTPHONE.consumeClick()) {
            NeoForgeSmartphoneKeybindHandler.handleKeybind()
        }
        while (SmartphoneKeybinds.SCANNER.consumeClick()) {
            NeoForgeSmartphoneKeybindHandler.handleScannerKeybind()
        }
        while (SmartphoneKeybinds.DISMISS_DIALOGUE.consumeClick()) {
            com.nbp.cobblemon_smartphone.client.RotomDialogueClientState.dismissLocalDialogue()
            RotomTrackerClientState.dismiss()
        }
        while (SmartphoneKeybinds.ROTOM_DRONE.consumeClick()) {
            RotomDroneClientManager.toggleFromKeybind()
        }
        SmartphoneKeybinds.QUICK_ACTION_SLOTS.forEachIndexed { index, keyMapping ->
            while (keyMapping.consumeClick()) {
                QuickActionDispatcher.trigger(index)
            }
        }
        while (SmartphoneKeybinds.NOTIFICATION_ACCEPT.consumeClick()) {
            NotificationCenter.pressAccept()
        }
        while (SmartphoneKeybinds.NOTIFICATION_DECLINE.consumeClick()) {
            NotificationCenter.pressDecline()
        }
        NeoForgeSmartphoneKeybindHandler.onClientTick(net.minecraft.client.Minecraft.getInstance())
        SmartwatchWheel.tick()
        SmartwatchWearers.tick()
        CallClientTicker.tick()
        NotificationCenter.tick()
        RotomClientManager.tick()
        RotomDroneClientManager.tick()
        SocialPhotoClient.tick()
        GpsClientState.tick()
        StructureCompassClientState.tick()
        RotomTrackerClientState.tick()
        com.nbp.cobblemon_smartphone.client.CalendarClientState.tick()
    }

    @SubscribeEvent
    fun onRenderGui(event: RenderGuiEvent.Post) {
        if (RotomDroneClientManager.isActive()) {
            RotomDroneOverlay.render(event.guiGraphics)
            NotificationOverlay.renderOnHud(event.guiGraphics)
            return
        }
        SmartwatchHologramRenderer.render(event.guiGraphics)
        GpsCompassOverlay.render(event.guiGraphics)
        StructureCompassOverlay.render(event.guiGraphics)
        SocialPhotoClient.renderCameraOverlay(event.guiGraphics)
        RotomDialogueOverlay.render(event.guiGraphics)
        RotomTrackerOverlay.render(event.guiGraphics)
        NotificationOverlay.renderOnHud(event.guiGraphics)
    }

    @SubscribeEvent
    fun onLogout(event: ClientPlayerNetworkEvent.LoggingOut) {
        SocialClientSession.clear()
        com.nbp.cobblemon_smartphone.client.CalendarClientState.clear()
        com.nbp.cobblemon_smartphone.client.NotesClientState.clear()
        com.nbp.cobblemon_smartphone.client.TmCloudClientState.clear()
        GpsClientState.reset()
        StructureCompassClientState.reset()
        RotomTrackerClientState.reset()
        RotomScannerClientState.reset()
        RotomDroneClientManager.reset()
        SmartwatchWheel.reset()
        SmartwatchWearers.reset()
        RotomClientManager.reset()
        com.nbp.cobblemon_smartphone.util.SmartphoneHelper.clearClientContext()
        com.nbp.cobblemon_smartphone.ui.datapack.DatapackScreenClientState.clear()
        com.nbp.cobblemon_smartphone.api.SmartphoneActionRegistry.clearDatapackActions()
        com.nbp.cobblemon_smartphone.CobblemonSmartphone.config =
            com.nbp.cobblemon_smartphone.config.SmartphoneConfig.load()
    }
}
