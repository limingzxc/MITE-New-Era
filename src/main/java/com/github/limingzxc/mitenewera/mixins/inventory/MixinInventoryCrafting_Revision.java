package com.github.limingzxc.mitenewera.mixins.inventory;

import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.crafting.TimedCrafting;

@Mixin(InventoryCrafting.class)
public abstract class MixinInventoryCrafting_Revision {

    @Shadow
    private Container eventHandler;

    @Inject(method = "setInventorySlotContents", at = @At("RETURN"), require = 1)
    private void mitenewera$write(int slot, ItemStack value, CallbackInfo ci) {
        TimedCrafting observer = TimedCrafting.of(eventHandler);
        if (observer != null) observer.mutated();
    }

    @Inject(method = "decrStackSize", at = @At("RETURN"), require = 1)
    private void mitenewera$consume(int slot, int amount, CallbackInfoReturnable<ItemStack> cir) {
        TimedCrafting observer = TimedCrafting.of(eventHandler);
        if (observer != null && cir.getReturnValue() != null) observer.mutated();
    }
}
