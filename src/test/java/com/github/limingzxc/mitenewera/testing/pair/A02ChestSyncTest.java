package com.github.limingzxc.mitenewera.testing.pair;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class A02ChestSyncTest {

    private final A02ChestSync sync = new A02ChestSync();

    @Test
    public void initialEmptySlotWaitsForTheFirstExactSample() {
        assertFalse(sync.ready(0, true, sample -> false, false));
        assertTrue(sync.ready(0, false, sample -> sample == 0, false));
    }

    @Test
    public void openTwoBeforeSlotUpdateDoesNotClickTheReturnedSample() {
        assertFalse(sync.ready(2, false, sample -> sample == 1, false));
        assertTrue(sync.ready(2, false, sample -> sample == 2, false));
    }

    @Test
    public void onlyTheImmediatelyPreviousIntactStackCanWaitAfterTheFirstClick() {
        assertThrows(AssertionError.class, () -> sync.ready(0, false, sample -> sample == 1, false));
        assertThrows(AssertionError.class, () -> sync.ready(2, true, sample -> false, false));
        assertThrows(AssertionError.class, () -> sync.ready(2, false, sample -> sample == 0, false));
        assertThrows(AssertionError.class, () -> sync.ready(2, false, sample -> sample == 3, false));
        assertThrows(AssertionError.class, () -> sync.ready(2, false, sample -> false, false));
    }

    @Test
    public void extraStackFailsEvenWhileTheSlotUpdateIsPending() {
        assertThrows(AssertionError.class, () -> sync.ready(0, true, sample -> false, true));
        assertThrows(AssertionError.class, () -> sync.ready(2, false, sample -> sample == 1, true));
        assertThrows(AssertionError.class, () -> sync.ready(2, false, sample -> sample == 2, true));
    }

    @Test
    public void eachSampleGetsOneBoundedWaitAndTheNextStaleTickFails() {
        for (int i = 0; i < A02ChestSync.MAX_WAIT_TICKS; i++) {
            assertFalse(sync.ready(0, true, sample -> false, false));
        }
        assertTrue(sync.ready(0, false, sample -> sample == 0, false));
        for (int i = 0; i < A02ChestSync.MAX_WAIT_TICKS; i++) {
            assertFalse(sync.ready(1, false, sample -> sample == 0, false));
        }
        assertThrows(AssertionError.class, () -> sync.ready(1, false, sample -> sample == 0, false));
    }
}
