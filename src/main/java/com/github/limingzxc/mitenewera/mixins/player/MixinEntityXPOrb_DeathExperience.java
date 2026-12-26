package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.player.progression.DeathExperienceBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventBus;

/** Vanilla handles cooldown, pickup animation, sound, addExperience and removal after this gate. */
@Mixin(EntityXPOrb.class)
public abstract class MixinEntityXPOrb_DeathExperience {

    @Unique
    private boolean mitenewera$checkingPickup;

    @Redirect(
        method = "onCollideWithPlayer",
        at = @At(
            value = "INVOKE",
            target = "Lcpw/mods/fml/common/eventhandler/EventBus;post(Lcpw/mods/fml/common/eventhandler/Event;)Z",
            remap = false),
        require = 1,
        allow = 1)
    private boolean mitenewera$rejectInvalidPickup(EventBus bus, Event event, EntityPlayer player) {
        if (!ProgressionBridge.isEnabled()) return bus.post(event);
        EntityXPOrb orb = (EntityXPOrb) (Object) this;
        if (mitenewera$checkingPickup || !DeathExperienceBridge.canClaim(orb, player)) return true;
        mitenewera$checkingPickup = true;
        try {
            return bus.post(event) || !DeathExperienceBridge.canClaim(orb, player);
        } finally {
            mitenewera$checkingPickup = false;
        }
    }
}
