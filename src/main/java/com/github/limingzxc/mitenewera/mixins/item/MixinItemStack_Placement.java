package com.github.limingzxc.mitenewera.mixins.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.item.EarlyTool;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.ActionCosts;
import com.github.limingzxc.mitenewera.player.action.MovementEnergyRules;

@Mixin(ItemStack.class)
public abstract class MixinItemStack_Placement {

    @Unique
    private int mitenewera$beforePlacement;
    @Unique
    private float mitenewera$placementCost;

    @Inject(method = "tryPlaceItemIntoWorld", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$admit(EntityPlayer player, World world, int x, int y, int z, int face, float dx, float dy,
        float dz, CallbackInfoReturnable<Boolean> cir) {
        ItemStack stack = (ItemStack) (Object) this;
        mitenewera$placementCost = 0;
        if (player == null || player.capabilities.isCreativeMode || !MovementEnergyRules.enabled(player)) return;
        mitenewera$beforePlacement = stack.stackSize;
        mitenewera$placementCost = ActionCosts.placement(stack, world, x, y, z);
        if (mitenewera$placementCost > 0 && !PlayerStateModule.get(player)
            .hasFoodEnergy()) cir.setReturnValue(false);
    }

    /** Forge may revert snapshots after onItemUse. Charge and damage only after acceptance. */
    @Inject(method = "tryPlaceItemIntoWorld", at = @At("RETURN"), require = 1)
    private void mitenewera$placed(EntityPlayer player, World world, int x, int y, int z, int face, float dx, float dy,
        float dz, CallbackInfoReturnable<Boolean> cir) {
        if (world.isRemote || !cir.getReturnValue() || player.capabilities.isCreativeMode) return;
        ItemStack stack = (ItemStack) (Object) this;
        if (stack.getItem() == EarlyContent.HOE && player.getHeldItem() == stack
            && world.getBlock(x, y, z) == Blocks.farmland) {
            ActionCosts.charge(player, .25f);
            EarlyTool.wear(player, stack, 50);
        } else if (stack.stackSize < mitenewera$beforePlacement) ActionCosts.charge(player, mitenewera$placementCost);
    }
}
