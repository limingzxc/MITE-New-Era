package com.github.limingzxc.mitenewera.mixins.entity;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityMob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.combat.CombatRules;
import com.github.limingzxc.mitenewera.world.time.WorldClock;

@Mixin(EntityMob.class)
public abstract class MixinMob_BloodMoon {

    @Redirect(
        method = "attackEntityAsMob",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/ai/attributes/IAttributeInstance;getAttributeValue()D"),
        require = 1,
        allow = 1)
    private double mitenewera$frenzy(IAttributeInstance attribute) {
        EntityMob mob = (EntityMob) (Object) this;
        if (attribute != mob.getEntityAttribute(SharedMonsterAttributes.attackDamage) || mob.worldObj.isRemote)
            return attribute.getAttributeValue();
        return CombatRules.monster(
            (float) attribute.getAttributeValue(),
            (float) attribute.getBaseValue(),
            0,
            WorldClock.read(mob.worldObj)
                .isBloodMoon(true));
    }
}
