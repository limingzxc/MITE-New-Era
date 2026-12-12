package com.github.limingzxc.mitenewera.mixins.player;

import java.util.HashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.IExtendedEntityProperties;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** Detaches only MITE's property while preserving Forge's clone behavior for other property objects. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_StateClone {

    @Inject(method = "clonePlayer", at = @At("HEAD"), require = 1)
    private void mitenewera$prepareCloneCapacity(EntityPlayer original, boolean retainState, CallbackInfo callback) {
        PlayerState source = PlayerStateModule.get(original);
        if (source != null) {
            PlayerState destination = PlayerStateModule.getOrCreate((EntityPlayer) (Object) this);
            // Reject both clone kinds before vanilla writes any destination fields;
            // a caught failure must not leave a fresh, saveable default owner.
            destination.preflightCloneSource(source);
            if (!retainState) return;
            // Vanilla copies health before its Forge property assignment. Make
            // the destination capacity available before setHealth can clamp it.
            destination.copyForClone(source, PlayerState.CloneKind.DIMENSION_CHANGE);
        }
    }

    @Redirect(
        method = "clonePlayer",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/player/EntityPlayer;extendedProperties:Ljava/util/HashMap;",
            opcode = Opcodes.PUTFIELD,
            remap = false),
        require = 1)
    private void mitenewera$detachMiteCloneProperty(EntityPlayer destination,
        HashMap<String, IExtendedEntityProperties> sourceProperties) {
        PlayerState destinationState = PlayerStateModule.getOrCreate(destination);
        // Do not put into the incoming map: the source entity still owns it.
        // Other mods keep the original objects, followed by vanilla's init loop.
        HashMap<String, IExtendedEntityProperties> detached = new HashMap<String, IExtendedEntityProperties>(
            sourceProperties);
        detached.put(PlayerState.PROPERTY_KEY, destinationState);
        ((EntityExtendedPropertiesAccess) destination).mitenewera$replaceExtendedProperties(detached);
    }

    @Inject(method = "clonePlayer", at = @At("RETURN"), require = 1)
    private void mitenewera$finishCloneProjection(EntityPlayer original, boolean retainState, CallbackInfo callback) {
        if (!ProgressionBridge.isEnabled()) return;
        EntityPlayer destination = (EntityPlayer) (Object) this;
        ProgressionBridge.projectVanillaFields(destination, PlayerStateModule.getOrCreate(destination));
    }
}
