package com.github.limingzxc.mitenewera.mixins.harvest;

import java.util.Random;

import net.minecraft.block.BlockGravel;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The context-free query must never make a second (vanilla flint) roll. */
@Mixin(BlockGravel.class)
public abstract class MixinBlockGravel_Drops {

    @Inject(method = "getItemDropped", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$ordinaryGravel(int metadata, Random random, int fortune,
        CallbackInfoReturnable<Item> callback) {
        if ((Object) this == Blocks.gravel) callback.setReturnValue(Item.getItemFromBlock(Blocks.gravel));
    }
}
