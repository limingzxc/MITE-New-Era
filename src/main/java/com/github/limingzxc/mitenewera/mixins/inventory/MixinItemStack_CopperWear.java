package com.github.limingzxc.mitenewera.mixins.inventory;

import java.util.Random;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.item.damage.CopperWear;

/** Native callers must not run a second resistance roll, increment or destruction threshold. */
@Mixin(ItemStack.class)
public abstract class MixinItemStack_CopperWear {

    @Inject(method = "damageItem", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$damageCopper(int amount, EntityLivingBase owner, CallbackInfo callback) {
        ItemStack stack = (ItemStack) (Object) this;
        if (!(stack.getItem() instanceof CopperPickaxeItem)) return;
        CopperWear.apply(stack, amount, owner);
        callback.cancel();
    }

    @Inject(method = "attemptDamageItem", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$rejectOwnerlessCopper(int amount, Random random, CallbackInfoReturnable<Boolean> callback) {
        ItemStack stack = (ItemStack) (Object) this;
        if (stack.getItem() instanceof CopperPickaxeItem) callback.setReturnValue(false);
    }
}
