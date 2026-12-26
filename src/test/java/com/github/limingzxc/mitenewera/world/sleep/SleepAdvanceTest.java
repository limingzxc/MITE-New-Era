package com.github.limingzxc.mitenewera.world.sleep;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;
import com.github.limingzxc.mitenewera.player.metabolism.FoodRecoveryRules;
import com.github.limingzxc.mitenewera.world.sleep.SleepAdvance.Result;
import com.github.limingzxc.mitenewera.world.sleep.SleepAdvance.Stop;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

public class SleepAdvanceTest {

    private final Rolls rolls = new Rolls();
    private final Raid raid = new Raid();

    @Test
    public void sunriseUsesAdjustedTimeAndCommitsAgeOnceAcrossMidnight() {
        for (int age : new int[] { 15000, 17999, 18000, 21999 }) {
            List<Long> refreshes = new ArrayList<>();
            Player player = new Player();
            Result result = SleepAdvance.untilSunrise(
                new WorldClockSnapshot(age, 99, 0),
                false,
                true,
                Arrays.asList(player),
                rolls,
                raid,
                refreshes::add);
            check(result, 23000 - age, Stop.COMPLETED);
            assertEquals(Arrays.asList(23000L), refreshes);
            assertEquals(23000 - age, player.updates);
        }
    }

    @Test
    public void stoppedOrIneligibleGroupCannotCommitRequestedTime() {
        Player player = new Player();
        List<Long> refreshes = new ArrayList<>();
        check(
            SleepAdvance.untilSunrise(
                new WorldClockSnapshot(22000, 0, 0),
                false,
                true,
                Arrays.asList(player),
                rolls,
                raid,
                refreshes::add),
            0,
            Stop.INTERRUPTED);
        assertEquals(0, player.updates);
        assertTrue(refreshes.isEmpty());
        player = new Player();
        rolls.hit = 17;
        raid.found = true;
        check(
            SleepAdvance.untilSunrise(
                new WorldClockSnapshot(39000, 0, 0),
                false,
                true,
                Arrays.asList(player),
                rolls,
                raid,
                refreshes::add),
            17,
            Stop.RAID);
        assertEquals(Arrays.asList(39017L), refreshes);
    }

    @Test
    public void interruptionAtTheClearingBoundaryCommitsOnlyTicksAlreadySlept() {
        for (int duration : new int[] { 999, 1000 }) {
            Player player = new Player();
            List<Long> refreshes = new ArrayList<>();
            rolls.hit = rolls.calls + duration;
            raid.found = true;
            Result result = SleepAdvance.untilSunrise(
                new WorldClockSnapshot(15000, 0, 0),
                false,
                true,
                Arrays.asList(player),
                rolls,
                raid,
                refreshes::add);
            check(result, duration, Stop.RAID);
            assertEquals(Arrays.asList(15000L + duration), refreshes);
            assertEquals(duration, player.updates);
            assertEquals(duration == 999 ? 0 : 1, player.clears);
            assertEquals(0, player.awards);
            assertEquals(BedRest.Phase.WAKING_UP, player.rest.getPhase());
        }
    }

    @Test
    public void pc019UsesActualFoodUpdatesToClearAtOneThousand() {
        for (int duration : new int[] { 999, 1000 }) {
            Player player = new Player();
            check(run(duration, player), duration, Stop.COMPLETED);
            assertEquals(duration, player.updates);
            assertEquals(duration == 999 ? 0 : 1, player.clears);
            assertEquals(0, player.awards);
            assertTrue(player.rest.isInBed());
            assertEquals(BedRest.Phase.WAKING_UP, player.rest.getPhase());
        }
        assertEquals(1999, rolls.calls);
        assertEquals(0, raid.existing);
    }

    @Test
    public void onlyUninterruptedSixThousandTicksAwardWellRested() {
        for (int duration : new int[] { 5999, 6000, 6001 }) {
            Player player = new Player();
            check(run(duration, player), duration, Stop.COMPLETED);
            assertEquals(duration < 6000 ? 0 : 1, player.awards);
            assertEquals(1, player.clears);
        }
    }

    @Test
    public void existingReachableMobOnTheLastTickStillPreventsAward() {
        Player player = new Player();
        rolls.hit = 6000;
        raid.found = true;
        check(run(6000, player), 6000, Stop.RAID);
        assertEquals(6000, player.updates);
        assertEquals(1, player.clears);
        assertEquals(0, player.awards);
        assertEquals(1, raid.existing);
        assertEquals(0, raid.spawn);
    }

    @Test
    public void failedPathDoesNotInterruptAndSpawnIsOnlyTheFallback() {
        rolls.hit = 1;
        check(run(3, new Player()), 3, Stop.COMPLETED);
        assertEquals(1, raid.existing);
        assertEquals(1, raid.spawn);
        rolls.hit = 5;
        raid.spawned = true;
        Player first = new Player();
        Player second = new Player();
        check(run(6000, first, second), 2, Stop.RAID);
        assertEquals(2, first.updates);
        assertEquals(2, second.updates);
        assertEquals(5, rolls.calls);
        assertEquals(2, raid.existing);
        assertEquals(2, raid.spawn);
        assertEquals(0, first.clears);
    }

    @Test
    public void leavingDuringAFailedSearchInvalidatesTheFinalTickAwardAndSpawnFallback() {
        Player first = new Player();
        Player second = new Player();
        rolls.hit = 6000;
        raid.onSearch = first.rest::leave;
        check(run(6000, first, second), 6000, Stop.INTERRUPTED);
        assertEquals(0, second.awards);
        assertEquals(0, raid.spawn);
        assertEquals(0, first.clears);
        assertEquals(1, second.clears);
    }

    @Test
    public void failedSpawnThatWakesAPlayerDoesNotCostAnotherTick() {
        Player player = new Player();
        rolls.hit = 2;
        raid.onSpawn = player.rest::wakeGently;
        check(run(6000, player), 2, Stop.INTERRUPTED);
        assertEquals(2, player.updates);
    }

    @Test
    public void exhaustionEndsTheGroupAndOnlyPlayersStillInBedAreCleared() {
        Player first = new Player();
        first.exhaustAt = 1000;
        Player second = new Player();
        check(run(6000, first, second), 1000, Stop.EXHAUSTED);
        assertFalse(first.rest.isInBed());
        assertEquals(0, first.clears);
        assertEquals(1000, second.updates);
        assertTrue(second.rest.isInBed());
        assertEquals(1, second.clears);
        assertEquals(0, second.awards);
        assertEquals(999, rolls.calls);
    }

    @Test
    public void wakingOrDyingStopsBeforeAnyFurtherFoodOrRaid() {
        for (boolean death : new boolean[] { false, true }) {
            Player player = new Player() {

                @Override
                public void updateFood() {
                    super.updateFood();
                    if (updates == 4) {
                        if (death) alive = false;
                        else rest.wakeGently();
                    }
                }
            };
            check(run(6000, player), 4, Stop.INTERRUPTED);
            assertEquals(4, player.updates);
            assertEquals(0, player.clears);
        }
        assertEquals(6, rolls.calls);
    }

    @Test
    public void excludedPlayersDoNotConsumeFoodOrReceiveRewards() {
        Player dead = new Player();
        dead.alive = false;
        Player ghost = new Player();
        ghost.ghost = true;
        Player exempt = new Player();
        exempt.exempt = true;
        check(run(1, dead, ghost, exempt), 0, Stop.INTERRUPTED);
        Player active = new Player();
        check(run(6000, dead, ghost, exempt, active), 6000, Stop.COMPLETED);
        assertEquals(6000, active.updates);
        assertEquals(1, active.awards);
        for (Player ignored : Arrays.asList(dead, ghost, exempt)) {
            assertEquals(0, ignored.updates + ignored.clears + ignored.awards);
            assertEquals(BedRest.Phase.SLEEPING, ignored.rest.getPhase());
        }
    }

    @Test
    public void missingOrDuplicateParticipantsAndInvalidRequestsDoNoWork() {
        Player player = new Player();
        assertThrows(IllegalArgumentException.class, () -> run(-1, player));
        assertThrows(IllegalArgumentException.class, () -> run(1, player, player));
        assertThrows(IllegalArgumentException.class, () -> run(1, player, null));
        check(run(0, player), 0, Stop.COMPLETED);
        assertEquals(BedRest.Phase.SLEEPING, player.rest.getPhase());
        Player awake = new Player();
        awake.rest.leave();
        check(run(1000, player, awake), 0, Stop.INTERRUPTED);
        assertEquals(0, player.updates + awake.updates + rolls.calls);
    }

    @Test
    public void surv031StarvationStillRunsWithoutExhaustionWhenSatiationRemains() {
        Metabolism player = new Metabolism();
        player.s = 3;
        player.n = 0;
        player.starve = .999f;
        check(run(1, player), 1, Stop.COMPLETED);
        assertEquals(1, player.damage);
        assertTrue(player.rest.isInBed());
        assertEquals(3, player.s);
    }

    @Test
    public void hitListSurchargeFollowsTheExchangeAndCanOnlyPayOnNextTick() {
        Metabolism player = new Metabolism();
        player.hunger = 3.97f;
        player.onHitList = true;
        check(run(2, player), 2, Stop.COMPLETED);
        assertEquals(6, player.firstS);
        assertEquals(4.012f, player.firstHunger, .00001f);
        assertEquals(5, player.s);
        assertEquals(.054f, player.hunger, .00001f);
    }

    private Result run(int duration, Player... roster) {
        return SleepAdvance.run(duration, Arrays.asList(roster), rolls, raid);
    }

    private static void check(Result result, int ticks, Stop stop) {
        assertEquals(ticks, result.getTicks());
        assertEquals(stop, result.getStop());
    }

    private static final class Rolls extends Random {

        int hit;
        int calls;

        @Override
        public int nextInt(int bound) {
            assertEquals(1000, bound);
            return ++calls == hit ? 0 : 999;
        }
    }

    private static final class Raid implements SleepAdvance.Raid {

        int existing;
        int spawn;
        boolean found;
        boolean spawned;
        Runnable onSearch;
        Runnable onSpawn;

        @Override
        public boolean tryExisting() {
            existing++;
            if (onSearch != null) onSearch.run();
            return found;
        }

        @Override
        public boolean trySpawn() {
            spawn++;
            if (onSpawn != null) onSpawn.run();
            assertEquals(existing, spawn);
            return spawned;
        }
    }

    private static class Player extends SleepGroupTest.Player implements SleepAdvance.Sleeper {

        int updates;
        int clears;
        int awards;
        int exhaustAt;
        int s = 6;
        int n = 6;

        Player() {
            inBed();
            rest.requestSleep();
            finishTransition();
        }

        @Override
        public void updateFood() {
            if (++updates == exhaustAt) {
                s = 0;
                n = 0;
            }
        }

        @Override
        public int satiation() {
            return s;
        }

        @Override
        public int nutrition() {
            return n;
        }

        @Override
        public void clearEffects() {
            clears++;
        }

        @Override
        public void grantWellRested() {
            awards++;
        }
    }

    private static final class Metabolism extends Player {

        float hunger;
        float nutritionOnly;
        float starve;
        int damage;
        boolean onHitList;
        int firstS;
        float firstHunger;

        @Override
        public void updateFood() {
            FoodMetabolismRules.HungerStep exchange = FoodMetabolismRules
                .stepHunger(s, n, hunger, nutritionOnly, 1, 1, false, false, false);
            s = exchange.getSatiation();
            n = exchange.getNutrition();
            FoodRecoveryRules.RecoveryStep recovery = FoodRecoveryRules.step(
                new FoodRecoveryRules.State(
                    n,
                    exchange.getHunger(),
                    exchange.getNutritionOnlyHunger(),
                    0,
                    starve,
                    6,
                    6),
                new FoodRecoveryRules.Context(true, onHitList, false, true, 0, 3, 1, false, false));
            damage += recovery.getStarvationDamageRequest();
            hunger = recovery.getHunger();
            starve = recovery.getStarveProgress();
            nutritionOnly = recovery.getNutritionOnlyHunger();
            if (++updates == 1) {
                firstS = s;
                firstHunger = hunger;
            }
        }
    }
}
