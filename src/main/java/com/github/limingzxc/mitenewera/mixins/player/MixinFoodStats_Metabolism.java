package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.FoodStats;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

/** B07 server FoodStats adapter; registration remains an explicit mixin inventory decision. */
@Mixin(FoodStats.class)
public abstract class MixinFoodStats_Metabolism implements FoodStatsBridge.Access {

    @Shadow
    private int foodLevel;
    @Shadow
    private float foodSaturationLevel;
    @Shadow
    private int foodTimer;

    @Inject(method = "onUpdate", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$runServerMetabolism(EntityPlayer player, CallbackInfo callback) {
        if (!FoodStatsBridge.isEnabled() || player.worldObj.isRemote) return;
        FoodStatsBridge.update(player, this);
        callback.cancel();
    }

    @Override
    public int mitenewera$getFoodLevel() {
        return foodLevel;
    }

    @Override
    public void mitenewera$setFoodLevel(int value) {
        foodLevel = value;
    }

    @Override
    public float mitenewera$getSaturationLevel() {
        return foodSaturationLevel;
    }

    @Override
    public void mitenewera$setSaturationLevel(float value) {
        foodSaturationLevel = value;
    }

    @Override
    public void mitenewera$setFoodTimer(int value) {
        foodTimer = value;
    }
}
