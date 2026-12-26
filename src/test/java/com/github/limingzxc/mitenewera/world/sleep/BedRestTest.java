package com.github.limingzxc.mitenewera.world.sleep;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;
import com.github.limingzxc.mitenewera.world.sleep.BedRest.Entry;
import com.github.limingzxc.mitenewera.world.sleep.BedRest.Hazard;
import com.github.limingzxc.mitenewera.world.sleep.BedRest.Phase;

public class BedRestTest {

    private final BedRest rest = new BedRest();
    private final EnumSet<Hazard> safe = EnumSet.noneOf(Hazard.class);

    @Test
    public void surv028ReportsOnlyTheFirstFailedConditionAndPreservesState() {
        EnumSet<Hazard> hazards = EnumSet.allOf(Hazard.class);
        assertEquals(Entry.DEAD, rest.enter(false, false, 0, hazards));
        assertEquals(Entry.NOT_SURFACE_WORLD, rest.enter(true, false, 0, hazards));
        assertEquals(Entry.ENEMY_NEARBY, rest.enter(true, true, 0, hazards));
        hazards.remove(Hazard.ENEMY_NEARBY);
        assertEquals(Entry.OUTDOORS, rest.enter(true, true, 0, hazards));
        hazards.remove(Hazard.OUTDOORS);
        assertEquals(Entry.STARVING, rest.enter(true, true, 0, hazards));
        assertEquals(Entry.BLOCKED_ABOVE, rest.enter(true, true, 1, hazards));
        hazards.remove(Hazard.BLOCKED_ABOVE);
        assertEquals(Entry.POISONED, rest.enter(true, true, 1, hazards));
        hazards.remove(Hazard.POISONED);
        assertEquals(Entry.ENEMY_DIGGING, rest.enter(true, true, 1, hazards));
        assertState(false, Phase.AWAKE, 0);
        beginFallingAsleep();
        advance(7);
        assertEquals(Entry.ALREADY_IN_BED, rest.enter(false, false, 0, hazards));
        assertState(true, Phase.FALLING_ASLEEP, 7);
    }

    @Test
    public void surv028OnlyNutritionGatesEntryAndRestDoesNotAutomaticallyStartSleep() {
        assertTrue(FoodMetabolismRules.hasFoodEnergy(6, 0));
        assertEquals(Entry.STARVING, rest.enter(true, true, 0, safe));
        assertTrue(FoodMetabolismRules.isHungry(0));
        assertEquals(Entry.ENTERED, rest.enter(true, true, 1, safe));
        advance(110);
        assertState(true, Phase.AWAKE, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingBedConditionsCannotAuthorizeEntry() {
        rest.enter(true, true, 1, null);
    }

    @Test
    public void surv029OnlyTheHundredthTransitionUpdateCompletesSleep() {
        beginFallingAsleep();
        advance(99);
        rest.requestSleep();
        assertState(true, Phase.FALLING_ASLEEP, 99);
        advance(1);
        assertState(true, Phase.SLEEPING, 110);
        rest.requestSleep();
        rest.updateTransition(true);
        assertState(true, Phase.SLEEPING, 110);
    }

    @Test
    public void surv044CannotSleepAtZeroReturnsToAwakeWithoutLeavingBed() {
        beginFallingAsleep();
        rest.updateTransition(true);
        assertState(true, Phase.AWAKE, 0);
    }

    @Test
    public void surv044CannotSleepWinsEvenOnTheLastTransitionUpdate() {
        beginFallingAsleep();
        advance(99);
        rest.updateTransition(true);
        assertState(true, Phase.WAKING_UP, 99);
        advance(99);
        assertState(true, Phase.AWAKE, 0);
    }

    @Test
    public void surv031GentleWakingCountsDownBeforeBecomingAwakeInBed() {
        beginFallingAsleep();
        advance(100);
        rest.wakeGently();
        assertState(true, Phase.WAKING_UP, 110);
        advance(109);
        assertState(true, Phase.WAKING_UP, 1);
        advance(1);
        assertState(true, Phase.AWAKE, 0);
        rest.leave();
        assertState(false, Phase.AWAKE, 0);
    }

    @Test
    public void reversingAnIncompleteWakeRetainsTransitionProgress() {
        beginFallingAsleep();
        advance(42);
        rest.wakeGently();
        advance(2);
        rest.requestSleep();
        assertState(true, Phase.FALLING_ASLEEP, 40);
        advance(60);
        assertState(true, Phase.SLEEPING, 110);
    }

    @Test
    public void surv031OrdinaryStarvationForcesDepartureDespiteRemainingSatiation() {
        beginFallingAsleep();
        advance(100);
        assertTrue(FoodMetabolismRules.hasFoodEnergy(3, 0));
        assertTrue(rest.ordinaryUpdate(true, 0, safe));
        assertState(false, Phase.AWAKE, 0);
        assertFalse(rest.ordinaryUpdate(true, 0, safe));
    }

    @Test
    public void surv031InvalidBedNearbyEnemyAndDiggingEachForceDeparture() {
        beginFallingAsleep();
        advance(13);
        assertTrue(rest.ordinaryUpdate(false, 1, safe));
        assertState(false, Phase.AWAKE, 0);
        for (Hazard threat : EnumSet.of(Hazard.ENEMY_NEARBY, Hazard.ENEMY_DIGGING)) {
            beginFallingAsleep();
            advance(100);
            assertTrue(rest.ordinaryUpdate(true, 1, EnumSet.of(threat)));
            assertState(false, Phase.AWAKE, 0);
        }
    }

    @Test
    public void surv031OrdinaryUpdateDoesNotRepeatEntryOnlyTests() {
        beginFallingAsleep();
        advance(23);
        EnumSet<Hazard> entryOnly = EnumSet.of(Hazard.OUTDOORS, Hazard.BLOCKED_ABOVE, Hazard.POISONED);
        assertFalse(rest.ordinaryUpdate(true, 1, entryOnly));
        assertState(true, Phase.FALLING_ASLEEP, 23);
    }

    @Test
    public void leavingCancelsProgressAndIgnoresLateSleepAndWakeRequests() {
        beginFallingAsleep();
        advance(51);
        rest.leave();
        rest.requestSleep();
        rest.wakeGently();
        advance(100);
        assertState(false, Phase.AWAKE, 0);
        beginFallingAsleep();
        assertState(true, Phase.FALLING_ASLEEP, 0);
    }

    private void beginFallingAsleep() {
        assertEquals(Entry.ENTERED, rest.enter(true, true, 1, safe));
        rest.requestSleep();
    }

    private void advance(int updates) {
        for (int i = 0; i < updates; i++) {
            rest.updateTransition(false);
        }
    }

    private void assertState(boolean inBed, Phase phase, int counter) {
        assertEquals(inBed, rest.isInBed());
        assertEquals(phase, rest.getPhase());
        assertEquals(counter, rest.getCounter());
    }
}
