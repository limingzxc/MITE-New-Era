package com.github.limingzxc.mitenewera.content;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;

/** Ordinary vanilla identities retained for the sourced R196 gravel item contract. */
public final class R196GravelItemContent {

    private R196GravelItemContent() {}

    public static void configure() {
        Items.flint.setMaxStackSize(16);
        Item.getItemFromBlock(Blocks.gravel)
            .setHasSubtypes(true);
    }
}
