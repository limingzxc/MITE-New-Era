package com.github.limingzxc.mitenewera.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.ITransportAuxItem;

public class ItemStackTransportAuxTest {

    @Test
    public void ordinaryItemsKeepVanillaDamageEncoding() {
        Item ordinaryItem = new Item() {

            @Override
            public int getDamage(ItemStack stack) {
                return 0x12345;
            }
        };

        assertEquals(0x12345, ItemStackTransportAux.encodeAuxiliaryData(new ItemStack(ordinaryItem, 1, 9)));
    }

    @Test
    public void optedInItemsCanWriteAuxiliaryDataIndependentOfRealDamage() {
        Item markedItem = new MarkedItem(321);
        ItemStack stack = new ItemStack(markedItem, 1, 12);

        assertEquals(321, ItemStackTransportAux.encodeAuxiliaryData(stack));
    }

    @Test
    public void markedItemValuesOutsideSignedShortFailBeforePacketWrite() {
        Item markedItem = new MarkedItem(Short.MAX_VALUE + 1);
        ItemStack stack = new ItemStack(markedItem, 1, 0);

        assertThrows(IllegalArgumentException.class, () -> ItemStackTransportAux.encodeAuxiliaryData(stack));
    }

    @Test
    public void signedShortBoundariesAreAcceptedForMarkedItems() {
        Item minItem = new MarkedItem(Short.MIN_VALUE);
        Item maxItem = new MarkedItem(Short.MAX_VALUE);

        assertEquals(Short.MIN_VALUE, ItemStackTransportAux.encodeAuxiliaryData(new ItemStack(minItem, 1, 0)));
        assertEquals(Short.MAX_VALUE, ItemStackTransportAux.encodeAuxiliaryData(new ItemStack(maxItem, 1, 0)));
    }

    private static final class MarkedItem extends Item implements ITransportAuxItem {

        private final int auxiliaryData;

        private MarkedItem(int auxiliaryData) {
            this.auxiliaryData = auxiliaryData;
        }

        @Override
        public int getTransportAux(ItemStack stack) {
            return auxiliaryData;
        }
    }
}
