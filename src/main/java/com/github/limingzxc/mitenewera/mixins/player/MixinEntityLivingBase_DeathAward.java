package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.github.limingzxc.mitenewera.player.progression.DeathAwards;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** Keep the vanilla tick-20 and loot gates, tagging only the orbs actually produced by a player death. */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase_DeathAward {

    @ModifyArg(
        method = "onDeathUpdate",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;spawnEntityInWorld(Lnet/minecraft/entity/Entity;)Z"),
        index = 0,
        require = 1)
    private Entity mitenewera$owner(Entity award) {
        if ((Object) this instanceof EntityPlayer && award instanceof EntityXPOrb && ProgressionBridge.isEnabled())
            DeathAwards.bind((EntityXPOrb) award, (EntityPlayer) (Object) this);
        return award;
    }
}
