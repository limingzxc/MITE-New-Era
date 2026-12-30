package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.FoodStats;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.core.LaunchMode;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.MovementEnergy;
import com.github.limingzxc.mitenewera.player.action.MovementEnergyRules;

/** SURV-024. Both sprint starts and continued sprinting use this one local food comparison. */
@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSP_SprintEnergy {

    // Only the local projection is provisional. Its first accepted snapshot replaces both stores.
    @Inject(method = "<init>", at = @At("RETURN"), require = 1, allow = 1)
    private void mitenewera$awaitEnergySnapshot(CallbackInfo callback) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (LaunchMode.survival()) return;
        if (MovementEnergy.of(player) == MovementEnergy.AVAILABLE) {
            PlayerState state = PlayerStateModule.get(player);
            state.setFoodState(
                0,
                0,
                state.getHunger(),
                state.getNutritionOnlyHunger(),
                state.getHealProgress(),
                state.getStarveProgress());
        }
    }

    @Redirect(
        method = "onLivingUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/FoodStats;getFoodLevel()I"),
        require = 1,
        allow = 1)
    private int mitenewera$sprintFood(FoodStats food) {
        if (LaunchMode.survival()) {
            EntityPlayerSP local = (EntityPlayerSP) (Object) this;
            if (!MovementEnergyRules.enabled(local)) return food.getFoodLevel();
            return PlayerStateModule.get(local)
                .hasFoodEnergy() ? 7 : 0;
        }
        MovementEnergy energy = MovementEnergy.of((EntityPlayerSP) (Object) this);
        if (energy == MovementEnergy.VANILLA) return food.getFoodLevel();
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        // Forge compares this single read with > 6, then checks allowFlying and its other sprint conditions.
        return energy.maySprint(player.capabilities.allowFlying) ? 7 : 0;
    }
}
