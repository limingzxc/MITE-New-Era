package com.github.limingzxc.mitenewera.player.combat;

import java.util.EnumMap;

/** COMBAT-005/013 for player XP drain, shadow and poison. All equipment facts are supplied by the caller. */
public final class SilverXpResistance {

    private static final double TOTAL_COMPONENTS = 24.0;
    private static final double RESISTANCE_FACTOR = 0.5;

    public enum Slot {

        HEAD(5),
        CHEST(8),
        LEGS(7),
        BOOTS(4);

        private final int components;

        Slot(int components) {
            this.components = components;
        }
    }

    public enum Kind {

        NON_SILVER(0.0),
        SILVER(1.0),
        SILVER_CHAIN(0.5);

        private final double coverageFactor;

        Kind(double coverageFactor) {
            this.coverageFactor = coverageFactor;
        }
    }

    public static final class Piece {

        private final Slot slot;
        private final double coveredComponents;

        /** The condition multiplier is already evaluated for this player and piece. */
        public Piece(Slot slot, Kind kind, double conditionMultiplier) {
            if (slot == null || kind == null) {
                throw new IllegalArgumentException("Armor slot and kind are required");
            }
            if (!Double.isFinite(conditionMultiplier) || conditionMultiplier < 0.0 || conditionMultiplier > 1.0) {
                throw new IllegalArgumentException("Condition multiplier must be finite and within [0,1]");
            }
            this.slot = slot;
            this.coveredComponents = slot.components * kind.coverageFactor * conditionMultiplier;
        }
    }

    private final double coveredComponents;

    /** Omit empty slots. Each occupied slot contributes exactly once, in a stable slot order. */
    public SilverXpResistance(Piece... pieces) {
        if (pieces == null) {
            throw new IllegalArgumentException("Armor pieces are required");
        }
        EnumMap<Slot, Piece> equipped = new EnumMap<>(Slot.class);
        for (Piece piece : pieces) {
            if (piece == null || equipped.put(piece.slot, piece) != null) {
                throw new IllegalArgumentException("Expected one non-null piece per occupied slot");
            }
        }
        double total = 0.0;
        for (Piece piece : equipped.values()) {
            total += piece.coveredComponents;
        }
        coveredComponents = total;
    }

    public double getCoverage() {
        return coveredComponents / TOTAL_COMPONENTS;
    }

    public double getResistance() {
        return getCoverage() * RESISTANCE_FACTOR;
    }

    /** Returns the unrounded shadow increment for one application, without updating player state. */
    public double shadowAmount(double amount) {
        if (!Double.isFinite(amount) || amount < 0.0) {
            throw new IllegalArgumentException("Shadow amount must be finite and nonnegative");
        }
        return amount * (1.0 - getResistance());
    }

    /** Returns the positive amount to deduct, or zero. No XP state is read or written. */
    public int actualDrain(int drain) {
        if (drain < 0) {
            throw new IllegalArgumentException("XP drain must be nonnegative");
        }
        // Delay division by 24 so an exact tie (e.g. 60 XP with 14 covered components) rounds up.
        double remaining = TOTAL_COMPONENTS - coveredComponents * RESISTANCE_FACTOR;
        return (int) Math.round(drain * remaining / TOTAL_COMPONENTS);
    }

    /** Returns the unrounded poison strength for one application, without applying the effect. */
    public double poisonAmount(double amount) {
        if (!Double.isFinite(amount) || amount < 0.0) {
            throw new IllegalArgumentException("Poison amount must be finite and nonnegative");
        }
        return amount * (1.0 - getResistance());
    }
}
