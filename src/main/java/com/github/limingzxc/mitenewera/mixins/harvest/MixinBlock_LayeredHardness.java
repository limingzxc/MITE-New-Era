package com.github.limingzxc.mitenewera.mixins.harvest;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.LayeredHardness;

/** C03-09 and C04-03. Apply metadata-specific hardness only at a matching world position. */
@Mixin(Block.class)
public abstract class MixinBlock_LayeredHardness {

    @Inject(
        method = "getBlockHardness(Lnet/minecraft/world/World;III)F",
        at = @At("RETURN"),
        cancellable = true,
        require = 1,
        allow = 1)
    private void mitenewera$scaleLayeredHardness(World world, int x, int y, int z,
        CallbackInfoReturnable<Float> callback) {
        Block block = (Block) (Object) this;
        if (!LayeredHardness.appliesTo(block) || world == null
            || !world.blockExists(x, y, z)
            || world.getBlock(x, y, z) != block) return;
        callback.setReturnValue(LayeredHardness.atPosition(block, world, x, y, z, callback.getReturnValue()));
    }
}
