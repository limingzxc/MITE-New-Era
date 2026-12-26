package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemSoup;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.food.RepresentativeFoodUse;

/** B04-07. ItemSoup would otherwise return a bowl even when the superclass declined to consume the stew. */
@Mixin(ItemSoup.class)
public abstract class MixinItemSoup_RepresentativeUse {

    @Inject(method = "onEaten", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$finishStew(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> callback) {
        if (!RepresentativeFoodUse.handles((ItemSoup) (Object) this)) return;
        callback.setReturnValue(RepresentativeFoodUse.finish(player, stack));
    }
}
