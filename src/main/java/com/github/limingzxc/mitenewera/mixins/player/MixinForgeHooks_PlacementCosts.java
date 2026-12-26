package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.action.PlacementCostBridge;

/** B06-05. Charge only the final Forge placement result and reject exhausted positive-hardness placement. */
@Mixin(value = ForgeHooks.class, remap = false)
public abstract class MixinForgeHooks_PlacementCosts {

    @Inject(method = "onPlaceItemIntoWorld", at = @At("HEAD"), remap = false, cancellable = true, require = 1)
    private static void mitenewera$rejectExhaustedPlacement(ItemStack stack, EntityPlayer player, World world, int x,
        int y, int z, int side, float hitX, float hitY, float hitZ, CallbackInfoReturnable<Boolean> callback) {
        if (!PlacementCostBridge.allowsPlacement(player, stack, world, x, y, z)) callback.setReturnValue(false);
    }

    @Inject(method = "onPlaceItemIntoWorld", at = @At("RETURN"), remap = false, require = 1)
    private static void mitenewera$chargeFinalPlacement(ItemStack stack, EntityPlayer player, World world, int x, int y,
        int z, int side, float hitX, float hitY, float hitZ, CallbackInfoReturnable<Boolean> callback) {
        if (Boolean.TRUE.equals(callback.getReturnValue())) {
            PlacementCostBridge.chargeSuccessfulPlacement(player, stack, world, x, y, z);
        }
    }
}
