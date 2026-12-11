package com.github.limingzxc.mitenewera.mixins.network;

import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.github.limingzxc.mitenewera.network.ItemStackTransportAux;

/**
 * A02 technical sample for the legacy packet aux short. The read method is
 * deliberately untouched: it constructs the stack with aux, then reads share NBT.
 */
@Mixin(PacketBuffer.class)
public abstract class MixinPacketBuffer_MarkedStackTransportAux {

    @Redirect(
        method = "writeItemStackToBuffer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;getItemDamage()I"),
        require = 1)
    private int mitenewera$encodeMarkedAuxiliaryData(ItemStack stack) {
        return ItemStackTransportAux.encodeAuxiliaryData(stack);
    }
}
