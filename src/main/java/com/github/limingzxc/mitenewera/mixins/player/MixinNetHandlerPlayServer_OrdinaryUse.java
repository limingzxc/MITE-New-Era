package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.C09PacketHeldItemChange;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.food.FoodUseBridge;

@Mixin(NetHandlerPlayServer.class)
public abstract class MixinNetHandlerPlayServer_OrdinaryUse {

    @Shadow
    public EntityPlayerMP playerEntity;

    // Two legal C09 changes can switch away and back between player updates.
    @Inject(method = "processHeldItemChange", at = @At("RETURN"), require = 1)
    private void mitenewera$stopOnSlotChange(C09PacketHeldItemChange packet, CallbackInfo callback) {
        FoodUseBridge meal = ((FoodUseBridge.Access) playerEntity).mitenewera$meal();
        if (meal != null && !meal.inSlot(playerEntity.inventory.currentItem)) playerEntity.clearItemInUse();
    }

    @Inject(method = "onDisconnect", at = @At("HEAD"), require = 1)
    private void mitenewera$stopOnDisconnect(CallbackInfo callback) {
        if (playerEntity != null && ((FoodUseBridge.Access) playerEntity).mitenewera$meal() != null) {
            playerEntity.clearItemInUse();
        }
    }
}
