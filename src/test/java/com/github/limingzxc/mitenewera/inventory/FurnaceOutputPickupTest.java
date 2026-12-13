package com.github.limingzxc.mitenewera.inventory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.HighDurabilityItem;

public class FurnaceOutputPickupTest {

    @Test
    public void leftClickTakesTheOutputUpToTheCursorsRemainingCapacity() {
        assertEquals(1, FurnaceOutputPickup.plannedPickupCount(3, 7, 8, 0));
        assertEquals(3, FurnaceOutputPickup.plannedPickupCount(3, 1, 8, 0));
        assertEquals(1, FurnaceOutputPickup.plannedPickupCount(64, 63, 64, 0));
    }

    @Test
    public void rightClickRequestsTheRoundedUpHalfThenClampsToCapacity() {
        assertEquals(3, FurnaceOutputPickup.plannedPickupCount(5, 3, 8, 1));
        assertEquals(2, FurnaceOutputPickup.plannedPickupCount(3, 3, 8, 1));
        assertEquals(1, FurnaceOutputPickup.plannedPickupCount(5, 7, 8, 1));
        assertEquals(1, FurnaceOutputPickup.plannedPickupCount(1, 7, 8, 1));
    }

    @Test
    public void fullOrMalformedStacksAndOtherButtonsNeverPlanAMove() {
        for (int button : new int[] { 0, 1 }) {
            assertEquals(0, FurnaceOutputPickup.plannedPickupCount(3, 8, 8, button));
            assertEquals(0, FurnaceOutputPickup.plannedPickupCount(3, 9, 8, button));
            assertEquals(0, FurnaceOutputPickup.plannedPickupCount(0, 1, 8, button));
            assertEquals(0, FurnaceOutputPickup.plannedPickupCount(9, 1, 8, button));
            assertEquals(0, FurnaceOutputPickup.plannedPickupCount(3, 0, 8, button));
            assertEquals(0, FurnaceOutputPickup.plannedPickupCount(3, -1, 8, button));
            assertEquals(0, FurnaceOutputPickup.plannedPickupCount(1, 1, 1, button));
            assertEquals(0, FurnaceOutputPickup.plannedPickupCount(3, 1, Integer.MAX_VALUE, button));
        }
        assertEquals(0, FurnaceOutputPickup.plannedPickupCount(3, 1, 8, 2));
        assertEquals(0, FurnaceOutputPickup.plannedPickupCount(3, 1, 8, -1));
    }

    @Test
    public void allValidCountsConserveQuantityAndRespectTheEightAndSixtyFourLimits() {
        for (int limit : new int[] { 8, 64 }) {
            for (int output = 1; output <= limit; output++) {
                for (int cursor = 1; cursor <= limit; cursor++) {
                    for (int button : new int[] { 0, 1 }) {
                        int moved = FurnaceOutputPickup.plannedPickupCount(output, cursor, limit, button);
                        assertTrue(moved >= 0 && moved <= output);
                        assertTrue(cursor + moved <= limit);
                        assertEquals(output + cursor, (output - moved) + (cursor + moved));
                        assertEquals(Math.min(button == 0 ? output : (output + 1) / 2, limit - cursor), moved);
                    }
                }
            }
        }
    }

    @Test
    public void itemSubtypeAndTagsMustMatchWithoutMutatingEitherStack() {
        Item item = new Item().setMaxStackSize(8)
            .setHasSubtypes(true);
        ItemStack output = tagged(item, 3, 2, "same");
        ItemStack cursor = tagged(item, 7, 2, "same");
        NBTTagCompound outputBefore = output.writeToNBT(new NBTTagCompound());
        NBTTagCompound cursorBefore = cursor.writeToNBT(new NBTTagCompound());
        assertTrue(FurnaceOutputPickup.canCombine(output, cursor));
        assertFalse(FurnaceOutputPickup.canCombine(output, tagged(item, 7, 3, "same")));
        assertFalse(FurnaceOutputPickup.canCombine(output, tagged(item, 7, 2, "different")));
        assertFalse(FurnaceOutputPickup.canCombine(output, new ItemStack(item, 7, 2)));
        assertFalse(FurnaceOutputPickup.canCombine(output, tagged(new Item(), 7, 2, "same")));
        assertEquals(outputBefore, output.writeToNBT(new NBTTagCompound()));
        assertEquals(cursorBefore, cursor.writeToNBT(new NBTTagCompound()));
    }

    @Test
    public void plainItemsRetainTheOriginalBranchsIgnoredAuxiliaryValue() {
        Item item = new Item().setMaxStackSize(8);
        assertTrue(FurnaceOutputPickup.canCombine(new ItemStack(item, 3, 2), new ItemStack(item, 7, 3)));
    }

    @Test
    public void invalidOrDurableStacksStayOnTheOriginalPathEvenWithUnbreakableTag() {
        Item item = new Item().setMaxStackSize(8);
        ItemStack cursor = new ItemStack(item, 7);
        assertFalse(FurnaceOutputPickup.canCombine(null, cursor));
        assertFalse(FurnaceOutputPickup.canCombine(new ItemStack(item, 3), null));
        assertFalse(FurnaceOutputPickup.canCombine(new ItemStack(item, 0), cursor));
        assertFalse(FurnaceOutputPickup.canCombine(new ItemStack(item, 9), cursor));
        assertFalse(FurnaceOutputPickup.canCombine(new ItemStack(item, 3), new ItemStack(item, 9)));
        Item durable = new Item().setMaxStackSize(8)
            .setMaxDamage(20);
        ItemStack output = new ItemStack(durable, 3);
        ItemStack held = new ItemStack(durable, 7);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("Unbreakable", true);
        output.setTagCompound((NBTTagCompound) tag.copy());
        held.setTagCompound((NBTTagCompound) tag.copy());
        assertFalse(FurnaceOutputPickup.canCombine(output, held));
        HighDurabilityItem sample = new HighDurabilityItem(268800);
        assertFalse(FurnaceOutputPickup.canCombine(sample.createStack(1, 0), sample.createStack(1, 0)));
    }

    private static ItemStack tagged(Item item, int count, int subtype, String marker) {
        ItemStack stack = new ItemStack(item, count, subtype);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("fixture", marker);
        stack.setTagCompound(tag);
        return stack;
    }
}
