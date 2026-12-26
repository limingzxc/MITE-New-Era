package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;

/** CopperWear already removed the original and notified Forge. Leave any listener's replacement alone. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer_CopperBreak {

    @Redirect(
        method = "attackTargetEntityWithCurrentItem",
        at = @At(value = "FIELD", target = "Lnet/minecraft/item/ItemStack;stackSize:I", opcode = Opcodes.GETFIELD),
        require = 1,
        allow = 1)
    private int mitenewera$skipSecondCopperCleanup(ItemStack used) {
        // Only this post-hit read controls vanilla's destroyCurrentEquippedItem. Never change the stack itself.
        return used.getItem() instanceof CopperPickaxeItem ? 1 : used.stackSize;
    }
}
