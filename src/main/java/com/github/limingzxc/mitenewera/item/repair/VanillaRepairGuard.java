package com.github.limingzxc.mitenewera.item.repair;

import net.minecraft.item.ItemStack;

/** Explicit item identity policy; arbitrary NBT on vanilla items does not opt them in. */
public final class VanillaRepairGuard {

    private VanillaRepairGuard() {}

    public static boolean blocksAnvil(ItemStack left, ItemStack right) {
        return isProtected(left) || isProtected(right);
    }

    private static boolean isProtected(ItemStack stack) {
        return stack != null && stack.getItem() instanceof IRejectVanillaRepair;
    }
}
