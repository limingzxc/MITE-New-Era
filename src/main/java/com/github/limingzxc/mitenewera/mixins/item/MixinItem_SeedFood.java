package com.github.limingzxc.mitenewera.mixins.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.food.FoodUseBridge;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules;

/** ItemSeeds still handles planting first. Only an air use starts the meal. */
@Mixin(Item.class)
public abstract class MixinItem_SeedFood {

    @Inject(method = "onItemRightClick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$seedStart(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this != Items.wheat_seeds || !FoodUseBridge.handles(Items.wheat_seeds, player)) return;
        if (world == player.worldObj && stack != null && stack.getItem() == Items.wheat_seeds)
            FoodUseBridge.start(player, stack);
        cir.setReturnValue(stack);
    }

    @Inject(method = "onEaten", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$seedFinish(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this == Items.wheat_seeds && world == player.worldObj
            && stack != null
            && stack.getItem() == Items.wheat_seeds
            && FoodUseBridge.handles(Items.wheat_seeds, player))
            cir.setReturnValue(FoodUseBridge.finish(player, stack));
    }

    @Inject(method = "getMaxItemUseDuration", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$seedDuration(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if ((Object) this == Items.wheat_seeds) cir.setReturnValue(FoodUseRules.ORDINARY_FOOD_USE_TICKS);
    }

    @Inject(method = "getItemUseAction", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$seedAction(ItemStack stack, CallbackInfoReturnable<EnumAction> cir) {
        if ((Object) this == Items.wheat_seeds) cir.setReturnValue(EnumAction.eat);
    }
}
