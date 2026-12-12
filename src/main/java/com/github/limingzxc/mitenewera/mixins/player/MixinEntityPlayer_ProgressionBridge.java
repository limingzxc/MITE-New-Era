package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** B01-02 opt-in entry point; inactive in ordinary worlds until explicitly enabled. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_ProgressionBridge {

    @Inject(method = "addExperience", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$changeRawExperience(int delta, CallbackInfo callback) {
        if (!ProgressionBridge.isEnabled()) return;
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!player.worldObj.isRemote) ProgressionBridge.changeExperience(player, delta);
        callback.cancel();
    }

    @Inject(method = "addExperienceLevel", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$rejectIndependentLevelWrite(int levels, CallbackInfo callback) {
        if (!ProgressionBridge.isEnabled()) return;
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!player.worldObj.isRemote && levels != 0) {
            MiteNewEra.LOG.warn("Experimental progression bridge rejected an independent level write: {}", levels);
        }
        callback.cancel();
    }

    @Inject(method = "readEntityFromNBT", at = @At("RETURN"), require = 1)
    private void mitenewera$restoreExperienceProjection(NBTTagCompound tag, CallbackInfo callback) {
        if (!ProgressionBridge.isEnabled()) return;
        EntityPlayer player = (EntityPlayer) (Object) this;
        ProgressionBridge.projectVanillaFields(player, PlayerStateModule.getOrCreate(player));
    }
}
