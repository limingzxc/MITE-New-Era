package com.github.limingzxc.mitenewera.mixins.entity;

import java.util.Random;

import net.minecraft.entity.passive.EntityCow;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.livestock.CowHideDrops;

@Mixin(EntityCow.class)
public abstract class MixinEntityCow_Hide {

    // Only the leather bonus. Keep the first nextInt(3), both beef draws and Forge capture intact.
    @Redirect(
        method = "dropFewItems(ZI)V",
        at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 1, remap = false),
        require = 1,
        allow = 1)
    private int mitenewera$hideAddend(Random random, int bound) {
        EntityCow cow = (EntityCow) (Object) this;
        return CowHideDrops.addend(cow.getClass() == EntityCow.class && !cow.worldObj.isRemote, random, bound);
    }
}
