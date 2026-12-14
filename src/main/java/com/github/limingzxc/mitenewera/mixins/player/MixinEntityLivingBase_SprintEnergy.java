package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.github.limingzxc.mitenewera.player.action.MovementEnergyRules;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase_SprintEnergy {

    // Includes the server's C0B start request. Running vanilla with false also removes an existing speed bonus.
    @ModifyVariable(method = "setSprinting", at = @At("HEAD"), argsOnly = true, require = 1)
    private boolean mitenewera$gateSprint(boolean requested) {
        if (!requested || !((Object) this instanceof EntityPlayer)) return requested;
        return MovementEnergyRules.maySprint((EntityPlayer) (Object) this);
    }
}
