package com.github.limingzxc.mitenewera.harvest.drop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.function.IntUnaryOperator;

import org.junit.Test;

public final class TallGrassSeedsTest {

    @Test
    public void exactlyOneOfFiveOutcomesDropsASeedWithOneDrawEach() {
        int[] calls = { 0 };
        int hits = 0;
        for (int i = 0; i < 5; i++) {
            final int outcome = i;
            if (TallGrassSeeds.drops(1, true, bound -> {
                assertEquals(5, bound);
                calls[0]++;
                return outcome;
            })) hits++;
            assertEquals(i + 1, calls[0]);
        }
        assertEquals(1, hits);
    }

    @Test
    public void otherSubtypesAndNonPlayerRemovalNeverRoll() {
        IntUnaryOperator forbidden = bound -> { throw new AssertionError("Unexpected seed roll"); };
        for (int subtype = -1; subtype <= 16; subtype++) {
            assertFalse(TallGrassSeeds.drops(subtype, false, forbidden));
            if (subtype != 1) assertFalse(TallGrassSeeds.drops(subtype, true, forbidden));
        }
    }
}
