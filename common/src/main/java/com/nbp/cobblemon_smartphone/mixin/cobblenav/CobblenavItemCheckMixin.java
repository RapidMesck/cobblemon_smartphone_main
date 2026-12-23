package com.nbp.cobblemon_smartphone.mixin.cobblenav;

import com.nbp.cobblemon_smartphone.network.handler.OpenCobblenavFishingnavHandler;
import com.nbp.cobblemon_smartphone.network.handler.OpenCobblenavPokenavHandler;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Since 2.5.0, CobbleNav only sends the contents of the PokéNav and FishingNav screens to players who carry the
 * item. A smartphone with the app installed counts as the item. Older versions don't have these methods.
 */
@Pseudo
@Mixin(targets = "com.metacontent.cobblenav.utils.extensions.PlayerDataExtensionsKt", remap = false)
public abstract class CobblenavItemCheckMixin {

    @Inject(method = "hasPokenav", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void cobblemonsmartphone$acceptPokenavApp(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (OpenCobblenavPokenavHandler.INSTANCE.hasApp(player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hasFishingnav", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void cobblemonsmartphone$acceptFishingnavApp(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (OpenCobblenavFishingnavHandler.INSTANCE.hasApp(player)) {
            cir.setReturnValue(true);
        }
    }
}
