package com.github.limingzxc.mitenewera.mixins.harvest;

import java.util.ArrayList;

import net.minecraft.block.BlockTallGrass;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.drop.TallGrassHarvest;

@Mixin(BlockTallGrass.class)
public abstract class MixinBlockTallGrass_Seeds {

    @Inject(method = "getDrops", at = @At("HEAD"), remap = false, cancellable = true, require = 1, allow = 1)
    private void mitenewera$selectSeeds(World world, int x, int y, int z, int metadata, int fortune,
        CallbackInfoReturnable<ArrayList<ItemStack>> callback) {
        if ((Object) this == Blocks.tallgrass) {
            callback.setReturnValue(TallGrassHarvest.drops(world, x, y, z, metadata));
        }
    }
}
