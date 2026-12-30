package com.github.limingzxc.mitenewera.mixins.inventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.crafting.TimedCrafting;

@Mixin(Container.class)
public abstract class MixinContainer_TimedCrafting implements TimedCrafting.Owner {

    @Shadow
    private int field_94536_g;
    @Unique
    private TimedCrafting mitenewera$session;

    @Override
    public TimedCrafting mitenewera$crafting() {
        if (mitenewera$session == null) mitenewera$session = new TimedCrafting();
        return mitenewera$session;
    }

    @Inject(method = "slotClick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$craft(int slot, int button, int mode, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> cir) {
        if (slot != 0 || field_94536_g != 0) return;
        Container menu = (Container) (Object) this;
        TimedCrafting owner = TimedCrafting.of(menu);
        if (owner != null && owner.click(menu, player, button, mode)) cir.setReturnValue(null);
    }

    @Inject(method = "onContainerClosed", at = @At("HEAD"), require = 1)
    private void mitenewera$close(EntityPlayer player, CallbackInfo ci) {
        if (mitenewera$session != null) mitenewera$session.close();
    }
}
