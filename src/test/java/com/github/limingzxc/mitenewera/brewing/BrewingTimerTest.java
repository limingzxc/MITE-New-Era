package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.github.limingzxc.mitenewera.brewing.BrewingTimer.Inputs;
import com.github.limingzxc.mitenewera.brewing.BrewingTimer.Status;

public class BrewingTimerTest {

    private static final Inputs FIRST = new Inputs(17, true, true, false, false);
    private static final Inputs ALL = new Inputs(17, true, true, true, true);

    @Test
    public void startRequiresValidIngredientAndAtLeastOneOfThreeEligibleBottles() {
        for (boolean valid : new boolean[] { false, true }) {
            for (int mask = 0; mask < 8; mask++) {
                Inputs inputs = new Inputs(17, valid, (mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0);
                BrewingTimer timer = BrewingTimer.start(inputs);
                if (valid && mask != 0) {
                    assertTimer(timer, Status.BREWING, 400);
                } else {
                    assertTimer(timer, Status.IDLE, 0);
                    assertTimer(timer.tick(ALL), Status.IDLE, 0);
                }
            }
        }
    }

    @Test
    public void threeBottlesShareOneCompletionOnTheFourHundredthTick() {
        BrewingTimer timer = BrewingTimer.start(ALL);
        for (int tick = 1; tick <= 399; tick++) {
            timer = timer.tick(ALL);
            assertTimer(timer, Status.BREWING, 400 - tick);
        }
        timer = timer.tick(ALL);
        assertTimer(timer, Status.COMPLETED, 0);
        for (int tick = 0; tick < 401; tick++) {
            timer = timer.tick(ALL);
            assertTimer(timer, Status.IDLE, 0);
        }
    }

    @Test
    public void eligibleBottleMayChangeWhileIngredientIdStaysTheSame() {
        Inputs third = new Inputs(17, true, false, false, true);
        BrewingTimer timer = BrewingTimer.start(FIRST);
        for (int tick = 1; tick < 400; tick++) {
            timer = timer.tick(tick < 200 ? FIRST : third);
            assertTimer(timer, Status.BREWING, 400 - tick);
        }
        assertTimer(timer.tick(FIRST), Status.COMPLETED, 0);
    }

    @Test
    public void invalidIngredientCancelsEvenWithEligibleBottles() {
        assertCancellation(new Inputs(17, false, true, true, true));
    }

    @Test
    public void losingTheLastEligibleBottleCancels() {
        assertCancellation(new Inputs(17, true, false, false, false));
    }

    @Test
    public void anotherValidIngredientCannotInheritProgress() {
        assertCancellation(new Inputs(18, true, true, false, false));
    }

    private static void assertCancellation(Inputs changed) {
        for (int failureTick : new int[] { 1, 200, 400 }) {
            BrewingTimer timer = BrewingTimer.start(FIRST);
            for (int tick = 1; tick < failureTick; tick++) {
                timer = timer.tick(FIRST);
            }
            assertTimer(timer, Status.BREWING, 401 - failureTick);
            timer = timer.tick(changed);
            assertTimer(timer, Status.CANCELLED, 0);
            assertTimer(timer.tick(FIRST), Status.IDLE, 0);
            assertTimer(BrewingTimer.start(FIRST), Status.BREWING, 400);
        }
    }

    private static void assertTimer(BrewingTimer timer, Status status, int remaining) {
        assertEquals(status, timer.getStatus());
        assertEquals(remaining, timer.getRemainingTicks());
    }
}
