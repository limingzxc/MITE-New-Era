package com.github.limingzxc.mitenewera.mixins.block;

import java.util.ArrayList;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.drop.ForageHarvest;
import com.github.limingzxc.mitenewera.harvest.drop.GravelHarvest;

@Mixin(Block.class)
public abstract class MixinBlock_GravelHarvest {

    // Only the non-silk branch calls dropBlockAsItem. Leave stats, exhaustion and Forge's harvester intact.
    @Redirect(
        method = "harvestBlock",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/block/Block;dropBlockAsItem(Lnet/minecraft/world/World;IIIII)V"),
        require = 1,
        allow = 1)
    private void mitenewera$gravelHarvest(Block block, World world, int x, int y, int z, int metadata, int fortune,
        World harvestWorld, EntityPlayer player, int harvestX, int harvestY, int harvestZ, int harvestMetadata) {
        if (block == Blocks.gravel && !world.isRemote
            && !player.capabilities.isCreativeMode
            && !(player instanceof FakePlayer)) {
            GravelHarvest.harvest(world, x, y, z, metadata, fortune, player.getRNG());
        } else if ((block == Blocks.leaves || block == Blocks.tallgrass) && !world.isRemote
            && !player.capabilities.isCreativeMode
            && !(player instanceof FakePlayer)) {
                ForageHarvest.harvest(block, world, x, y, z, metadata, fortune, player.getRNG());
            } else {
                block.dropBlockAsItem(world, x, y, z, metadata, fortune);
            }
    }

    @Inject(
        method = "getDrops(Lnet/minecraft/world/World;IIIII)Ljava/util/ArrayList;",
        at = @At("HEAD"),
        remap = false,
        cancellable = true,
        require = 1)
    private void mitenewera$gravelCandidates(World world, int x, int y, int z, int metadata, int fortune,
        CallbackInfoReturnable<ArrayList<ItemStack>> callback) {
        if ((Object) this != Blocks.gravel || world.isRemote) return;
        ArrayList<ItemStack> drops = GravelHarvest.takeDrops(metadata, fortune);
        if (drops != null) callback.setReturnValue(drops);
    }
}
