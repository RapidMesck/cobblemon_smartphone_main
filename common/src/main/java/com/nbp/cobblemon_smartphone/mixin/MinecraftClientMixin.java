package com.nbp.cobblemon_smartphone.mixin;

import com.nbp.cobblemon_smartphone.client.RotomDroneClientManager;
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWheel;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents attacking, mining, using items/blocks, or pick-blocking while piloting the Rotom Drone.
 * Also gives the attack and use actions to the smartwatch wheel while it is open.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftClientMixin {

    @Shadow @Final public Options options;

    /**
     * MouseHandlerMixin already takes the mouse buttons. This is for the other devices: controller triggers,
     * or a key the player set for these actions.
     */
    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void cobblemonsmartphone$pressOnSmartwatchWheel(CallbackInfo ci) {
        cobblemonsmartphone$pressOnSmartwatchWheel(this.options.keyAttack, 0);
        cobblemonsmartphone$pressOnSmartwatchWheel(this.options.keyUse, 1);
    }

    @Unique
    private static void cobblemonsmartphone$pressOnSmartwatchWheel(KeyMapping key, int button) {
        if (!SmartwatchWheel.isOpen()) return;
        while (key.consumeClick()) {
            // Released here, or the game would attack or use an item as soon as the wheel closes
            key.setDown(false);
            SmartwatchWheel.onMousePress(button);
        }
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void cobblemonsmartphone$blockAttackInDrone(CallbackInfoReturnable<Boolean> cir) {
        if (RotomDroneClientManager.isActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void cobblemonsmartphone$blockContinueAttackInDrone(boolean leftClick, CallbackInfo ci) {
        if (RotomDroneClientManager.isActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void cobblemonsmartphone$blockUseItemInDrone(CallbackInfo ci) {
        if (RotomDroneClientManager.isActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    private void cobblemonsmartphone$blockPickBlockInDrone(CallbackInfo ci) {
        if (RotomDroneClientManager.isActive()) {
            ci.cancel();
        }
    }
}
