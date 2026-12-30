package com.github.limingzxc.mitenewera.mixins.entity;

import net.minecraft.entity.passive.EntitySheep;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.livestock.SheepHunt;

@Mixin(EntitySheep.class)
public abstract class MixinEntitySheep_Hunt {

    @Inject(method = "onLivingUpdate", at = @At("RETURN"), require = 1)
    private void mitenewera$wellness(CallbackInfo ci) {
        SheepHunt.tick((EntitySheep) (Object) this);
    }

    // Host already filtered child, game rule and canceled death. Preserve host capture and LivingDropsEvent.
    @Inject(method = "dropFewItems", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$ordinaryDrops(boolean recentlyHit, int looting, CallbackInfo ci) {
        EntitySheep sheep = (EntitySheep) (Object) this;
        if (sheep.getClass() != EntitySheep.class || sheep.worldObj.isRemote) return;
        ci.cancel();
        SheepHunt.drops(sheep);
    }
}
