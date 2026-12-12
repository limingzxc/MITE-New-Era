package com.github.limingzxc.mitenewera.item.repair;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.HighDurabilityItem;

public class VanillaRepairGuardTest {

    @Test
    public void eitherProtectedInputBlocksAllAnvilOperationsWithoutChangingTheStacks() {
        ItemStack tool = new HighDurabilityItem(268800).createStack(1, 7);
        tool.setItemDamage(65535);
        tool.getTagCompound()
            .setString("quality", "fine");
        NBTTagCompound before = tool.writeToNBT(new NBTTagCompound());
        ItemStack other = new ItemStack(new Item());
        assertTrue(VanillaRepairGuard.blocksAnvil(tool, null));
        assertTrue(VanillaRepairGuard.blocksAnvil(null, tool));
        assertTrue(VanillaRepairGuard.blocksAnvil(tool, other));
        assertTrue(VanillaRepairGuard.blocksAnvil(other, tool));
        org.junit.Assert.assertEquals(before, tool.writeToNBT(new NBTTagCompound()));
    }

    @Test
    public void nullOrUnmarkedItemsIncludingItemsWithSimilarNbtRemainEligibleForVanilla() {
        ItemStack vanilla = new ItemStack(new Item());
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("MNERealDamage", 65535);
        tag.setString("quality", "fine");
        vanilla.setTagCompound(tag);
        assertFalse(VanillaRepairGuard.blocksAnvil(null, null));
        assertFalse(VanillaRepairGuard.blocksAnvil(vanilla, null));
        assertFalse(VanillaRepairGuard.blocksAnvil(null, vanilla));
        assertFalse(VanillaRepairGuard.blocksAnvil(vanilla, vanilla));
    }

    @Test
    public void protectedSampleAlsoOptsOutOfTheCraftingManagersSameItemRepairBranch() {
        assertFalse(new HighDurabilityItem(268800).isRepairable());
    }
}
