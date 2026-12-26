package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** Capture only the branch that has passed Forge's cancelable death event. */
@Mixin(EntityPlayerMP.class)
public abstract class MixinEntityPlayerMP_DeathExperience {

    @Inject(
        method = "onDeath",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;getConfigurationManager()Lnet/minecraft/server/management/ServerConfigurationManager;"),
        require = 1,
        allow = 1)
    private void mitenewera$recordDeath(DamageSource source, CallbackInfo callback) {
        EntityPlayerMP player = (EntityPlayerMP) (Object) this;
        if (ProgressionBridge.isEnabled() && !player.worldObj.isRemote) {
            PlayerStateModule.getOrCreate(player)
                .recordDeath(player.getCommandSenderName());
        }
    }
}
