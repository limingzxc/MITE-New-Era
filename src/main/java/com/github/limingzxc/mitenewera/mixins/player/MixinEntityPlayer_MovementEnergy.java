package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.action.MovementEnergy;

/** SURV-024. Forge rebuilds both values each update and synchronizes the server's walk attribute. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_MovementEnergy {

    @Inject(method = "onLivingUpdate", at = @At("HEAD"), require = 1, allow = 1)
    private void mitenewera$stopDepletedSprint(CallbackInfo callback) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!player.worldObj.isRemote && player.isSprinting()
            && !MovementEnergy.of(player)
                .maySprint(player.capabilities.allowFlying))
            player.setSprinting(false);
    }

    @ModifyArg(
        method = "onLivingUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ai/attributes/IAttributeInstance;setBaseValue(D)V"),
        index = 0,
        require = 1,
        allow = 1)
    private double mitenewera$walkBase(double base) {
        return base * MovementEnergy.of((EntityPlayer) (Object) this)
            .factor();
    }

    @Inject(method = "onLivingUpdate", at = @At("RETURN"), require = 1, allow = 1)
    private void mitenewera$airControl(CallbackInfo callback) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        // Include the host sprint bonus. Flight uses its own speed during moveEntityWithHeading.
        player.jumpMovementFactor *= MovementEnergy.of(player)
            .factor();
    }
}
