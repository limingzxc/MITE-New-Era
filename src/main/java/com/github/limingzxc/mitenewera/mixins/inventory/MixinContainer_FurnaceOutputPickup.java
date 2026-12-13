package com.github.limingzxc.mitenewera.mixins.inventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.inventory.FurnaceOutputPickup;

/** Keeps native click dispatch while supplying the R196 furnace output partial-pickup branch. */
@Mixin(Container.class)
public abstract class MixinContainer_FurnaceOutputPickup {

    @Shadow
    private int field_94536_g;

    @Inject(method = "slotClick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$pickupFurnaceOutput(int slotId, int button, int mode, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> callback) {
        // A non-drag click during a drag must first cancel the vanilla drag and perform no pickup.
        if (field_94536_g != 0) return;
        Container container = (Container) (Object) this;
        if (FurnaceOutputPickup.canHandle(container, slotId, button, mode, player)) {
            callback.setReturnValue(FurnaceOutputPickup.pickup(container.getSlot(slotId), button, player));
        }
    }
}
