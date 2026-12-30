package com.github.limingzxc.mitenewera.mixins.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemSoup;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.food.FoodUseBridge;

@Mixin(ItemSoup.class)
public abstract class MixinItemSoup_ReturnBowl {

    @Inject(method = "onEaten", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$finishSoup(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this != Items.mushroom_stew || !FoodUseBridge.handles(Items.mushroom_stew, player)) return;
        cir.setReturnValue(
            world == player.worldObj && stack != null && stack.getItem() == Items.mushroom_stew
                ? FoodUseBridge.finish(player, stack)
                : stack);
    }
}
