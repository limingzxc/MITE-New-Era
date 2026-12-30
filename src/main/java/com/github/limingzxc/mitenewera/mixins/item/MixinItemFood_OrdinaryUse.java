package com.github.limingzxc.mitenewera.mixins.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.food.FoodUseBridge;

/** The Forge Finish event fires after onEaten, too late to prevent vanilla consumption and food gains. */
@Mixin(ItemFood.class)
public abstract class MixinItemFood_OrdinaryUse {

    @Inject(method = "onItemRightClick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$beginMeal(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> callback) {
        Item item = (Item) (Object) this;
        if (!FoodUseBridge.handles(item, player)) return;
        if (world == player.worldObj && stack != null && stack.getItem() == item) FoodUseBridge.start(player, stack);
        callback.setReturnValue(stack);
    }

    @Inject(method = "onEaten", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$finishMeal(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> callback) {
        Item item = (Item) (Object) this;
        if (!FoodUseBridge.handles(item, player)) return;
        if (world == player.worldObj && stack != null && stack.getItem() == item)
            stack = FoodUseBridge.finish(player, stack);
        // Also suppress direct, early and repeated vanilla callbacks, including the client status echo.
        callback.setReturnValue(stack);
    }
}
