package com.nbp.cobblemon_smartphone.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nbp.cobblemon_smartphone.client.RotomDroneClientManager;
import com.nbp.cobblemon_smartphone.client.scanner.ScannerManager;
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchArmRenderer;
import com.nbp.cobblemon_smartphone.client.smartwatch.SmartwatchWheel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class MixinItemInHandRenderer {

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void onRenderHandsWithItems(float partialTicks, PoseStack poseStack,
                                         MultiBufferSource.BufferSource bufferSource,
                                         LocalPlayer player, int packedLight, CallbackInfo ci) {
        if (ScannerManager.INSTANCE.isActive() || RotomDroneClientManager.isActive()) {
            ci.cancel();
            return;
        }
        SmartwatchArmRenderer.render(poseStack, bufferSource, player, packedLight);
    }

    /**
     * Lowers the off hand while the smartwatch arm takes its place, as when switching items.
     * A map in the main hand is held with both arms, so it goes down too.
     */
    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float cobblemonsmartphone$lowerHandForSmartwatch(float equippedProgress, AbstractClientPlayer player,
                                                             float partialTicks, float pitch, InteractionHand hand,
                                                             float swingProgress, ItemStack stack) {
        boolean usesWatchArm = hand == InteractionHand.OFF_HAND || stack.is(Items.FILLED_MAP);
        return usesWatchArm ? Math.max(equippedProgress, SmartwatchWheel.armProgress()) : equippedProgress;
    }
}
