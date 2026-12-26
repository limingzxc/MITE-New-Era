package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.progression.DeathExperienceBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** Vanilla has already checked tick 20, logical side, player/recent hit and child eligibility. */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase_DeathExperience {

    @Redirect(
        method = "onDeathUpdate",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/GameRules;getGameRuleBooleanValue(Ljava/lang/String;)Z"),
        require = 1,
        allow = 1)
    private boolean mitenewera$replacePlayerDrop(GameRules rules, String key) {
        boolean enabled = rules.getGameRuleBooleanValue(key);
        if (!((Object) this instanceof EntityPlayerMP) || !ProgressionBridge.isEnabled() || !"doMobLoot".equals(key)) {
            return enabled;
        }
        DeathExperienceBridge
            .drop((EntityPlayerMP) (Object) this, enabled, rules.getGameRuleBooleanValue("keepInventory"));
        // Suppress only the host XP loop. Entity removal and particles still execute.
        return false;
    }
}
