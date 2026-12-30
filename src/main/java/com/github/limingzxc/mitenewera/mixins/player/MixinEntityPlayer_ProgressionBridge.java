package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.core.LaunchMode;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/** B01-02. Authoritative XP and level projection in ordinary worlds. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_ProgressionBridge {

    @Inject(method = "getExperiencePoints", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$deathExperience(EntityPlayer attacker, CallbackInfoReturnable<Integer> cir) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (LaunchMode.survival() && ProgressionBridge.isEnabled() && !player.worldObj.isRemote) cir.setReturnValue(
            ProgressionRules.deathAward(
                PlayerStateModule.getOrCreate(player)
                    .getRawXp(),
                player.worldObj.getGameRules()
                    .getGameRuleBooleanValue("keepInventory")));
    }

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
            MiteNewEra.LOG.warn("Progression bridge rejected an independent level write: {}", levels);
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
