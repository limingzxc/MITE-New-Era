package com.github.limingzxc.mitenewera.player.nutrition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Isolated SURV-018/019 transitions. The host remains the sole owner of nutrition state, save data, and effects.
 */
public final class LongTermNutritionRules {

    public static final int NUTRIENT_CAPACITY = 160000;
    public static final int RESISTANCE_CAPACITY = 192000;

    private LongTermNutritionRules() {}

    public enum ResistanceTier {

        NONE,
        LIGHT,
        MEDIUM,
        HEAVY
    }

    public enum EffectKind {

        CONFUSION,
        POISON
    }

    /** Immutable owner-supplied state. The effect adapter must persist resistance tier as well as its value. */
    public static final class State {

        private final int protein;
        private final int essentialFat;
        private final int phytonutrients;
        private final int insulinResistance;
        private final ResistanceTier resistanceTier;

        public State(int protein, int essentialFat, int phytonutrients, int insulinResistance,
            ResistanceTier resistanceTier) {
            requireStock(protein, "Protein", NUTRIENT_CAPACITY);
            requireStock(essentialFat, "Essential fat", NUTRIENT_CAPACITY);
            requireStock(phytonutrients, "Phytonutrients", NUTRIENT_CAPACITY);
            requireStock(insulinResistance, "Insulin resistance", RESISTANCE_CAPACITY);
            if (resistanceTier == null) {
                throw new IllegalArgumentException("Resistance tier is required");
            }
            int numericTier = numericTier(insulinResistance);
            int tierOrdinal = resistanceTier.ordinal();
            if (tierOrdinal < numericTier || tierOrdinal > Math.min(ResistanceTier.HEAVY.ordinal(), numericTier + 1)) {
                throw new IllegalArgumentException(
                    "Resistance tier is inconsistent with the stored resistance history");
            }
            this.protein = protein;
            this.essentialFat = essentialFat;
            this.phytonutrients = phytonutrients;
            this.insulinResistance = insulinResistance;
            this.resistanceTier = resistanceTier;
        }

        public int getProtein() {
            return protein;
        }

        public int getEssentialFat() {
            return essentialFat;
        }

        public int getPhytonutrients() {
            return phytonutrients;
        }

        public int getInsulinResistance() {
            return insulinResistance;
        }

        public ResistanceTier getResistanceTier() {
            return resistanceTier;
        }

        public boolean isMalnourished() {
            return protein == 0 || phytonutrients == 0;
        }
    }

    /**
     * Applies one FoodStats-update decay phase. Call before metabolism reads malnourishment; this is not a whole
     * FoodStats update and does not create or remove potion effects.
     */
    public static Update advanceUpdate(State state, boolean creative) {
        requireState(state);
        if (creative) {
            return new Update(state);
        }
        int protein = decrementPositive(state.protein);
        int essentialFat = decrementPositive(state.essentialFat);
        int phytonutrients = decrementPositive(state.phytonutrients);
        int resistance = decrementPositive(state.insulinResistance);
        ResistanceTier tier = transitionTier(state.resistanceTier, resistance);
        return new Update(new State(protein, essentialFat, phytonutrients, resistance, tier));
    }

    /**
     * Applies the SURV-011 long-term nutrient and sugar-resistance portion of a completed food intake. The host
     * calls this after it has applied the ordinary satiation/nutrition values; the returned effects remain requests.
     */
    public static IntakeResult applyIntake(State state, Intake intake) {
        requireState(state);
        if (intake == null) {
            throw new IllegalArgumentException("Food intake facts are required");
        }

        // SURV-019 precedes long-term nutrient supplements in the food completion sequence.
        int resistanceIncrement = (int) (intake.sugarContent * 4.8f);
        int resistance = clampResistance((long) state.insulinResistance + resistanceIncrement);
        ResistanceTier tier = transitionTier(state.resistanceTier, resistance);

        long requestedProtein = intake.hasProtein ? (long) intake.nominalNutrition * 8000L : 0L;
        long requestedFat = intake.hasEssentialFat ? (long) intake.nominalNutrition * 8000L : 0L;
        if (intake.seeds) {
            requestedFat += 2000L;
        }
        long requestedPhytonutrients = intake.hasPhytonutrients ? (long) intake.nominalNutrition * 8000L : 0L;

        State result = new State(
            addCapped(state.protein, requestedProtein, NUTRIENT_CAPACITY),
            addCapped(state.essentialFat, requestedFat, NUTRIENT_CAPACITY),
            addCapped(state.phytonutrients, requestedPhytonutrients, NUTRIENT_CAPACITY),
            resistance,
            tier);

        List<EffectRequest> effects = new ArrayList<EffectRequest>(2);
        if (resistanceIncrement > 0 && tier != ResistanceTier.NONE) {
            effects.add(new EffectRequest(EffectKind.CONFUSION, tier.ordinal(), 400));
            if (tier == ResistanceTier.HEAVY) {
                effects.add(new EffectRequest(EffectKind.POISON, 0, Math.max(resistanceIncrement / 48, 100)));
            }
        }
        return new IntakeResult(
            result,
            resistanceIncrement,
            requestedProtein,
            requestedFat,
            requestedPhytonutrients,
            effects);
    }

    private static ResistanceTier transitionTier(ResistanceTier previous, int resistance) {
        if (resistance == 0) {
            return ResistanceTier.NONE;
        }
        int numericTier = numericTier(resistance);
        int previousOrdinal = previous.ordinal();
        int nextOrdinal;
        if (numericTier >= previousOrdinal) {
            nextOrdinal = numericTier;
        } else {
            // One hysteresis tier remains until the stored value passes below its lower threshold.
            nextOrdinal = Math.min(previousOrdinal, numericTier + 1);
        }
        return ResistanceTier.values()[nextOrdinal];
    }

    private static int numericTier(int resistance) {
        if (resistance >= 144000) return ResistanceTier.HEAVY.ordinal();
        if (resistance >= 96000) return ResistanceTier.MEDIUM.ordinal();
        if (resistance >= 48000) return ResistanceTier.LIGHT.ordinal();
        return ResistanceTier.NONE.ordinal();
    }

    private static int decrementPositive(int value) {
        return value > 0 ? value - 1 : 0;
    }

    private static int clampResistance(long value) {
        return (int) Math.max(0L, Math.min(value, RESISTANCE_CAPACITY));
    }

    private static int addCapped(int current, long requestedGain, int maximum) {
        return (int) Math.min((long) current + requestedGain, maximum);
    }

    private static void requireStock(int value, String name, int maximum) {
        if (value < 0 || value > maximum) {
            throw new IllegalArgumentException(name + " must be within [0," + maximum + "]");
        }
    }

    private static void requireState(State state) {
        if (state == null) {
            throw new IllegalArgumentException("Nutrition state is required");
        }
    }

    /** Update result makes post-decay malnourishment available to later same-tick rules. */
    public static final class Update {

        private final State state;

        private Update(State state) {
            this.state = state;
        }

        public State getState() {
            return state;
        }

        public boolean isMalnourished() {
            return state.isMalnourished();
        }
    }

    /** Input facts supplied by a future content adapter. Negative nominal food nutrition is rejected by contract. */
    public static final class Intake {

        private final int nominalNutrition;
        private final float sugarContent;
        private final boolean hasProtein;
        private final boolean hasEssentialFat;
        private final boolean hasPhytonutrients;
        private final boolean seeds;

        public Intake(int nominalNutrition, float sugarContent, boolean hasProtein, boolean hasEssentialFat,
            boolean hasPhytonutrients, boolean seeds) {
            if (nominalNutrition < 0) {
                throw new IllegalArgumentException("Nominal nutrition must be nonnegative");
            }
            this.nominalNutrition = nominalNutrition;
            this.sugarContent = sugarContent;
            this.hasProtein = hasProtein;
            this.hasEssentialFat = hasEssentialFat;
            this.hasPhytonutrients = hasPhytonutrients;
            this.seeds = seeds;
        }
    }

    /** Immutable intake output; requested gains are before stock capacity clamps. */
    public static final class IntakeResult {

        private final State state;
        private final int resistanceIncrement;
        private final long requestedProteinGain;
        private final long requestedFatGain;
        private final long requestedPhytonutrientGain;
        private final List<EffectRequest> effects;

        private IntakeResult(State state, int resistanceIncrement, long requestedProteinGain, long requestedFatGain,
            long requestedPhytonutrientGain, List<EffectRequest> effects) {
            this.state = state;
            this.resistanceIncrement = resistanceIncrement;
            this.requestedProteinGain = requestedProteinGain;
            this.requestedFatGain = requestedFatGain;
            this.requestedPhytonutrientGain = requestedPhytonutrientGain;
            this.effects = Collections.unmodifiableList(new ArrayList<EffectRequest>(effects));
        }

        public State getState() {
            return state;
        }

        public int getResistanceIncrement() {
            return resistanceIncrement;
        }

        public long getRequestedProteinGain() {
            return requestedProteinGain;
        }

        public long getRequestedFatGain() {
            return requestedFatGain;
        }

        public long getRequestedPhytonutrientGain() {
            return requestedPhytonutrientGain;
        }

        public List<EffectRequest> getEffects() {
            return effects;
        }
    }

    /** A request to pass into the shared effect adapter, not a committed Potion/Entity effect. */
    public static final class EffectRequest {

        private final EffectKind kind;
        private final int amplifier;
        private final int duration;

        private EffectRequest(EffectKind kind, int amplifier, int duration) {
            this.kind = kind;
            this.amplifier = amplifier;
            this.duration = duration;
        }

        public EffectKind getKind() {
            return kind;
        }

        public int getAmplifier() {
            return amplifier;
        }

        public int getDuration() {
            return duration;
        }
    }
}
