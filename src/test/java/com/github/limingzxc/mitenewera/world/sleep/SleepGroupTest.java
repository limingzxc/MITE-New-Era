package com.github.limingzxc.mitenewera.world.sleep;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.EnumSet;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.sleep.BedRest.Phase;
import com.github.limingzxc.mitenewera.world.sleep.SleepGroup.Decision;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

public class SleepGroupTest {

    @Test
    public void adjustedWindowDoesNotReadTheVanillaDaylightClock() {
        for (int age : new int[] { 14000, 14999, 22000, 23999, 0 }) {
            Player player = new Player().inBed();
            assertEquals(Decision.INELIGIBLE, at(age, player));
            assertEquals(Phase.AWAKE, player.rest.getPhase());
        }
        for (int age : new int[] { 15000, 17999, 18000, 21999 }) {
            Player player = new Player().inBed();
            assertEquals(Decision.WAITING_FOR_SLEEP, at(age, player));
            assertEquals(Phase.FALLING_ASLEEP, player.rest.getPhase());
        }
    }

    @Test
    public void bloodMoonAndTournamentVetoTheWholeGroupButBlueMoonDoesNot() {
        Player player = new Player().inBed();
        assertEquals(Decision.INELIGIBLE, at(31 * 24000 + 18000, player));
        assertEquals(Decision.INELIGIBLE, SleepGroup.coordinate(clock(15000), true, true, Arrays.asList(player)));
        assertEquals(Phase.AWAKE, player.rest.getPhase());
        assertEquals(Decision.WAITING_FOR_SLEEP, at(127 * 24000 + 18000, player));
    }

    @Test
    public void groupDoesNotBeginOrAdvanceUntilEveryoneQualifies() {
        Player first = new Player().inBed();
        Player last = new Player();
        assertEquals(Decision.INELIGIBLE, at(15000, first, last));
        assertEquals(Phase.AWAKE, first.rest.getPhase());
        last.inBed();
        assertEquals(Decision.WAITING_FOR_SLEEP, at(15000, first, last));
        first.finishTransition();
        last.rest.updateTransition(true);
        assertEquals(Decision.WAITING_FOR_SLEEP, at(15100, first, last));
        assertEquals(Phase.SLEEPING, first.rest.getPhase());
        last.finishTransition();
        assertEquals(Decision.READY, at(15200, first, last));
        last.rest.leave();
        assertEquals(Decision.INELIGIBLE, at(15201, first, last));
        assertEquals(Phase.WAKING_UP, first.rest.getPhase());
        assertTrue(first.rest.isInBed());
    }

    @Test
    public void crossingTheMorningCutoffReversesPendingSleepWithoutLeavingBed() {
        Player player = new Player().inBed();
        assertEquals(Decision.WAITING_FOR_SLEEP, at(21999, player));
        player.rest.updateTransition(false);
        assertEquals(Decision.INELIGIBLE, at(22000, player));
        assertEquals(Phase.WAKING_UP, player.rest.getPhase());
        for (int i = 0; i < 100; i++) player.rest.updateTransition(false);
        assertEquals(Phase.AWAKE, player.rest.getPhase());
        assertTrue(player.rest.isInBed());
    }

    @Test
    public void deadGhostAndExemptPlayersNeitherBlockNorSatisfyTheQuorum() {
        Player dead = new Player();
        dead.alive = false;
        Player ghost = new Player().inBed();
        ghost.ghost = true;
        Player exempt = new Player();
        exempt.exempt = true;
        assertEquals(Decision.INELIGIBLE, at(15000));
        assertEquals(Decision.INELIGIBLE, at(15000, dead, ghost, exempt));
        Player player = new Player().inBed();
        assertEquals(Decision.WAITING_FOR_SLEEP, at(15000, dead, ghost, player, exempt));
        player.finishTransition();
        assertEquals(Decision.READY, at(15100, dead, ghost, player, exempt));
        assertEquals(Phase.AWAKE, ghost.rest.getPhase());
    }

    @Test
    public void disabledCycleWakesSleepersWithoutRemovingThemFromBed() {
        Player player = new Player().inBed();
        at(15000, player);
        player.finishTransition();
        assertEquals(Decision.WAKING_UP, SleepGroup.coordinate(clock(15100), false, false, Arrays.asList(player)));
        player.rest.updateTransition(false);
        assertEquals(Decision.WAKING_UP, SleepGroup.coordinate(clock(15100), false, false, Arrays.asList(player)));
        assertEquals(109, player.rest.getCounter());
        assertTrue(player.rest.isInBed());
        assertEquals(Phase.WAKING_UP, player.rest.getPhase());
    }

    @Test
    public void repeatedRequestsDoNotTrapAnInsomniacInTheTransition() {
        Player player = new Player().inBed();
        at(15000, player);
        for (int i = 0; i < 5; i++) player.rest.updateTransition(false);
        player.rest.updateTransition(true);
        for (int i = 0; i < 5; i++) {
            at(15006 + i, player);
            player.rest.updateTransition(true);
        }
        assertEquals(Phase.AWAKE, player.rest.getPhase());
        assertEquals(0, player.rest.getCounter());
    }

    @Test(expected = IllegalArgumentException.class)
    public void malformedTimeDoesNotAuthorizeSleep() {
        at(-7000, new Player().inBed());
    }

    private static Decision at(long age, Player... players) {
        return SleepGroup.coordinate(clock(age), false, true, Arrays.asList(players));
    }

    private static WorldClockSnapshot clock(long age) {
        return new WorldClockSnapshot(age, 0, 0);
    }

    static class Player implements SleepGroup.Player {

        final BedRest rest = new BedRest();
        boolean alive = true;
        boolean ghost;
        boolean exempt;

        Player inBed() {
            assertEquals(BedRest.Entry.ENTERED, rest.enter(true, true, 6, EnumSet.noneOf(BedRest.Hazard.class)));
            return this;
        }

        void finishTransition() {
            for (int i = 0; i < 100; i++) rest.updateTransition(false);
            assertEquals(Phase.SLEEPING, rest.getPhase());
        }

        @Override
        public BedRest rest() {
            return rest;
        }

        @Override
        public boolean isAlive() {
            return alive;
        }

        @Override
        public boolean isGhost() {
            return ghost;
        }

        @Override
        public boolean isExempt() {
            return exempt;
        }
    }
}
