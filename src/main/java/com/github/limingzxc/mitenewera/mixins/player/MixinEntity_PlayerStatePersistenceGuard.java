package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

/** The Entity boundary is outside Forge's per-IEEP exception-swallowing blocks. */
@Mixin(Entity.class)
public abstract class MixinEntity_PlayerStatePersistenceGuard {

    @Inject(method = "readFromNBT", at = @At("HEAD"), require = 1)
    private void mitenewera$preflightPlayerLoad(NBTTagCompound tag, CallbackInfo callback) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof EntityPlayer) PlayerStateModule.getOrCreate(entity)
            .preflightEntityLoad(tag);
    }

    @Inject(method = "readFromNBT", at = @At("RETURN"), require = 1)
    private void mitenewera$rejectQuarantinedPlayerLoad(NBTTagCompound tag, CallbackInfo callback) {
        mitenewera$requireSafePlayer();
    }

    @Inject(method = "writeToNBT", at = @At("HEAD"), require = 1)
    private void mitenewera$rejectQuarantinedPlayerSave(NBTTagCompound tag, CallbackInfo callback) {
        mitenewera$requireSafePlayer();
    }

    @Unique
    private void mitenewera$requireSafePlayer() {
        Entity entity = (Entity) (Object) this;
        if (!(entity instanceof EntityPlayer)) return;
        PlayerState state = PlayerStateModule.get(entity);
        if (state != null) state.requirePersistenceSafe();
    }
}
