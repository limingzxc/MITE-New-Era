package com.github.limingzxc.mitenewera.mixins.inventory;

import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerRepair;
import net.minecraft.inventory.IInventory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.item.repair.VanillaRepairGuard;

/** Blocks both anvil inputs until the custom repair/enchant/rename paths are implemented. */
@Mixin(ContainerRepair.class)
public abstract class MixinContainerRepair_ProtectedItems extends Container {

    @Shadow
    private IInventory inputSlots;

    @Shadow
    private IInventory outputSlot;

    @Shadow
    public int maximumCost;

    @Shadow
    public int stackSizeToBeUsedInRepair;

    @Inject(method = "updateRepairOutput", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$rejectUnimplementedRepair(CallbackInfo callback) {
        if (!VanillaRepairGuard.blocksAnvil(inputSlots.getStackInSlot(0), inputSlots.getStackInSlot(1))) return;
        outputSlot.setInventorySlotContents(0, null);
        maximumCost = 0;
        stackSizeToBeUsedInRepair = 0;
        detectAndSendChanges();
        callback.cancel();
    }
}
