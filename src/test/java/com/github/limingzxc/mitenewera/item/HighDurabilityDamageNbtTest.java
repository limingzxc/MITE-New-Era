package com.github.limingzxc.mitenewera.item;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

public class HighDurabilityDamageNbtTest {

    @Test
    public void storesValuesAcrossSignedShortBoundariesAsNbtInts() {
        int[] values = { 0, 1, 32767, 32768, 65535, 76800, Integer.MAX_VALUE };

        for (int damage : values) {
            ItemStack stack = new ItemStack(new Item(), 1, 0);
            HighDurabilityDamageNbt.write(stack, damage);

            assertEquals("damage " + damage, damage, HighDurabilityDamageNbt.read(stack));
            if (damage > 0) {
                assertTrue(
                    "damage is encoded as NBT int",
                    stack.getTagCompound()
                        .hasKey(HighDurabilityDamageNbt.REAL_DAMAGE_KEY, 3));
                assertEquals(
                    damage,
                    stack.getTagCompound()
                        .getInteger(HighDurabilityDamageNbt.REAL_DAMAGE_KEY));
            } else {
                assertEquals(null, stack.getTagCompound());
            }
        }
    }

    @Test
    public void clampsNegativeDamageAndRemovesOnlyItsOwnKey() {
        ItemStack stack = new ItemStack(new Item(), 1, 0);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("quality", "fine");
        tag.setInteger(HighDurabilityDamageNbt.REAL_DAMAGE_KEY, 7);
        stack.setTagCompound(tag);

        HighDurabilityDamageNbt.write(stack, -5);

        assertEquals(0, HighDurabilityDamageNbt.read(stack));
        assertEquals(
            "fine",
            stack.getTagCompound()
                .getString("quality"));
        assertFalse(
            stack.getTagCompound()
                .hasKey(HighDurabilityDamageNbt.REAL_DAMAGE_KEY));
    }

    @Test
    public void malformedTagTypesAreNotTreatedAsDamage() {
        ItemStack stack = new ItemStack(new Item(), 1, 0);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setShort(HighDurabilityDamageNbt.REAL_DAMAGE_KEY, (short) 123);
        stack.setTagCompound(tag);

        assertEquals(0, HighDurabilityDamageNbt.read(stack));
    }

    @Test
    public void serializedAndCopiedTagsRetainIndependentIntegerDamage() {
        Item item = new Item();
        ItemStack original = new ItemStack(item, 2, 0);
        HighDurabilityDamageNbt.write(original, 65535);

        ItemStack copied = original.copy();
        assertNotSame(original.getTagCompound(), copied.getTagCompound());
        assertEquals(65535, HighDurabilityDamageNbt.read(copied));
        HighDurabilityDamageNbt.write(copied, 32768);
        assertEquals(65535, HighDurabilityDamageNbt.read(original));

        NBTTagCompound persisted = original.writeToNBT(new NBTTagCompound());
        assertEquals(0, persisted.getShort("Damage"));
        assertTrue(
            persisted.getCompoundTag("tag")
                .hasKey(HighDurabilityDamageNbt.REAL_DAMAGE_KEY, 3));
        assertEquals(
            65535,
            persisted.getCompoundTag("tag")
                .getInteger(HighDurabilityDamageNbt.REAL_DAMAGE_KEY));
    }

    @Test
    public void adapterExposesRealDamageWhileNetworkAuxiliaryDataIsSeparate() {
        HighDurabilityItem item = new HighDurabilityItem(76800);
        ItemStack stack = item.createStack(1, 7);
        stack.setItemDamage(65535);

        assertEquals(65535, stack.getItemDamage());
        assertEquals(65535, stack.getItemDamageForDisplay());
        assertEquals(76800, stack.getMaxDamage());
        assertTrue(stack.isItemStackDamageable());
        assertTrue(stack.isItemDamaged());
        assertEquals(7, item.getTransportAux(stack));

        NBTTagCompound persisted = stack.writeToNBT(new NBTTagCompound());
        assertEquals("The vanilla aux field remains metadata, not real damage", 7, persisted.getShort("Damage"));
        NBTTagCompound tag = persisted.getCompoundTag("tag");
        assertNotNull(tag);
        assertEquals(7, tag.getInteger(HighDurabilityItem.AUXILIARY_DATA_KEY));
        assertEquals(65535, tag.getInteger(HighDurabilityDamageNbt.REAL_DAMAGE_KEY));
    }

    @Test
    public void adapterCanRepresentRealDamageAboveShortMax() {
        HighDurabilityItem item = new HighDurabilityItem(120000);
        ItemStack stack = new ItemStack(item, 1, 0);
        stack.setItemDamage(65535);

        assertEquals(65535, stack.getItemDamage());
        assertEquals(120000, stack.getMaxDamage());
        assertEquals(65535.0 / 120000.0, item.getDurabilityForDisplay(stack), 0.000001);
        stack.setItemDamage(65536);
        assertEquals(65536, stack.getItemDamage());
    }

    @Test
    public void splitStackConservesPersistentValuesAndDeepCopiesTags() {
        ItemStack source = new ItemStack(new Item(), 5, 7);
        HighDurabilityDamageNbt.write(source, 268800);
        source.getTagCompound()
            .setString("quality", "fine");
        source.getTagCompound()
            .setBoolean("artifact", true);
        NBTTagCompound extra = new NBTTagCompound();
        extra.setInteger("enchantmentFixture", 3);
        source.getTagCompound()
            .setTag("extra", extra);

        ItemStack split = source.splitStack(2);

        assertEquals(5, source.stackSize + split.stackSize);
        assertEquals(3, source.stackSize);
        assertEquals(2, split.stackSize);
        assertEquals(
            7,
            split.writeToNBT(new NBTTagCompound())
                .getShort("Damage"));
        assertEquals(268800, HighDurabilityDamageNbt.read(source));
        assertEquals(268800, HighDurabilityDamageNbt.read(split));
        assertEquals(source.getTagCompound(), split.getTagCompound());
        assertNotSame(source.getTagCompound(), split.getTagCompound());
        split.getTagCompound()
            .getCompoundTag("extra")
            .setInteger("enchantmentFixture", 9);
        HighDurabilityDamageNbt.write(split, 32768);
        assertEquals(
            3,
            source.getTagCompound()
                .getCompoundTag("extra")
                .getInteger("enchantmentFixture"));
        assertEquals(268800, HighDurabilityDamageNbt.read(source));
    }

    @Test
    public void diagnosticToolRejectsInvalidStackCountsAndAuxiliaryValues() {
        HighDurabilityItem item = new HighDurabilityItem(268800);
        int[] invalidCounts = { -1, 0, 2, 64 };
        for (int count : invalidCounts) {
            try {
                item.createStack(count, 7);
                org.junit.Assert.fail("invalid diagnostic count " + count);
            } catch (IllegalArgumentException expected) {}
        }
        int[] invalidAuxiliary = { -1, 32768, Integer.MAX_VALUE };
        for (int auxiliary : invalidAuxiliary) {
            try {
                item.createStack(1, auxiliary);
                org.junit.Assert.fail("invalid diagnostic auxiliary " + auxiliary);
            } catch (IllegalArgumentException expected) {}
        }
        assertEquals(32767, item.getTransportAux(item.createStack(1, 32767)));
        assertEquals(0, item.getTransportAux(item.createStack(1, 0)));
    }
}
