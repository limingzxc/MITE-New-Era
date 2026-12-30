package com.github.limingzxc.mitenewera.content;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GravelItemMetadataTest {

    @Test
    public void sourcedWorldStatesProduceOnlyTheTwoItemForms() {
        assertEquals(0, GravelItemMetadata.itemMetadata(0));
        assertEquals(0, GravelItemMetadata.itemMetadata(1));
        assertEquals(2, GravelItemMetadata.itemMetadata(2));
    }

    @Test
    public void unsupportedMetadataDoesNotCreateRoadsOrAliasNetherGravel() {
        for (int metadata : new int[] { Integer.MIN_VALUE, -1, 3, 4, 10, 15, 16, 18, 32767, Integer.MAX_VALUE }) {
            assertEquals("Unsupported gravel metadata " + metadata, 0, GravelItemMetadata.itemMetadata(metadata));
        }
    }

    @Test
    public void repeatedItemConversionPreservesTheChosenItemForm() {
        for (int metadata = 0; metadata <= 15; metadata++) {
            int itemMetadata = GravelItemMetadata.itemMetadata(metadata);
            assertEquals(itemMetadata, GravelItemMetadata.itemMetadata(itemMetadata));
        }
    }
}
