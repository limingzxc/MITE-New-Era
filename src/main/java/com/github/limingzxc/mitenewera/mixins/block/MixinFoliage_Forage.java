package com.github.limingzxc.mitenewera.mixins.block;

import java.util.ArrayList;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.drop.ForageHarvest;

@Mixin({ BlockLeaves.class, BlockTallGrass.class })
public abstract class MixinFoliage_Forage {

    @Inject(
        method = "getDrops(Lnet/minecraft/world/World;IIIII)Ljava/util/ArrayList;",
        at = @At("HEAD"),
        remap = false,
        cancellable = true,
        require = 1)
    private void mitenewera$plantDrops(World world, int x, int y, int z, int meta, int fortune,
        CallbackInfoReturnable<ArrayList<ItemStack>> cir) {
        ArrayList<ItemStack> drops = ForageHarvest.drops((Block) (Object) this, world, x, z, meta);
        if (drops != null) cir.setReturnValue(drops);
    }
}
