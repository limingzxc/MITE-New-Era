package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.stats.StatBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;

/** B06-02 uses the single branch selected by Forge for this movement sample. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_MovementCosts {

    @Redirect(
        method = "addMovementStat",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/player/EntityPlayer;addStat(Lnet/minecraft/stats/StatBase;I)V"),
        require = 5,
        allow = 5)
    private void mitenewera$recordMovement(EntityPlayer player, StatBase stat, int centimetres, double dx, double dy,
        double dz) {
        player.addStat(stat, centimetres);
        MovementCostBridge.charge(player, stat, dx, dy, dz);
    }

    // Only the dive, swim, sprint and walk branches add vanilla exhaustion. Climbing only emits a statistic.
    @Redirect(
        method = "addMovementStat",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"),
        require = 4,
        allow = 4)
    private void mitenewera$preserveVanillaMovementWhenInactive(EntityPlayer player, float amount) {
        if (!MovementCostBridge.replacesVanilla(player)) player.addExhaustion(amount);
    }
}
