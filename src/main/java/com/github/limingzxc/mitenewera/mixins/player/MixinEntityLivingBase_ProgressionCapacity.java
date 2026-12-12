package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** R196 players read their level capacity directly; other living entities retain vanilla attributes. */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase_ProgressionCapacity {

    @Inject(method = "getMaxHealth", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$readPlayerCapacity(CallbackInfoReturnable<Float> callback) {
        if (ProgressionBridge.isEnabled() && (Object) this instanceof EntityPlayer) {
            callback.setReturnValue((float) ProgressionBridge.capacity((EntityPlayer) (Object) this));
        }
    }
}
