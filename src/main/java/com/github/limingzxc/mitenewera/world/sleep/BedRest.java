package com.github.limingzxc.mitenewera.world.sleep;

import java.util.EnumSet;

import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;

/** One player's bed and consciousness state. World eligibility and physical bed changes belong to the caller. */
public final class BedRest {

    public enum Phase {
        AWAKE,
        FALLING_ASLEEP,
        SLEEPING,
        WAKING_UP
    }

    public enum Hazard {
        ENEMY_NEARBY,
        OUTDOORS,
        BLOCKED_ABOVE,
        POISONED,
        ENEMY_DIGGING
    }

    public enum Entry {
        ENTERED,
        ALREADY_IN_BED,
        DEAD,
        NOT_SURFACE_WORLD,
        ENEMY_NEARBY,
        OUTDOORS,
        STARVING,
        BLOCKED_ABOVE,
        POISONED,
        ENEMY_DIGGING
    }

    private boolean inBed;
    private Phase phase = Phase.AWAKE;
    private int counter;
    private boolean wakingFromCurse;

    public boolean isInBed() {
        return inBed;
    }

    public Phase getPhase() {
        return phase;
    }

    public int getCounter() {
        return counter;
    }

    /** SURV-028. Only ENTERED authorizes the host to occupy the bed and set the respawn point. */
    public Entry enter(boolean alive, boolean surfaceWorld, int nutrition, EnumSet<Hazard> hazards) {
        if (inBed) return Entry.ALREADY_IN_BED;
        if (!alive) return Entry.DEAD;
        if (!surfaceWorld) return Entry.NOT_SURFACE_WORLD;
        if (hazards == null) throw new IllegalArgumentException("Bed conditions are required");
        if (hazards.contains(Hazard.ENEMY_NEARBY)) return Entry.ENEMY_NEARBY;
        if (hazards.contains(Hazard.OUTDOORS)) return Entry.OUTDOORS;
        if (FoodMetabolismRules.isStarving(nutrition)) return Entry.STARVING;
        if (hazards.contains(Hazard.BLOCKED_ABOVE)) return Entry.BLOCKED_ABOVE;
        if (hazards.contains(Hazard.POISONED)) return Entry.POISONED;
        if (hazards.contains(Hazard.ENEMY_DIGGING)) return Entry.ENEMY_DIGGING;
        inBed = true;
        return Entry.ENTERED;
    }

    /** SURV-031. True only on forced departure during the ordinary player update. */
    public boolean ordinaryUpdate(boolean bedValid, int nutrition, EnumSet<Hazard> hazards) {
        if (!inBed) return false;
        if (hazards == null) throw new IllegalArgumentException("Bed conditions are required");
        if (!bedValid || hazards.contains(Hazard.ENEMY_NEARBY)
            || hazards.contains(Hazard.ENEMY_DIGGING)
            || FoodMetabolismRules.isStarving(nutrition)) {
            leave();
            return true;
        }
        return false;
    }

    /** SURV-029. The coordinator has checked the group and clock. A reversed transition retains its progress. */
    public void requestSleep() {
        if (inBed && !wakingFromCurse && (phase == Phase.AWAKE || phase == Phase.WAKING_UP)) {
            phase = Phase.FALLING_ASLEEP;
        }
    }

    public void wakeGently() {
        if (inBed && phase != Phase.AWAKE) phase = Phase.WAKING_UP;
    }

    public void leave() {
        inBed = false;
        wakingFromCurse = false;
        phase = Phase.AWAKE;
        counter = 0;
    }

    /** SURV-029/031/044. Advance one transition update, independently of virtual sleep ticks. */
    public void updateTransition(boolean cannotSleep) {
        if (phase == Phase.FALLING_ASLEEP) {
            if (cannotSleep) {
                // A repeated group request must not restart a curse-interrupted transition every tick.
                wakingFromCurse = counter > 0;
                phase = counter == 0 ? Phase.AWAKE : Phase.WAKING_UP;
            } else if (++counter >= 100) {
                phase = Phase.SLEEPING;
                counter = 110;
            }
        } else if (phase == Phase.WAKING_UP && --counter <= 0) {
            phase = Phase.AWAKE;
            wakingFromCurse = false;
            counter = 0;
        }
    }
}
