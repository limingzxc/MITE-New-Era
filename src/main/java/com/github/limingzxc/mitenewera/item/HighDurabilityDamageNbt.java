package com.github.limingzxc.mitenewera.item;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** Integer-NBT storage for the real damage of a high-durability sample item. */
public final class HighDurabilityDamageNbt {

    public static final String REAL_DAMAGE_KEY = "MNERealDamage";

    private HighDurabilityDamageNbt() {}

    /** Reads non-negative real damage without consulting the short aux field. */
    public static int read(ItemStack stack) {
        if (stack == null) {
            return 0;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(REAL_DAMAGE_KEY, 3)) {
            return 0;
        }
        return Math.max(tag.getInteger(REAL_DAMAGE_KEY), 0);
    }

    /** Stores real damage as an NBT int while leaving ItemStack's aux value untouched. */
    public static void write(ItemStack stack, int damage) {
        if (stack == null) {
            throw new IllegalArgumentException("stack cannot be null");
        }

        int nonNegativeDamage = Math.max(damage, 0);
        NBTTagCompound tag = stack.getTagCompound();
        if (nonNegativeDamage == 0) {
            if (tag == null || !tag.hasKey(REAL_DAMAGE_KEY)) {
                return;
            }
            tag.removeTag(REAL_DAMAGE_KEY);
            if (tag.hasNoTags()) {
                stack.setTagCompound(null);
            }
            return;
        }

        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setInteger(REAL_DAMAGE_KEY, nonNegativeDamage);
    }
}
