package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

@Mixin(EntityPlayerMP.class)
public abstract class MixinPlayerMP_Grace {

    @Shadow
    private int field_147101_bU;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void mitenewera$login(CallbackInfo ci) {
        if (ProgressionBridge.isEnabled()) field_147101_bU = 0;
    }

    @Inject(method = "clonePlayer", at = @At("RETURN"), require = 1)
    private void mitenewera$respawn(EntityPlayer source, boolean full, CallbackInfo ci) {
        if (ProgressionBridge.isEnabled() && !full) field_147101_bU = 60;
    }
}
