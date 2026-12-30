package com.github.limingzxc.mitenewera.mixins.entity;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.progression.DeathAwards;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventBus;

@Mixin(EntityXPOrb.class)
public abstract class MixinEntityXPOrb_Ownership {

    @Unique
    private boolean mitenewera$posting;

    @Inject(method = "onCollideWithPlayer", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$checkOwnership(EntityPlayer player, CallbackInfo ci) {
        EntityXPOrb orb = (EntityXPOrb) (Object) this;
        if (!orb.worldObj.isRemote && ProgressionBridge.isEnabled()
            && (mitenewera$posting || !DeathAwards.mayPickUp(orb, player))) ci.cancel();
    }

    @Redirect(
        method = "onCollideWithPlayer",
        at = @At(
            value = "INVOKE",
            target = "Lcpw/mods/fml/common/eventhandler/EventBus;post(Lcpw/mods/fml/common/eventhandler/Event;)Z",
            remap = false),
        require = 1)
    private boolean mitenewera$pickupEvent(EventBus bus, Event event) {
        if (!ProgressionBridge.isEnabled()) return bus.post(event);
        mitenewera$posting = true;
        try {
            return bus.post(event) || ((EntityXPOrb) (Object) this).isDead;
        } finally {
            mitenewera$posting = false;
        }
    }
}
