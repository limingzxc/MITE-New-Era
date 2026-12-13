package com.github.limingzxc.mitenewera.mixins.block;

import java.util.ArrayList;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.content.GravelItemMetadata;

/** Preserve nether gravel items while preventing the world-only village-road state from becoming an item. */
@Mixin(Block.class)
public abstract class MixinBlock_GravelItemMetadata {

    @Inject(method = "damageDropped", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$gravelDroppedMetadata(int metadata, CallbackInfoReturnable<Integer> callback) {
        if ((Object) this == Blocks.gravel) {
            callback.setReturnValue(GravelItemMetadata.itemMetadata(metadata));
        }
    }

    @Inject(method = "createStackedBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$gravelSilkStack(int metadata, CallbackInfoReturnable<ItemStack> callback) {
        if ((Object) this == Blocks.gravel) {
            callback.setReturnValue(new ItemStack(Blocks.gravel, 1, GravelItemMetadata.itemMetadata(metadata)));
        }
    }

    /**
     * Until C04 replaces the drop selection, the native gravel/flint lottery still runs. Its flint result is not
     * a gravel subtype and must retain damage zero, even though damageDropped now preserves nether gravel.
     */
    @Inject(
        method = "getDrops(Lnet/minecraft/world/World;IIIII)Ljava/util/ArrayList;",
        at = @At("RETURN"),
        remap = false,
        require = 1)
    private void mitenewera$preserveNativeFlintMetadata(World world, int x, int y, int z, int metadata, int fortune,
        CallbackInfoReturnable<ArrayList<ItemStack>> callback) {
        if ((Object) this != Blocks.gravel) return;
        for (ItemStack stack : callback.getReturnValue()) {
            if (stack != null && stack.getItem() == Items.flint) {
                stack.setItemDamage(0);
            }
        }
    }
}
