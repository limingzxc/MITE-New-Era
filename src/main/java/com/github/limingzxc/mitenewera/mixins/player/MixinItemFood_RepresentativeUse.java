package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.food.RepresentativeFoodUse;

/** B04-02 must intercept before the vanilla stack decrement and FoodStats reward. */
@Mixin(ItemFood.class)
public abstract class MixinItemFood_RepresentativeUse {

    @Inject(method = "onItemRightClick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$beginFood(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> callback) {
        if (!RepresentativeFoodUse.handles((ItemFood) (Object) this)) return;
        RepresentativeFoodUse.begin(player, stack);
        callback.setReturnValue(stack);
    }

    @Inject(method = "onEaten", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$finishFood(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> callback) {
        if (!RepresentativeFoodUse.handles((ItemFood) (Object) this)) return;
        callback.setReturnValue(RepresentativeFoodUse.finish(player, stack));
    }
}
