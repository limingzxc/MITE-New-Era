package com.github.limingzxc.mitenewera.world.time;

import static com.github.limingzxc.mitenewera.world.time.ChunkSaveRules.needsSave;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Forwarding;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Plan;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.World;

public class ChunkSaveRulesTest {

    @Test
    public void emptyBeatsModificationAndModificationBeatsEntityFilters() {
        assertFalse(needsSave(true, true, true, 800, 800, true, true, 1));
        assertTrue(needsSave(false, true, false, 800, 0, false, false, 800));
    }

    @Test
    public void pendingMarkerAcceptsNegativeDifferenceAndNinetyNineButNotOneHundred() {
        for (long age : new long[] { 901, 1000, 1001, Long.MAX_VALUE }) {
            assertTrue(needsSave(false, false, true, 1000, age, false, false, 1000));
            assertFalse(needsSave(false, false, false, 1000, age, false, false, 1000));
        }
        assertFalse(needsSave(false, false, true, 1000, 900, true, false, 1));
        assertTrue(needsSave(false, false, true, 1000, 900, false, true, 400));
    }

    @Test
    public void aLongReplayStaysPendingAcrossTheLastShortPass() {
        Plan first = ChunkCatchUpRules.plan(World.OTHER_DIMENSION, Forwarding.ENABLED, 100, 4200, 5);
        boolean pending = first.markForSave();
        assertTrue(pending);
        assertFalse(needsSave(false, false, pending, 4200, first.getLastAgeAfterPass(), false, false, 0));
        Plan tail = ChunkCatchUpRules
            .plan(World.OTHER_DIMENSION, Forwarding.ENABLED, first.getLastAgeAfterPass(), 4200, 5);
        assertFalse(tail.markForSave());
        assertTrue(
            needsSave(false, false, pending || tail.markForSave(), 4200, tail.getLastAgeAfterPass(), false, false, 0));
    }

    @Test
    public void forceRequiresWritableEntityAndDifferentAgeEvenAfterRewind() {
        assertFalse(needsSave(false, false, false, 10, 0, true, true, 10));
        assertTrue(needsSave(false, false, false, 10, 0, true, true, 11));
        assertTrue(needsSave(false, false, false, 10, 0, true, true, 9));
        assertFalse(needsSave(false, false, false, 10, 0, true, false, 9));
        assertFalse(needsSave(false, false, false, 10, 0, false, true, 11));
    }

    @Test
    public void normalSaveNeedsSixHundredTicksWithoutAdditionOverflow() {
        long now = Long.MAX_VALUE;
        assertFalse(needsSave(false, false, false, now, 0, false, true, now - 599));
        assertTrue(needsSave(false, false, false, now, 0, false, true, now - 600));
        assertFalse(needsSave(false, false, false, now, 0, false, false, now - 600));
        assertFalse(needsSave(false, false, false, 0, 0, false, true, now));
    }

    @Test
    public void invalidAgesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> needsSave(false, false, true, -1, 0, false, false, 0));
        assertThrows(IllegalArgumentException.class, () -> needsSave(false, false, true, 0, -1, false, false, 0));
        assertThrows(IllegalArgumentException.class, () -> needsSave(false, false, true, 0, 0, false, false, -1));
    }
}
