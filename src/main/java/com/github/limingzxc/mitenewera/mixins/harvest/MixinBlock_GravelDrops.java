package com.github.limingzxc.mitenewera.mixins.harvest;

import java.util.ArrayList;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.drop.GravelHarvest;
import com.github.limingzxc.mitenewera.harvest.drop.GravelMetadata;

/** These four methods are declared by Block and inherited by BlockGravel in Forge 1.7.10. */
@Mixin(Block.class)
public abstract class MixinBlock_GravelDrops {

    @Redirect(
        method = "harvestBlock",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;dropBlockAsItem(Lnet/minecraft/world/World;IIIII)V"),
        require = 1)
    private void mitenewera$harvestGravel(Block block, World world, int x, int y, int z, int metadata, int fortune,
        World source, EntityPlayer player, int sourceX, int sourceY, int sourceZ, int sourceMeta) {
        if (block == Blocks.gravel) {
            GravelHarvest.harvest(world, x, y, z, metadata, fortune, player);
        } else {
            block.dropBlockAsItem(world, x, y, z, metadata, fortune);
        }
    }

    @Inject(method = "getDrops", at = @At("HEAD"), remap = false, cancellable = true, require = 1)
    private void mitenewera$selectGravel(World world, int x, int y, int z, int metadata, int fortune,
        CallbackInfoReturnable<ArrayList<ItemStack>> callback) {
        if ((Object) this != Blocks.gravel) return;
        ArrayList<ItemStack> drops = GravelHarvest.consume(world, x, y, z, metadata, fortune);
        if (drops != null) callback.setReturnValue(drops);
    }

    @Inject(method = "damageDropped", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$portableGravel(int metadata, CallbackInfoReturnable<Integer> callback) {
        if ((Object) this == Blocks.gravel) callback.setReturnValue(GravelMetadata.portable(metadata));
    }

    @Inject(method = "createStackedBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$silkGravel(int metadata, CallbackInfoReturnable<ItemStack> callback) {
        if ((Object) this == Blocks.gravel) {
            callback.setReturnValue(new ItemStack(Blocks.gravel, 1, GravelMetadata.portable(metadata)));
        }
    }
}
