package com.github.limingzxc.mitenewera.mixins.harvest;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.ForgeHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.OreBlocks;

/** Use the same ore gate for Forge's speed divisor, tool queries, drops and experience. */
@Mixin(value = ForgeHooks.class, remap = false)
public abstract class MixinForgeHooks_OreHarvest {

    @Inject(method = "canHarvestBlock", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void mitenewera$oreHarvest(Block block, EntityPlayer player, int metadata,
        CallbackInfoReturnable<Boolean> result) {
        if (OreBlocks.get(block) != null) {
            result.setReturnValue(OreBlocks.canHarvest(block, metadata, player.getHeldItem()));
        }
    }

    @Inject(method = "canToolHarvestBlock", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private static void mitenewera$oreTool(Block block, int metadata, ItemStack stack,
        CallbackInfoReturnable<Boolean> result) {
        if (OreBlocks.get(block) != null) result.setReturnValue(OreBlocks.canHarvest(block, metadata, stack));
    }
}
