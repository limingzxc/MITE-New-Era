package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.PlayerCapabilities;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.MovementEnergyRules;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_EmptyFoodMovement {

    // Vanilla sends this watched base attribute to the client. Never scale the received value again.
    @Redirect(
        method = "onLivingUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerCapabilities;getWalkSpeed()F"),
        require = 1,
        allow = 1)
    private float mitenewera$walkSpeed(PlayerCapabilities capabilities) {
        float speed = capabilities.getWalkSpeed();
        if (!FoodStatsBridge.isEnabled()) return speed;
        return MovementEnergyRules.adjustSpeed(
            speed,
            PlayerStateModule.get(mitenewera$player())
                .hasFoodEnergy());
    }

    // Vanilla has now rebuilt the factor from speedInAir, including any sprint bonus.
    @Inject(method = "onLivingUpdate", at = @At("RETURN"), require = 1)
    private void mitenewera$airControl(CallbackInfo callback) {
        EntityPlayer player = mitenewera$player();
        if (MovementEnergyRules.enabled(player)) {
            player.jumpMovementFactor = MovementEnergyRules.adjustSpeed(
                player.jumpMovementFactor,
                PlayerStateModule.get(player)
                    .hasFoodEnergy());
        }
    }

    @Inject(method = "onLivingUpdate", at = @At("HEAD"), require = 1)
    private void mitenewera$stopEmptySprint(CallbackInfo callback) {
        EntityPlayer player = mitenewera$player();
        if (player.isSprinting() && !MovementEnergyRules.maySprint(player)) player.setSprinting(false);
    }

    @Unique
    private EntityPlayer mitenewera$player() {
        return (EntityPlayer) (Object) this;
    }
}
