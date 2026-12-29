package com.github.limingzxc.mitenewera.mixins.world;

import net.minecraft.world.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.world.OrdinaryPreset;

@Mixin(GameRules.class)
public abstract class MixinGameRules_Ordinary {

    @Inject(method = "getGameRuleBooleanValue", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$ordinary(String name, CallbackInfoReturnable<Boolean> cir) {
        if (HostRuleTestRunner.testingAlternateRules()) return;
        Boolean effective = OrdinaryPreset.forcedRule(name);
        if (effective != null) cir.setReturnValue(effective);
    }
}
