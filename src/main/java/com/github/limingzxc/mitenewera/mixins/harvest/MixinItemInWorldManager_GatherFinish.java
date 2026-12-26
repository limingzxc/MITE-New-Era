package com.github.limingzxc.mitenewera.mixins.harvest;

import net.minecraft.init.Blocks;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.harvest.LayeredHardness;

@Mixin(ItemInWorldManager.class)
public abstract class MixinItemInWorldManager_GatherFinish {

    @Shadow
    public World theWorld;
    @Shadow
    private boolean isDestroyingBlock;
    @Shadow
    private boolean receivedFinishDiggingPacket;
    @Shadow
    private int posX, posY, posZ;

    @Unique
    private boolean mitenewera$requiresFullProgress(int x, int y, int z) {
        if (!theWorld.blockExists(x, y, z)) return false;
        return theWorld.getBlock(x, y, z) == Blocks.gravel || LayeredHardness.isGrassAt(theWorld, x, y, z);
    }

    // Forge keeps the old coordinates after an abort. A late finish must not restart a cancelled dig.
    @Inject(method = "uncheckedTryHarvestBlock(III)V", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void mitenewera$checkGatherFinish(int x, int y, int z, CallbackInfo callback) {
        if (!isDestroyingBlock && mitenewera$requiresFullProgress(x, y, z)) callback.cancel();
    }

    // Preserve Forge's pending finish path until the player has accumulated the full GATHER-005 progress.
    @ModifyConstant(
        method = "uncheckedTryHarvestBlock(III)V",
        constant = @Constant(floatValue = .7f),
        require = 1,
        allow = 1)
    private float mitenewera$gatherFinishThreshold(float threshold, int x, int y, int z) {
        return mitenewera$requiresFullProgress(x, y, z) ? 1f : threshold;
    }

    // An early finish moves the break into a separate pending branch, which a normal abort leaves running.
    @Inject(method = "cancelDestroyingBlock(III)V", at = @At("HEAD"), require = 1, allow = 1)
    private void mitenewera$abortGatherFinish(int x, int y, int z, CallbackInfo callback) {
        if (receivedFinishDiggingPacket && x == posX
            && y == posY
            && z == posZ
            && mitenewera$requiresFullProgress(x, y, z)) {
            receivedFinishDiggingPacket = false;
        }
    }
}
