package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockFarmland;
import net.minecraft.init.Blocks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({ BlockCrops.class, BlockFarmland.class })
public abstract class MixinBlock_FarmIcons {

    @ModifyVariable(
        method = "getIcon(II)Lnet/minecraft/util/IIcon;",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 1,
        require = 1)
    private int mitenewera$stage(int meta) {
        return (Object) this == Blocks.wheat || (Object) this == Blocks.farmland ? meta & 7 : meta;
    }
}
