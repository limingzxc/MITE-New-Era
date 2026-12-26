package com.github.limingzxc.mitenewera.world.sleep;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.github.limingzxc.mitenewera.world.time.WorldClockRules;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** SURV-029. One host-owned BedRest per player. Reevaluate the roster and clock after each transition update. */
public final class SleepGroup {

    private SleepGroup() {}

    public interface Player {

        BedRest rest();

        boolean isAlive();

        boolean isGhost();

        /** Includes the dedicated-server and tournament exceptions, supplied by the host. */
        boolean isExempt();
    }

    public enum Decision {
        INELIGIBLE,
        WAITING_FOR_SLEEP,
        WAKING_UP,
        READY
    }

    static boolean participates(Player player) {
        return player.isAlive() && !player.isGhost() && !player.isExempt();
    }

    static <T extends Player> List<T> participants(List<T> roster) {
        if (roster == null) throw new IllegalArgumentException("A player roster is required");
        List<T> active = new ArrayList<>();
        Set<BedRest> seen = new HashSet<>();
        for (T player : roster) {
            if (player == null) throw new IllegalArgumentException("Missing player");
            if (!participates(player)) continue;
            if (player.rest() == null || !seen.add(player.rest())) {
                throw new IllegalArgumentException("Each participant must have a unique bed state");
            }
            active.add(player);
        }
        return active;
    }

    /** A closed daylight cycle is only an isolated branch under the ordinary R196 preset. */
    public static Decision coordinate(WorldClockSnapshot clock, boolean tournament, boolean daylightCycle,
        List<? extends Player> roster) {
        if (clock == null || clock.getRawAge() < 0) {
            throw new IllegalArgumentException("A nonnegative world age is required");
        }
        List<? extends Player> active = participants(roster);
        if (active.isEmpty()) return Decision.INELIGIBLE;
        int time = clock.getAdjustedTimeOfDay();
        boolean eligible = !tournament && !clock.isBloodMoon(false)
            && (time < 4000 || time >= WorldClockRules.SLEEP_TIME);
        boolean asleep = true;
        for (Player player : active) {
            BedRest rest = player.rest();
            if (!rest.isInBed()) eligible = false;
            if (rest.getPhase() != BedRest.Phase.SLEEPING) asleep = false;
        }
        if (!eligible || !daylightCycle) {
            // Local policy: withdraw the pending transition if the window closes or a peer leaves.
            for (Player player : active) player.rest()
                .wakeGently();
            return eligible ? Decision.WAKING_UP : Decision.INELIGIBLE;
        }
        if (!asleep) {
            for (Player player : active) player.rest()
                .requestSleep();
            return Decision.WAITING_FOR_SLEEP;
        }
        return Decision.READY;
    }
}
