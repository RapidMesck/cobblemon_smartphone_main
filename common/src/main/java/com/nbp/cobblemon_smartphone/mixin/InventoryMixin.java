package com.nbp.cobblemon_smartphone.mixin;

import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWheel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class InventoryMixin {

    @Shadow @Final public Player player;

    /**
     * Turns the page of the smartwatch wheel instead of changing the hotbar slot. The mouse wheel doesn't get
     * here (see MouseHandlerMixin), but the previous and next slot buttons of a controller do.
     */
    @Inject(method = "swapPaint", at = @At("HEAD"), cancellable = true)
    private void cobblemonsmartphone$turnSmartwatchPage(double direction, CallbackInfo ci) {
        if (SmartwatchWheel.isOpen() && this.player == Minecraft.getInstance().player) {
            SmartwatchWheel.onScroll(direction);
            ci.cancel();
        }
    }
}
