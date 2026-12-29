package com.github.limingzxc.mitenewera.mixins.world;

import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.structure.MapGenVillage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.world.OrdinaryPreset;
import com.github.limingzxc.mitenewera.world.time.WorldClockRules;

/** No new village starts before iron. Existing structure data is not removed. */
@Mixin(MapGenVillage.class)
public abstract class MixinMapGenVillage_Progress extends MapGenBase {

    @Inject(method = "canSpawnStructureAtCoords", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$gate(int x, int z, CallbackInfoReturnable<Boolean> cir) {
        // No item on the early route can earn the iron pick or iron war hammer milestone.
        if (!OrdinaryPreset.villageEligible(WorldClockRules.dayOfWorld(worldObj.getTotalWorldTime()), 0))
            cir.setReturnValue(false);
    }
}
