package com.github.limingzxc.mitenewera.item;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** In-game assertion for the adapter; it does not register or spawn an item in the world. */
public final class HighDurabilityHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "A02-01-item-adapter";
    }

    @Override
    public void verify(HostTestContext context) {
        HighDurabilityItem item = new HighDurabilityItem(76800);
        ItemStack stack = item.createStack(1, 7);
        stack.setItemDamage(65535);

        require(stack.getItemDamage() == 65535, "real damage must stay above the short boundary");
        require(stack.getMaxDamage() == 76800, "per-stack maximum must use the configured integer value");
        require(
            stack.isItemStackDamageable() && stack.isItemDamaged(),
            "vanilla damage state queries must see real damage");

        NBTTagCompound serialized = stack.writeToNBT(new NBTTagCompound());
        require(serialized.getShort("Damage") == 7, "short damage field must remain auxiliary data");
        NBTTagCompound tag = serialized.getCompoundTag("tag");
        require(
            tag.getInteger(HighDurabilityItem.AUXILIARY_DATA_KEY) == 7,
            "auxiliary value must be explicit for the transport bridge");
        require(tag.getInteger(HighDurabilityDamageNbt.REAL_DAMAGE_KEY) == 65535, "real damage must remain an NBT int");

        ItemStack copy = stack.copy();
        item.setDamage(copy, 32768);
        require(HighDurabilityDamageNbt.read(stack) == 65535, "changing a copy must not mutate the source");
        require(HighDurabilityDamageNbt.read(copy) == 32768, "copy must retain an independent integer damage value");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
