package com.github.limingzxc.mitenewera.harvest.drop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.OrdinaryReason;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.SpecialDrop;

public class GravelMetadataTest {

    @Test
    public void onlyNetherGravelIsPortableAndTheRoadMarkerCannotBePlaced() {
        for (int metadata = 0; metadata < 16; metadata++) {
            assertEquals(metadata == 2 ? 2 : 0, GravelMetadata.portable(metadata));
        }
        for (int invalid : new int[] { -1, 16, 18, Short.MAX_VALUE, Integer.MAX_VALUE }) {
            assertEquals(0, GravelMetadata.portable(invalid));
        }
    }

    @Test
    public void onlyTheNetherMarkerSubstitutesGoldRegardlessOfWorld() {
        for (int metadata = 0; metadata < 16; metadata++) {
            if (metadata == 1) continue;
            Queue<Integer> draws = new ArrayDeque<>(Arrays.asList(0, 0, 1));
            assertEquals(
                metadata == 2 ? SpecialDrop.GOLD_NUGGET : SpecialDrop.COPPER_NUGGET,
                GravelMetadata.harvest(metadata, 0, bound -> draws.remove())
                    .getSpecialDrop());
        }
    }

    @Test
    public void roadAndRejectedFactsConsumeNoDraws() {
        GravelDropRules.RandomSource forbidden = bound -> {
            throw new AssertionError("Unexpected selection roll " + bound);
        };
        assertEquals(
            OrdinaryReason.VILLAGE_ROAD,
            GravelMetadata.harvest(1, 4, forbidden)
                .getOrdinaryReason());
        assertThrows(IllegalArgumentException.class, () -> GravelMetadata.harvest(2, -1, forbidden));
        assertThrows(IllegalArgumentException.class, () -> GravelMetadata.harvest(16, 0, forbidden));
    }
}
