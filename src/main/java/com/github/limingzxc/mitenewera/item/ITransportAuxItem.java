package com.github.limingzxc.mitenewera.item;

import net.minecraft.item.ItemStack;

/**
 * Marker for items whose PacketBuffer short field is auxiliary metadata.
 * The transport bridge must range-check this value before writing the signed short;
 * real durability and metadata are carried in the stack NBT share tag.
 */
public interface ITransportAuxItem {

    int getTransportAux(ItemStack stack);
}
