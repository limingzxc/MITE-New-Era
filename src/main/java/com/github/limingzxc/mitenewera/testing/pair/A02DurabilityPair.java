package com.github.limingzxc.mitenewera.testing.pair;

import java.nio.file.Path;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.item.HighDurabilityItem;
import com.github.limingzxc.mitenewera.item.HighDurabilityTestItems;

/** Shared assertions for the A02 live-container transaction fixture. */
final class A02DurabilityPair {

    static final int[] DAMAGES = { 32767, 32768, 65535, 268800 };

    private A02DurabilityPair() {}

    static ItemStack sample(int index) {
        ItemStack stack = HighDurabilityTestItems.sample()
            .createStack(1, 7);
        stack.setItemDamage(DAMAGES[index]);
        NBTTagCompound tag = stack.getTagCompound();
        tag.setString("quality", "fine");
        tag.setBoolean("artifact", true);
        tag.setInteger("A02TransactionIndex", index);
        tag.setString("A02Fixture", "live-container-confirmation");
        return stack;
    }

    static Path marker(Path directory, int round, String actor, PairSession.Step stage, int index) {
        return directory.resolve(round + "-" + actor + "-" + stage + "-" + index + ".txt");
    }

    static boolean matches(ItemStack actual, int index) {
        if (actual == null) return false;
        ItemStack expected = sample(index);
        NBTTagCompound actualNbt = actual.writeToNBT(new NBTTagCompound());
        NBTTagCompound expectedNbt = expected.writeToNBT(new NBTTagCompound());
        return actual.getItem() == expected.getItem() && actual.stackSize == 1
            && actual.getItemDamage() == DAMAGES[index]
            && ((HighDurabilityItem) actual.getItem()).getTransportAux(actual) == 7
            && actualNbt.equals(expectedNbt);
    }

    static ItemStack findPlayerStack(EntityPlayer player, int index) {
        ItemStack found = null;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null || stack.getItem() != HighDurabilityTestItems.sample()) continue;
            if (!matches(stack, index) || found != null) {
                throw new AssertionError("Unexpected diagnostic stack in player inventory " + index);
            }
            found = stack;
        }
        return found;
    }

    /** Check the exact diagnostic inventory, including tags, raw aux, count and absence of duplicates. */
    static boolean hasSamples(EntityPlayer player, int... indices) {
        int expected = 0;
        for (int index : indices) expected |= 1 << index;
        int found = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null || stack.getItem() != HighDurabilityTestItems.sample()) continue;
            int bit = 0;
            for (int index : indices) {
                if (matches(stack, index)) bit = 1 << index;
            }
            if (bit == 0 || (found & bit) != 0) return false;
            found |= bit;
        }
        return found == expected;
    }

    static void requireSamples(EntityPlayer player, int... indices) {
        if (!hasSamples(player, indices))
            throw new AssertionError("Unexpected A02 inventory for " + player.getCommandSenderName());
    }

    static void requireNoSamples(EntityPlayer player, String owner) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() == HighDurabilityTestItems.sample()) {
                throw new AssertionError(owner + " unexpectedly received an A02 diagnostic sample");
            }
        }
    }

    static int findPlayerContainerSlot(EntityPlayer player, int index) {
        Container container = player.openContainer;
        for (int i = 0; i < container.inventorySlots.size(); i++) {
            Slot slot = (Slot) container.inventorySlots.get(i);
            if (slot.inventory == player.inventory && matches(slot.getStack(), index)) return i;
        }
        return -1;
    }
}
