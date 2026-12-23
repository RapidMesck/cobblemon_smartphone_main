package com.nbp.cobblemon_smartphone.mixin;

import com.nbp.cobblemon_smartphone.client.gui.GpsCompassOverlay;
import com.nbp.cobblemon_smartphone.client.gui.RotomTrackerOverlay;
import com.nbp.cobblemon_smartphone.client.gui.StructureCompassOverlay;
import com.nbp.cobblemon_smartphone.client.notification.NotificationOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the phone's notifications and the GPS/structure/Rotom trackers on top of every screen, so an invite,
 * a call or an active track stays visible while the player is in chat, an inventory, or the
 * smartphone UI. The HUD render hooks only fire in-world (no screen), so this covers the
 * screen-open case. All renders are no-ops when idle.
 */
@Mixin(Screen.class)
public class ScreenRenderMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void cobblemonsmartphone$renderOverlays(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        GpsCompassOverlay.INSTANCE.render(guiGraphics);
        StructureCompassOverlay.INSTANCE.render(guiGraphics);
        RotomTrackerOverlay.INSTANCE.render(guiGraphics);
    }

    /** Called by the game itself, so it also works on screens that don't call the render method above. */
    @Inject(method = "renderWithTooltip", at = @At("TAIL"))
    private void cobblemonsmartphone$renderNotifications(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        NotificationOverlay.renderOnScreen(guiGraphics);
    }
}
