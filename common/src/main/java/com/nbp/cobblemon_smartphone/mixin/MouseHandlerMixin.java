package com.nbp.cobblemon_smartphone.mixin;

import com.nbp.cobblemon_smartphone.client.RotomDroneClientManager;
import com.nbp.cobblemon_smartphone.client.gui.RotomTrackerOverlay;
import com.nbp.cobblemon_smartphone.client.notification.NotificationOverlay;
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWheel;
import com.nbp.cobblemon_smartphone.client.social.SocialPhotoClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes a left mouse press to the overlays before the game handles it, so they're
 * clickable while no screen is open (the HUD never receives clicks on its own). Consumes the press
 * only when an overlay handled it. Also handles Rotom Drone aerial photo capture and input blocking.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    /**
     * Gives the mouse to the smartwatch wheel. The movement is zeroed instead of cancelling the method
     * because Cobblemon also steers ridden Pokémon from here, and they must keep flying.
     */
    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void cobblemonsmartphone$aimSmartwatchWheel(double movementTime, CallbackInfo ci) {
        if (SmartwatchWheel.isOpen()) {
            SmartwatchWheel.onMouseMove(this.accumulatedDX, this.accumulatedDY);
            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;
        }
    }

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void cobblemonsmartphone$overlayClick(long window, int button, int action, int mods, CallbackInfo ci) {
        if (RotomDroneClientManager.isActive() && Minecraft.getInstance().screen == null) {
            if (button == 1 && action == 1) {
                RotomDroneClientManager.onRightClick();
            }
            if (button == 0 || button == 1 || button == 2) {
                ci.cancel();
                return;
            }
        }
        // Only presses are taken: a release must reach the game, or the button would stay stuck down
        if (SmartwatchWheel.isOpen() && Minecraft.getInstance().screen == null && action == 1 && button <= 2) {
            SmartwatchWheel.onMousePress(button);
            ci.cancel();
            return;
        }
        // GLFW_MOUSE_BUTTON_LEFT == 0, GLFW_PRESS == 1
        if (button == 0 && action == 1) {
            if (NotificationOverlay.handleClick() || RotomTrackerOverlay.INSTANCE.handleClick()) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void cobblemonsmartphone$cameraZoomScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (SmartwatchWheel.isOpen() && Minecraft.getInstance().screen == null) {
            SmartwatchWheel.onScroll(yOffset);
            ci.cancel();
            return;
        }
        if (SocialPhotoClient.INSTANCE.isCameraActive() && Minecraft.getInstance().screen == null) {
            if (SocialPhotoClient.INSTANCE.adjustCameraZoom(yOffset)) {
                ci.cancel();
            }
        }
    }
}
