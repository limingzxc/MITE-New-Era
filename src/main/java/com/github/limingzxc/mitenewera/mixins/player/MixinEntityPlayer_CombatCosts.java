package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.action.ActionCostRules;
import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;

/** SURV-021. Keep Forge cancellation, attack effects and target processing intact. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_CombatCosts {

    @Redirect(
        method = "attackTargetEntityWithCurrentItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"),
        require = 1,
        allow = 1)
    private boolean mitenewera$chargeRejectedHit(Entity target, DamageSource source, float amount) {
        boolean accepted = target.attackEntityFrom(source, amount);
        // Only a successful hit reaches vanilla's exhaustion call. Neither branch runs on a cancelled swing.
        if (!accepted)
            MovementCostBridge.chargeHunger((EntityPlayer) (Object) this, ActionCostRules.meleeCost(true, 0));
        return accepted;
    }

    @Redirect(
        method = "attackTargetEntityWithCurrentItem",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"),
        require = 1,
        allow = 1)
    private void mitenewera$chargeAcceptedHit(EntityPlayer player, float exhaustion) {
        if (MovementCostBridge.replacesVanilla(player)) {
            // The current equipment set has no registered Endurance enchantment.
            MovementCostBridge.chargeHunger(player, ActionCostRules.meleeCost(true, 0));
        } else player.addExhaustion(exhaustion);
    }

    @Redirect(
        method = "damageEntity",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"),
        require = 1,
        allow = 1)
    private void mitenewera$chargeHealthLoss(EntityPlayer player, float sourceCost) {
        if (MovementCostBridge.replacesVanilla(player)) {
            MovementCostBridge.chargeHunger(player, ActionCostRules.receivedDamageCost(sourceCost));
        } else player.addExhaustion(sourceCost);
    }
}
