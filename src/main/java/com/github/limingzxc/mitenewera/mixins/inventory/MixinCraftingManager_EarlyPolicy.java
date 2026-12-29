package com.github.limingzxc.mitenewera.mixins.inventory;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.crafting.EarlyCraftingItems;

@Mixin(CraftingManager.class)
public abstract class MixinCraftingManager_EarlyPolicy {

    @Inject(method = "findMatchingRecipe", at = @At("RETURN"), cancellable = true, require = 1)
    private void mitenewera$noInstantResult(InventoryCrafting grid, World world,
        CallbackInfoReturnable<ItemStack> cir) {
        if (EarlyCraftingItems.protectedResult(cir.getReturnValue())) cir.setReturnValue(null);
    }
}
