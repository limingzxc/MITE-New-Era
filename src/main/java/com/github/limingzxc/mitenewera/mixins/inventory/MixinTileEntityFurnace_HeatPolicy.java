package com.github.limingzxc.mitenewera.mixins.inventory;

import net.minecraft.tileentity.TileEntityFurnace;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Existing village furnaces cannot produce goods without heat or batch checks. Stored stacks remain removable. */
@Mixin(TileEntityFurnace.class)
public abstract class MixinTileEntityFurnace_HeatPolicy {

    @Inject(method = "canSmelt", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$requireHeat(CallbackInfoReturnable<Boolean> cir) {
        if (((TileEntityFurnace) (Object) this).hasWorldObj()) cir.setReturnValue(false);
    }
}
