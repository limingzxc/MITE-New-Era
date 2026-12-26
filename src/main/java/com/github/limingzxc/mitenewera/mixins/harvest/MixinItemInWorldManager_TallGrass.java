package com.github.limingzxc.mitenewera.mixins.harvest;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.harvest.LayeredHardness;
import com.github.limingzxc.mitenewera.harvest.drop.TallGrassHarvest;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(ItemInWorldManager.class)
public abstract class MixinItemInWorldManager_TallGrass {

    @Shadow
    public World theWorld;
    @Shadow
    private boolean isDestroyingBlock;
    @Shadow
    private boolean receivedFinishDiggingPacket;
    @Shadow
    private int posX, posY, posZ;

    // Forge keeps the old coordinates after an abort. A late finish must not restart a cancelled dig.
    @Inject(method = "uncheckedTryHarvestBlock(III)V", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void mitenewera$checkGrassFinish(int x, int y, int z, CallbackInfo callback) {
        if (!isDestroyingBlock && LayeredHardness.isGrassAt(theWorld, x, y, z)) callback.cancel();
    }

    // Preserve Forge's pending finish path until the grass has accumulated the full GATHER-005 progress.
    @ModifyConstant(
        method = "uncheckedTryHarvestBlock(III)V",
        constant = @Constant(floatValue = .7f),
        require = 1,
        allow = 1)
    private float mitenewera$grassFinishThreshold(float threshold, int x, int y, int z) {
        return LayeredHardness.isGrassAt(theWorld, x, y, z) ? 1f : threshold;
    }

    // An early finish moves the break into a separate pending branch, which a normal abort leaves running.
    @Inject(method = "cancelDestroyingBlock(III)V", at = @At("HEAD"), require = 1, allow = 1)
    private void mitenewera$abortGrassFinish(int x, int y, int z, CallbackInfo callback) {
        if (receivedFinishDiggingPacket && x == posX
            && y == posY
            && z == posZ
            && LayeredHardness.isGrassAt(theWorld, x, y, z)) {
            receivedFinishDiggingPacket = false;
        }
    }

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
