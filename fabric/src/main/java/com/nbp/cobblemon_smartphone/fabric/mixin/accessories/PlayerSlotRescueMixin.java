package com.nbp.cobblemon_smartphone.fabric.mixin.accessories;

import com.nbp.cobblemon_smartphone.compat.accessories.DuplicatedSlotRescue;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs before Fabric API reads the attachments, which is where Accessories keeps its slots. */
@Mixin(Entity.class)
public class PlayerSlotRescueMixin {
    @Inject(method = "load", at = @At("HEAD"))
    private void cobblemonsmartphone$rescueDuplicatedSlots(CompoundTag playerData, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            DuplicatedSlotRescue.rescue(player, playerData);
        }
    }
}
