package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.FoodStats;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.MovementEnergyRules;

@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSP_SprintEnergy {

    // This single comparison feeds double-tap, sprint key and continuation. Vanilla still checks allowFlying.
    @Redirect(
        method = "onLivingUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/FoodStats;getFoodLevel()I"),
        require = 1,
        allow = 1)
    private int mitenewera$sprintFoodLevel(FoodStats food) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (!MovementEnergyRules.enabled(player)) return food.getFoodLevel();
        return PlayerStateModule.get(player)
            .hasFoodEnergy() ? 7 : 0;
    }
}
