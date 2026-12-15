package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.food.FoodUseBridge;

@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_OrdinaryUse implements FoodUseBridge.Access {

    // The public getters for these two fields are client-only in 1.7.10.
    @Shadow
    private ItemStack itemInUse;
    @Shadow
    private int itemInUseCount;
    @Unique
    private FoodUseBridge mitenewera$activeMeal;

    @Override
    public FoodUseBridge mitenewera$meal() {
        return mitenewera$activeMeal;
    }

    @Override
    public void mitenewera$meal(FoodUseBridge meal) {
        mitenewera$activeMeal = meal;
    }

    @Override
    public boolean mitenewera$using(ItemStack stack, int remaining) {
        return itemInUse == stack && itemInUseCount == remaining;
    }

    @Inject(method = "onUpdate", at = @At("HEAD"), require = 1)
    private void mitenewera$advanceMeal(CallbackInfo callback) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (mitenewera$activeMeal != null) {
            if (!mitenewera$activeMeal.advance(player)) player.clearItemInUse();
        } else if (itemInUse != null && player.worldObj.isRemote
            && FoodUseBridge.handles(itemInUse.getItem(), player)
            && (itemInUseCount <= 0 || FoodUseBridge.blockedByBody(player))) {
                // A refused request has no server finish echo. Do not leave prediction stuck indefinitely.
                player.clearItemInUse();
            }
    }

    @Inject(method = "onItemUseFinish", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$checkFinalUseTick(CallbackInfo callback) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (mitenewera$activeMeal != null && !mitenewera$activeMeal.ready(player)) {
            player.clearItemInUse();
            callback.cancel();
        }
    }

    @Inject(method = "setItemInUse", at = @At("RETURN"), require = 1)
    private void mitenewera$discardReplacedMeal(ItemStack stack, int duration, CallbackInfo callback) {
        if (mitenewera$activeMeal != null && !mitenewera$activeMeal.uses(itemInUse)) {
            mitenewera$cancelMeal();
        }
    }

    @Inject(method = { "clearItemInUse", "setDead", "readEntityFromNBT" }, at = @At("HEAD"), require = 3)
    private void mitenewera$discardMeal(CallbackInfo callback) {
        mitenewera$cancelMeal();
    }

    @Unique
    private void mitenewera$cancelMeal() {
        if (mitenewera$activeMeal != null) {
            mitenewera$activeMeal.interrupt();
            mitenewera$activeMeal = null;
        }
    }
}
