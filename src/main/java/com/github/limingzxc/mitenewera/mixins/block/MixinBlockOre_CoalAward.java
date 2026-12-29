package com.github.limingzxc.mitenewera.mixins.block;

import net.minecraft.block.BlockOre;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockOre.class)
public abstract class MixinBlockOre_CoalAward {

    @Inject(method = "getExpDrop", at = @At("HEAD"), remap = false, cancellable = true, require = 1)
    private void mitenewera$coal(IBlockAccess world, int meta, int fortune, CallbackInfoReturnable<Integer> cir) {
        if ((Object) this == Blocks.coal_ore) cir.setReturnValue(0);
    }
}
