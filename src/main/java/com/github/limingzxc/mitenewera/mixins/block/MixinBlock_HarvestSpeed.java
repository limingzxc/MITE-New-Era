package com.github.limingzxc.mitenewera.mixins.block;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.EarlyHarvest;
import com.github.limingzxc.mitenewera.harvest.HarvestRules.Preview;

@Mixin(Block.class)
public abstract class MixinBlock_HarvestSpeed {

    @Inject(method = "getPlayerRelativeBlockHardness", at = @At("HEAD"), require = 1, cancellable = true)
    private void mitenewera$progress(EntityPlayer player, World world, int x, int y, int z,
        CallbackInfoReturnable<Float> cir) {
        Block block = (Block) (Object) this;
        if (!EarlyHarvest.handles(block, player, world, x, y, z)) return;
        Preview preview = EarlyHarvest.preview(block, world, x, y, z, player);
        cir.setReturnValue(preview.isAllowed() ? preview.getCalculatedProgress() : 0f);
    }
}
