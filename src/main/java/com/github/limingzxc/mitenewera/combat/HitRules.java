package com.github.limingzxc.mitenewera.combat;

import java.util.Objects;

import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;

/** COMBAT-001/003: attacker predicates and the living target's hit window, after specific immunity checks. */
public final class HitRules {

    private HitRules() {}

    public static boolean isCritical(float fallDistance, boolean grounded, boolean onLadder, boolean inWater,
        boolean blind, boolean mounted) {
        return fallDistance > 0 && !grounded && !onLadder && !inWater && !blind && !mounted;
    }

    public static boolean isWeak(boolean protectsHand, float health, int satiation, int nutrition,
        float attackAttribute) {
        return !protectsHand
            && (health < 2 || !FoodMetabolismRules.hasFoodEnergy(satiation, nutrition) || attackAttribute < 1);
    }

    public enum Kind {
        NORMAL,
        WEAK,
        KNOCKBACK_ONLY
    }

    public enum Stage {
        NON_POSITIVE,
        WEAK,
        KNOCKBACK_ONLY,
        PROTECTED,
        SMALL_DIFFERENCE,
        DIFFERENCE,
        FRESH
    }

    public interface Knockback {

        /** Weak strikes request the .6 factor. The returned flag does not guarantee physical displacement. */
        boolean tryKnockback(boolean weak);
    }

    public static final class Window {

        public final int remaining;
        public final int maximum;
        public final float lastDamage;

        public Window(int remaining, int maximum, float lastDamage) {
            if (remaining < 0 || maximum < 0 || !Float.isFinite(lastDamage) || lastDamage < 0) {
                throw new IllegalArgumentException("Invalid hit window");
            }
            this.remaining = remaining;
            this.maximum = maximum;
            this.lastDamage = lastDamage;
        }
    }

    public static final class Hit {

        public final Stage stage;
        public final boolean knockback;
        public final float toDefense;
        public final Window window;

        private Hit(Stage stage, boolean knockback, float toDefense, Window window) {
            this.stage = stage;
            this.knockback = knockback;
            this.toDefense = toDefense;
            this.window = window;
        }
    }

    /** Only call on a living, eligible target. The host advances the timer between attacks. */
    public static Hit admit(float amount, Kind kind, Window window, Knockback knockback) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(window, "window");
        if (!Float.isFinite(amount)) throw new IllegalArgumentException("Invalid incoming amount");
        if (amount <= 0) return new Hit(Stage.NON_POSITIVE, false, 0, window);

        float raw = Math.max(amount, 1);
        boolean pushed = knockback.tryKnockback(kind == Kind.WEAK);
        if (kind == Kind.WEAK) return new Hit(Stage.WEAK, pushed, 0, window);
        if (kind == Kind.KNOCKBACK_ONLY) return new Hit(Stage.KNOCKBACK_ONLY, pushed, 0, window);
        if (2L * window.remaining <= window.maximum) {
            return new Hit(Stage.FRESH, pushed, raw, new Window(window.maximum, window.maximum, raw));
        }
        float difference = raw - window.lastDamage;
        if (difference <= 0) return new Hit(Stage.PROTECTED, pushed, 0, window);
        if (difference < 1) return new Hit(Stage.SMALL_DIFFERENCE, pushed, 0, window);

        // Project choice: a processed increment advances the comparison baseline without restarting the timer.
        return new Hit(Stage.DIFFERENCE, pushed, difference, new Window(window.remaining, window.maximum, raw));
    }
}
