package com.github.limingzxc.mitenewera.mixins.player;

import java.util.Collections;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayer.EnumStatus;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.world.time.SleepBridge;
import com.github.limingzxc.mitenewera.world.time.SleepRules.Denial;

@Mixin(EntityPlayer.class)
public abstract class MixinPlayer_Rest {

    @Shadow
    private int sleepTimer;

    @Inject(
        method = "sleepInBedAt",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;isDaytime()Z"),
        cancellable = true,
        require = 1)
    private void mitenewera$admitBed(int x, int y, int z, CallbackInfoReturnable<EnumStatus> cir) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!SleepBridge.enabled(player.worldObj)) return;
        if (!player.worldObj.getBlock(x, y, z)
            .isBed(player.worldObj, x, y, z, player)) {
            cir.setReturnValue(EnumStatus.OTHER_PROBLEM);
            return;
        }
        Denial denial = SleepBridge.admission(player, x, y, z);
        if (denial != Denial.NONE) {
            SleepBridge.hint(player, denial);
            cir.setReturnValue(EnumStatus.OTHER_PROBLEM);
        }
    }

    @Redirect(
        method = "sleepInBedAt",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;isDaytime()Z"),
        require = 1)
    private boolean mitenewera$allowRest(World world) {
        return !SleepBridge.enabled(world) && world.isDaytime();
    }

    // Hostile reachability has already been checked before nutrition and clearance.
    @Redirect(
        method = "sleepInBedAt",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;"),
        require = 1)
    private List<?> mitenewera$nearby(World world, Class<?> type, AxisAlignedBB bounds) {
        return SleepBridge.enabled(world) ? Collections.emptyList() : world.getEntitiesWithinAABB(type, bounds);
    }

    @Inject(method = "sleepInBedAt", at = @At("RETURN"), require = 1)
    private void mitenewera$spawn(int x, int y, int z, CallbackInfoReturnable<EnumStatus> cir) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (cir.getReturnValue() == EnumStatus.OK && SleepBridge.enabled(player.worldObj) && player.isPlayerSleeping())
            player.setSpawnChunk(player.playerLocation, false);
    }

    @Redirect(
        method = "onUpdate",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;isDaytime()Z"),
        require = 1)
    private boolean mitenewera$nightWindow(World world) {
        if (!SleepBridge.enabled(world)) return world.isDaytime();
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!SleepBridge.maySleep(world)) sleepTimer = 0;
        return SleepBridge.mustWake(player);
    }
}
