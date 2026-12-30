package com.github.limingzxc.mitenewera.mixins.block;

import java.util.ArrayList;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.drop.OreYield;

@Mixin(Block.class)
public abstract class MixinBlock_EarlyOre {

    @Inject(method = "onBlockPlaced", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$placedOre(World world, int x, int y, int z, int face, float dx, float dy, float dz,
        int meta, CallbackInfoReturnable<Integer> cir) {
        Block b = (Block) (Object) this;
        if (b == Blocks.iron_ore || b == Blocks.gold_ore || b == Blocks.coal_ore) cir.setReturnValue(OreYield.PLACED);
    }

    @Inject(method = "canDropFromExplosion", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$explodedCoal(Explosion explosion, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == Blocks.coal_ore) cir.setReturnValue(false);
    }

    @Inject(
        method = "getDrops(Lnet/minecraft/world/World;IIIII)Ljava/util/ArrayList;",
        at = @At("HEAD"),
        remap = false,
        cancellable = true,
        require = 1)
    private void mitenewera$ore(World world, int x, int y, int z, int meta, int fortune,
        CallbackInfoReturnable<ArrayList<ItemStack>> cir) {
        Block b = (Block) (Object) this;
        if (b != Blocks.iron_ore && b != Blocks.gold_ore && b != Blocks.coal_ore) return;
        boolean self = b != Blocks.coal_ore;
        int n = OreYield.units(self, meta, fortune, world.rand);
        Item item = self ? Item.getItemFromBlock(b) : Items.coal;
        ArrayList<ItemStack> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) result.add(new ItemStack(item));
        cir.setReturnValue(result);
    }
}
