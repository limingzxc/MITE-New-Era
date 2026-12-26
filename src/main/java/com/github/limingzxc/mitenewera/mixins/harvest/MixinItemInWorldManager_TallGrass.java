package com.github.limingzxc.mitenewera.mixins.harvest;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.github.limingzxc.mitenewera.harvest.drop.TallGrassHarvest;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(ItemInWorldManager.class)
public abstract class MixinItemInWorldManager_TallGrass {

    // Forge has already sheared the plant and may have consumed the last durability point.
    // The first stack local still identifies the original tool even when the hand is now empty.
    @WrapOperation(
        method = "tryHarvestBlock(III)Z",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;harvestBlock(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;IIII)V"),
        require = 1,
        allow = 1)
    private void mitenewera$harvestGrass(Block block, World world, EntityPlayer player, int x, int y, int z,
        int metadata, Operation<Void> original, @Local(ordinal = 0) ItemStack tool) {
        if (block == Blocks.tallgrass) {
            TallGrassHarvest
                .harvest(world, player, x, y, z, tool, () -> original.call(block, world, player, x, y, z, metadata));
        } else {
            original.call(block, world, player, x, y, z, metadata);
        }
    }
}
