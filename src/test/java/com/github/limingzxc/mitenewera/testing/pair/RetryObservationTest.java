package com.github.limingzxc.mitenewera.testing.pair;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RetryObservationTest {

    private final RetryObservation observation = new RetryObservation();
    private final Object player = new Object();

    @Test
    public void laterPushDoesNotRestartTheObservation() {
        observation.tick(player, 1);
        for (int i = 0; i < 19; i++) observation.tick(player, 0);
        observation.tick(player, 1);
        observation.applied(player, 1);
        for (int i = 0; i < 40; i++) observation.tick(player, 0);
        observation.applied(player, 1);
        assertNull(observation.evidence());
        observation.tick(player, 0);
        assertTrue(
            observation.evidence()
                .contains("requests=2 lastRequest=21 appliedAt=21 observedTicks=41"));
    }

    @Test
    public void requestsAfterSuccessAndPlayerChangesAreRejected() {
        observation.tick(player, 1);
        observation.applied(player, 1);
        assertThrows(AssertionError.class, () -> observation.tick(player, 1));
        assertThrows(AssertionError.class, () -> observation.tick(new Object(), 0));
    }

    @Test
    public void successfulFirstRequestCannotProveRetryBehavior() {
        observation.tick(player, 1);
        observation.applied(player, 1);
        for (int i = 0; i < 41; i++) observation.tick(player, 0);
        assertThrows(AssertionError.class, observation::evidence);
    }

    @Test
    public void unsolicitedRepliesAndEarlyRetriesAreRejected() {
        assertThrows(AssertionError.class, () -> observation.applied(player, 1));
        observation.tick(player, 1);
        assertThrows(AssertionError.class, () -> observation.applied(player, 2));
        assertThrows(AssertionError.class, () -> observation.tick(player, 1));
    }
}
