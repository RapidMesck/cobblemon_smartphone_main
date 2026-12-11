package com.nbp.cobblemon_smartphone.mixin;

import com.nbp.cobblemon_smartphone.client.social.SocialPhotoClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies smooth optical zoom to the camera FOV while the Social camera viewfinder is active.
 */
@Mixin(GameRenderer.class)
public class GameRendererMixin {

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void cobblemonsmartphone$applySocialCameraZoom(
            Camera activeRenderInfo,
            float partialTicks,
            boolean useFovSetting,
            CallbackInfoReturnable<Double> cir
    ) {
        if (!SocialPhotoClient.INSTANCE.isCameraActive()) return;
        float zoom = SocialPhotoClient.INSTANCE.getCameraZoom();
        if (zoom > 1.001f) {
            double baseFov = cir.getReturnValueD();
            cir.setReturnValue(Math.max(10.0, baseFov / zoom));
        }
    }
}
