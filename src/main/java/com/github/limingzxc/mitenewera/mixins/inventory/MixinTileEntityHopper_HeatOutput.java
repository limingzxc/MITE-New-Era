package com.github.limingzxc.mitenewera.mixins.inventory;

import net.minecraft.inventory.IInventory;
import net.minecraft.tileentity.IHopper;
import net.minecraft.tileentity.TileEntityHopper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.furnace.SurvivalFurnace;

@Mixin(TileEntityHopper.class)
public abstract class MixinTileEntityHopper_HeatOutput {

    @Inject(method = "func_145892_a", at = @At("HEAD"), cancellable = true, require = 1)
    private static void mitenewera$pull(IHopper destination, IInventory inventory, int slot, int side,
        CallbackInfoReturnable<Boolean> cir) {
        if (inventory instanceof SurvivalFurnace)
            cir.setReturnValue(((SurvivalFurnace) inventory).pull(destination, slot, side));
    }
}
