package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.player.action.ActionCostRules;
import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;

/** SURV-021. The host uses the same rider input for X and Z. Observe only the first read. */
@Mixin(EntityBoat.class)
public abstract class MixinEntityBoat_RowingCosts {

    @Inject(
        method = "onUpdate()V",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/EntityLivingBase;moveForward:F",
            opcode = Opcodes.GETFIELD,
            ordinal = 0),
        require = 1,
        allow = 1)
    private void mitenewera$chargeRowing(CallbackInfo ci) {
        EntityBoat boat = (EntityBoat) (Object) this;
        if (boat.worldObj.isRemote || boat.isDead || !(boat.riddenByEntity instanceof EntityPlayer)) return;
        EntityPlayer rider = (EntityPlayer) boat.riddenByEntity;
        if (rider.ridingEntity != boat || rider.worldObj != boat.worldObj || rider.dimension != boat.dimension) return;
        float input = rider.moveForward;
        if (input == 0 || !Float.isFinite(input) || Math.abs(input) > 1) return;
        MovementCostBridge.chargeHunger(rider, ActionCostRules.rowingCost(true, input));
    }
}
