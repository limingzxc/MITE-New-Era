package com.github.limingzxc.mitenewera.world.sleep;

import java.util.List;
import java.util.Random;
import java.util.function.LongConsumer;

import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;
import com.github.limingzxc.mitenewera.world.time.WorldClockRules;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** SURV-030/031. Run only after the group is ready. Clock and weather belong to the calling world. */
public final class SleepAdvance {

    private SleepAdvance() {}

    public interface Sleeper extends SleepGroup.Player {

        /** Perform one complete FoodStats update on this player's authoritative state. */
        void updateFood();

        int satiation();

        int nutrition();

        void clearEffects();

        void grantWellRested();
    }

    /** DIFF-W-129. A successful attempt means an attacker actually reached a sleeper. */
    public interface Raid {

        boolean tryExisting();

        boolean trySpawn();
    }

    public enum Stop {
        COMPLETED,
        EXHAUSTED,
        INTERRUPTED,
        RAID
    }

    public static final class Result {

        private final int ticks;
        private final Stop stop;

        private Result(int ticks, Stop stop) {
            this.ticks = ticks;
            this.stop = stop;
        }

        /** Advance total age by this amount even on interruption, then recompute weather. */
        public int getTicks() {
            return ticks;
        }

        public Stop getStop() {
            return stop;
        }
    }

    /**
     * Local policy: use the adjusted 5000 boundary as sunrise.
     * The world owner receives the absolute age once and must refresh weather at that age.
     */
    public static Result untilSunrise(WorldClockSnapshot clock, boolean tournament, boolean daylightCycle,
        List<? extends Sleeper> roster, Random random, Raid raid, LongConsumer advanceAndRefreshWeather) {
        if (advanceAndRefreshWeather == null || random == null || raid == null) {
            throw new IllegalArgumentException("World and raid callbacks are required");
        }
        if (SleepGroup.coordinate(clock, tournament, daylightCycle, roster) != SleepGroup.Decision.READY) {
            return new Result(0, Stop.INTERRUPTED);
        }
        int remaining = 5000 - clock.getAdjustedTimeOfDay();
        if (remaining < 0) remaining += (int) WorldClockRules.TICKS_PER_DAY;
        if (clock.getRawAge() > Long.MAX_VALUE - remaining) {
            throw new IllegalArgumentException("Sunrise exceeds the world clock range");
        }
        Result result = run(remaining, roster, random, raid);
        if (result.ticks > 0) advanceAndRefreshWeather.accept(clock.getRawAge() + result.ticks);
        return result;
    }

    /**
     * Isolated simulation with a caller-supplied duration (including PC-019's independent 999/1000 cases).
     * The roster is fixed for one synchronous run. Finish the current food pass before testing interruption,
     * so all participating players account for the same number of elapsed ticks.
     */
    static Result run(int requested, List<? extends Sleeper> roster, Random random, Raid raid) {
        if (requested < 0 || random == null || raid == null) {
            throw new IllegalArgumentException("Sleep duration, random source and raid checks are required");
        }
        List<? extends Sleeper> group = SleepGroup.participants(roster);
        if (group.isEmpty() || !allSleeping(group)) return new Result(0, Stop.INTERRUPTED);
        int elapsed = 0;
        Stop stop = Stop.COMPLETED;
        while (elapsed < requested) {
            for (Sleeper player : group) {
                if (!SleepGroup.participates(player)) continue;
                player.updateFood();
                if (SleepGroup.participates(player)
                    && !FoodMetabolismRules.hasFoodEnergy(player.satiation(), player.nutrition())) {
                    player.rest()
                        .leave();
                    stop = Stop.EXHAUSTED;
                }
            }
            elapsed++;
            if (stop == Stop.EXHAUSTED) break;
            if (!allSleeping(group)) {
                stop = Stop.INTERRUPTED;
                break;
            }
            if (random.nextInt(1000) == 0) {
                // Either host callback can also wake or remove a player without finding a reachable mob.
                if (raid.tryExisting() || (allSleeping(group) && raid.trySpawn())) {
                    stop = Stop.RAID;
                    break;
                }
                if (!allSleeping(group)) {
                    stop = Stop.INTERRUPTED;
                    break;
                }
            }
        }
        for (Sleeper player : group) {
            if (!SleepGroup.participates(player) || !player.rest()
                .isInBed()) continue;
            if (elapsed >= 1000) player.clearEffects();
            if (elapsed >= 6000 && stop == Stop.COMPLETED) player.grantWellRested();
            if (elapsed > 0) player.rest()
                .wakeGently();
        }
        return new Result(elapsed, stop);
    }

    private static boolean allSleeping(List<? extends Sleeper> group) {
        for (Sleeper player : group) {
            if (!SleepGroup.participates(player) || player.rest()
                .getPhase() != BedRest.Phase.SLEEPING) return false;
        }
        return true;
    }
}
