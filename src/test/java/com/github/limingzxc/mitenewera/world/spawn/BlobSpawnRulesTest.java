package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.spawn.BlobSpawnRules.Result;

/** F03-11 / WORLD-010, given an already selected Blob candidate. */
public class BlobSpawnRulesTest {

    @Test
    public void allowsBelowLimitWithStone() {
        assertEquals(Result.ELIGIBLE, BlobSpawnRules.evaluate(0, 39, true));
    }

    @Test
    public void allowsLimitWithStone() {
        assertEquals(Result.ELIGIBLE, BlobSpawnRules.evaluate(0, 40, true));
    }

    @Test
    public void rejectsAboveLimitEvenOnBloodMoonNights() {
        // Moon phase is deliberately absent from the inputs. The same limit applies every night.
        assertEquals(Result.REJECTED, BlobSpawnRules.evaluate(0, 41, true));
        assertEquals(Result.REJECTED, BlobSpawnRules.evaluate(0, 64, true));
    }

    @Test
    public void requiresStoneBelowAndAtLimit() {
        assertEquals(Result.REJECTED, BlobSpawnRules.evaluate(0, 39, false));
        assertEquals(Result.REJECTED, BlobSpawnRules.evaluate(0, 40, false));
    }

    @Test
    public void rejectsAboveLimitWithoutStone() {
        assertEquals(Result.REJECTED, BlobSpawnRules.evaluate(0, 41, false));
    }

    @Test
    public void otherDimensionsAreNotApplicable() {
        for (int dimension : new int[] { -1, 1, 7 }) {
            assertEquals(Result.NOT_APPLICABLE, BlobSpawnRules.evaluate(dimension, 40, true));
            assertEquals(Result.NOT_APPLICABLE, BlobSpawnRules.evaluate(dimension, 41, false));
        }
    }
}
