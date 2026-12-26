package com.github.limingzxc.mitenewera.mixins.inventory;

import net.minecraft.tileentity.IHopper;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.production.kiln.CopperKilnTile;

/** Keep the kiln out of general inventory discovery and intercept only the native hopper's pull. */
@Mixin(TileEntityHopper.class)
public abstract class MixinTileEntityHopper_KilnOutput {

    @Inject(method = "func_145891_a", at = @At("HEAD"), cancellable = true, require = 1)
    private static void mitenewera$pullKilnOutput(IHopper destination, CallbackInfoReturnable<Boolean> callback) {
        if (destination.getClass() != TileEntityHopper.class) return;
        TileEntityHopper hopper = (TileEntityHopper) destination;
        World world = hopper.getWorldObj();
        if (world == null || world.isRemote) return;
        TileEntity source = world.getTileEntity(hopper.xCoord, hopper.yCoord + 1, hopper.zCoord);
        if (source instanceof CopperKilnTile) callback.setReturnValue(((CopperKilnTile) source).pullInto(hopper));
    }
}
