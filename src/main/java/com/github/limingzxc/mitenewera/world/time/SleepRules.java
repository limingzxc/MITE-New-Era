package com.github.limingzxc.mitenewera.world.time;

/** SURV-028..031. Lying down, falling asleep, and simulating time are distinct. */
public final class SleepRules {

    private SleepRules() {}

    public enum Denial {
        NONE,
        HOSTILE,
        EXPOSED,
        STARVING,
        BLOCKED,
        POISON,
        DIGGING
    }

    public static Denial admission(boolean hostile, boolean outdoors, int nutrition, boolean open, boolean poison,
        boolean digging) {
        if (hostile) return Denial.HOSTILE;
        if (outdoors) return Denial.EXPOSED;
        if (nutrition == 0) return Denial.STARVING;
        if (!open) return Denial.BLOCKED;
        if (poison) return Denial.POISON;
        return digging ? Denial.DIGGING : Denial.NONE;
    }

    public static boolean window(int adjusted, boolean blood, int living, int inBed) {
        return living > 0 && living == inBed && !blood && (adjusted < 4000 || adjusted >= 21000);
    }

    public static int tillSunrise(int adjusted) {
        return adjusted < 5000 ? 5000 - adjusted : 29000 - adjusted;
    }

    public interface Night {

        boolean feedEveryone();

        boolean encounter();
    }

    /** A failed attempt at a hostile encounter does not interrupt a night. Count the interrupting step. */
    public static int simulate(int requested, Night night) {
        if (requested < 0 || requested > 24000) throw new IllegalArgumentException("Expected at most one night");
        for (int elapsed = 1; elapsed <= requested; elapsed++) {
            if (!night.feedEveryone() || night.encounter()) return elapsed;
        }
        return requested;
    }
}
