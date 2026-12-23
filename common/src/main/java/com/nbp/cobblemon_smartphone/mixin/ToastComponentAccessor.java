package com.nbp.cobblemon_smartphone.mixin;

import net.minecraft.client.gui.components.toasts.ToastComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.BitSet;

/** Lets the notifications know how much of the corner the game's own toasts are using. */
@Mixin(ToastComponent.class)
public interface ToastComponentAccessor {
    @Accessor("occupiedSlots")
    BitSet cobblemonsmartphone$getOccupiedSlots();
}
