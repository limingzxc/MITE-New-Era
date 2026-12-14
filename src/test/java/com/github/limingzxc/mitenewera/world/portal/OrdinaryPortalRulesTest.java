package com.github.limingzxc.mitenewera.world.portal;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.portal.OrdinaryPortalRules.Contact;
import com.github.limingzxc.mitenewera.world.portal.OrdinaryPortalRules.Step;

public class OrdinaryPortalRulesTest {

    @Test
    public void p1OrdinaryPlayerTriggersOnTheUpdateAfterReachingEighty() {
        int counter = 0;
        for (int update = 1; update <= 80; update++) {
            Step step = OrdinaryPortalRules.step(counter, 0, Contact.ELIGIBLE, true, false);
            assertStep(step, update, 0, false);
            counter = step.getCounter();
        }
        assertStep(OrdinaryPortalRules.step(counter, 0, Contact.ELIGIBLE, true, false), 81, 10, true);
        assertStep(OrdinaryPortalRules.step(81, 0, Contact.ELIGIBLE, true, false), 82, 10, true);
    }

    @Test
    public void p2DisableDamageTriggersOnTheFirstEligibleUpdate() {
        assertStep(OrdinaryPortalRules.step(0, 0, Contact.ELIGIBLE, true, true), 1, 10, true);
    }

    @Test
    public void p3LeavingLosesFourPerUpdateWithoutDroppingBelowZero() {
        Step first = OrdinaryPortalRules.step(9, 0, Contact.OUTSIDE, true, false);
        assertStep(first, 5, 0, false);
        Step second = OrdinaryPortalRules.step(first.getCounter(), 0, Contact.OUTSIDE, true, false);
        assertStep(second, 1, 0, false);
        assertStep(OrdinaryPortalRules.step(second.getCounter(), 0, Contact.OUTSIDE, true, false), 0, 0, false);
        assertStep(OrdinaryPortalRules.step(4, 0, Contact.OUTSIDE, true, false), 0, 0, false);
        assertStep(OrdinaryPortalRules.step(0, 0, Contact.OUTSIDE, true, true), 0, 0, false);
    }

    @Test
    public void p3ReturningAfterOneMissedUpdateNeedsFiveMoreToTrigger() {
        Step step = OrdinaryPortalRules.step(80, 0, Contact.OUTSIDE, true, false);
        assertStep(step, 76, 0, false);
        for (int counter = 77; counter <= 80; counter++) {
            step = OrdinaryPortalRules.step(step.getCounter(), 0, Contact.ELIGIBLE, true, false);
            assertStep(step, counter, 0, false);
        }
        assertStep(OrdinaryPortalRules.step(step.getCounter(), 0, Contact.ELIGIBLE, true, false), 81, 10, true);
    }

    @Test
    public void p4CollidingDuringCooldownRefreshesTenWithoutRearming() {
        assertStep(OrdinaryPortalRules.step(80, 1, Contact.ELIGIBLE, true, false), 80, 10, false);
        Step first = OrdinaryPortalRules.step(0, 0, Contact.ELIGIBLE, true, true);
        assertStep(
            OrdinaryPortalRules.step(first.getCounter(), first.getCooldown(), Contact.ELIGIBLE, true, true),
            1,
            10,
            false);
        assertStep(OrdinaryPortalRules.step(8, 1, Contact.OUTSIDE, true, false), 4, 1, false);
    }

    @Test
    public void p5EitherRidingDirectionBlocksCountingAndCooldownRefresh() {
        assertStep(OrdinaryPortalRules.step(80, 0, Contact.collision(false, false), true, false), 81, 10, true);
        for (Contact blocked : new Contact[] { Contact.collision(true, false), Contact.collision(false, true),
            Contact.collision(true, true) }) {
            assertStep(OrdinaryPortalRules.step(80, 0, blocked, true, false), 80, 0, false);
            assertStep(OrdinaryPortalRules.step(0, 1, blocked, true, true), 0, 1, false);
        }
    }

    @Test
    public void p6ServerSwitchGuardsAccumulationAndBothThresholds() {
        assertStep(OrdinaryPortalRules.step(79, 0, Contact.ELIGIBLE, false, false), 79, 0, false);
        Step closed = OrdinaryPortalRules.step(80, 0, Contact.ELIGIBLE, false, false);
        assertStep(closed, 80, 0, false);
        assertStep(OrdinaryPortalRules.step(0, 0, Contact.ELIGIBLE, false, true), 0, 0, false);
        assertStep(OrdinaryPortalRules.step(closed.getCounter(), 0, Contact.ELIGIBLE, true, false), 81, 10, true);
    }

    @Test
    public void p6CooldownRefreshBelongsToCollisionBeforeTheServerCounterCheck() {
        assertStep(OrdinaryPortalRules.step(80, 1, Contact.ELIGIBLE, false, false), 80, 10, false);
    }

    @Test(expected = IllegalArgumentException.class)
    public void p7NegativeCounterCannotBeUsedAsDwellTime() {
        OrdinaryPortalRules.step(-1, 0, Contact.OUTSIDE, true, false);
    }

    @Test(expected = IllegalArgumentException.class)
    public void p7NegativeCooldownCannotEnableContact() {
        OrdinaryPortalRules.step(80, -1, Contact.ELIGIBLE, true, false);
    }

    @Test(expected = IllegalArgumentException.class)
    public void p7UnknownContactCannotEnableTravel() {
        OrdinaryPortalRules.step(80, 0, null, true, false);
    }

    @Test(expected = IllegalArgumentException.class)
    public void p7CounterIncrementCannotWrapToNegative() {
        OrdinaryPortalRules.step(Integer.MAX_VALUE, 0, Contact.ELIGIBLE, true, false);
    }

    private static void assertStep(Step step, int counter, int cooldown, boolean trigger) {
        assertEquals("counter", counter, step.getCounter());
        assertEquals("cooldown", cooldown, step.getCooldown());
        assertEquals("trigger", trigger, step.shouldTrigger());
    }
}
