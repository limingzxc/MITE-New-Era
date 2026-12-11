package com.github.limingzxc.mitenewera.network;

import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.item.ITransportAuxItem;

/** Narrow bridge for the legacy signed-short ItemStack packet field. */
public final class ItemStackTransportAux {

    private ItemStackTransportAux() {}

    /**
     * Returns vanilla damage for ordinary items. Only opted-in items supply an
     * independent auxiliary value, which must fit the packet's signed short.
     */
    public static int encodeAuxiliaryData(ItemStack stack) {
        if (stack == null) {
            throw new IllegalArgumentException("stack cannot be null");
        }
        if (!(stack.getItem() instanceof ITransportAuxItem)) {
            return stack.getItemDamage();
        }

        int auxiliaryData = ((ITransportAuxItem) stack.getItem()).getTransportAux(stack);
        if (auxiliaryData < Short.MIN_VALUE || auxiliaryData > Short.MAX_VALUE) {
            throw new IllegalArgumentException("Marked item auxiliary data must fit a signed short: " + auxiliaryData);
        }
        return auxiliaryData;
    }
}
