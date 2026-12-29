package com.github.limingzxc.mitenewera.mixins.block;

import java.util.ArrayList;
import java.util.Random;

import net.minecraft.block.BlockCrops;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.world.agriculture.WheatField;

@Mixin(BlockCrops.class)
public abstract class MixinBlockCrops_Wheat {

    @Inject(method = "updateTick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$growth(World world, int x, int y, int z, Random random, CallbackInfo ci) {
        if ((Object) this != Blocks.wheat) return;
        new WheatField(world, x, y - 1, z).grow(random);
        ci.cancel();
    }

    @Inject(method = "getDrops", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void mitenewera$wheatDrops(World world, int x, int y, int z, int meta, int fortune,
        CallbackInfoReturnable<ArrayList<ItemStack>> cir) {
        if ((Object) this == Blocks.wheat) cir.setReturnValue(WheatField.drops(meta));
    }

    @Inject(method = "func_149851_a", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$needsCure(World world, int x, int y, int z, boolean client,
        CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == Blocks.wheat) cir.setReturnValue((world.getBlockMetadata(x, y, z) & 8) != 0);
    }

    @Inject(method = "func_149863_m", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$cure(World world, int x, int y, int z, CallbackInfo ci) {
        if ((Object) this != Blocks.wheat) return;
        int meta = world.getBlockMetadata(x, y, z);
        if (!world.isRemote && world.getBlock(x, y, z) == Blocks.wheat && meta >= 8)
            world.setBlockMetadataWithNotify(x, y, z, meta & 7, 2);
        ci.cancel();
    }
}
