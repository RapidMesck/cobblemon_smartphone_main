package com.nbp.cobblemon_smartphone.mixin;

import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWheel;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {

    /** The crosshair would show through the middle of the smartwatch hologram. */
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void cobblemonsmartphone$hideCrosshairBehindHologram(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (SmartwatchWheel.isOpen()) {
            ci.cancel();
        }
    }
}
