package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.inventory.Container;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.crafting.TimedCrafting;

@Mixin(Container.class)
public abstract class MixinContainer_CraftProperties {

    @Inject(method = "updateProgressBar", at = @At("HEAD"), require = 1)
    private void mitenewera$view(int key, int value, CallbackInfo ci) {
        TimedCrafting owner = TimedCrafting.of((Container) (Object) this);
        if (owner != null) owner.acceptProperty(key, value);
    }
}
