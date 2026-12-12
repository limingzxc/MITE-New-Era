package com.github.limingzxc.mitenewera.item.damage;

/**
 * Isolated DIFF-P-005/097 damage evaluation. Inputs are resolved facts, in internal durability units;
 * this class neither identifies a live stack nor changes inventory, entities, NBT or drops.
 */
public final class ItemDamageRules {

    private ItemDamageRules() {}

    /** A draw in [0,1); one draw per modified damage point when the enchantment fraction is positive. */
    public interface RandomSource {

        float nextFloat();
    }

    public enum Gate {

        OPEN,
        NON_POSITIVE_DAMAGE,
        NOT_DAMAGEABLE,
        MATERIAL_IMMUNE,
        CREATIVE_PLAYER
    }

    /** A plan for the sole inventory owner to commit, never an already performed side effect. */
    public enum Breakage {

        NONE,
        CONVERT_ONE_HELD_ITEM,
        REMOVE_ONE_ITEM,
        CLEAR_MOB_EQUIPMENT
    }

    /** maxDamage zero means non-damageable; a live damageable item has damage strictly below max. */
    public static final class ItemState {

        private final int maxDamage;
        private final int damage;
        private final int count;
        private final float unbreakingFraction;

        public ItemState(int maxDamage, int damage, int count, float unbreakingFraction) {
            if (maxDamage < 0 || damage < 0 || (maxDamage == 0 ? damage != 0 : damage >= maxDamage)) {
                throw new IllegalArgumentException("A live item needs valid internal damage below its maximum");
            }
            if (count < 1) {
                throw new IllegalArgumentException("A live stack must have positive count");
            }
            if (Float.isNaN(unbreakingFraction) || unbreakingFraction < 0.0f || unbreakingFraction > 1.0f) {
                throw new IllegalArgumentException("Unbreaking level fraction must be in [0,1]");
            }
            this.maxDamage = maxDamage;
            this.damage = damage;
            this.count = count;
            this.unbreakingFraction = unbreakingFraction;
        }
    }

    /** Material/source lookup belongs to the content adapter, not to a guessed material-name table. */
    public static final class MaterialFacts {

        private final boolean harmedBySource;
        private final boolean containsLeather;
        private final boolean containsMetal;

        public MaterialFacts(boolean harmedBySource, boolean containsLeather, boolean containsMetal) {
            this.harmedBySource = harmedBySource;
            this.containsLeather = containsLeather;
            this.containsMetal = containsMetal;
        }
    }

    /** Fire and lava are separate facts: when both apply, the fire branch precedes the lava branch. */
    public static final class SourceFacts {

        private final boolean acid;
        private final boolean enzyme;
        private final boolean fire;
        private final boolean lava;

        public SourceFacts(boolean acid, boolean enzyme, boolean fire, boolean lava) {
            this.acid = acid;
            this.enzyme = enzyme;
            this.fire = fire;
            this.lava = lava;
        }
    }

    /**
     * worn/equipped must be established by live object identity by the future host adapter. held means
     * a player's current hand. It cannot also be worn; a mob's equipped stack uses worn=true.
     */
    public static final class OwnerFacts {

        private final boolean player;
        private final boolean creative;
        private final boolean worn;
        private final boolean held;
        private final boolean acceleratedDecay;

        public OwnerFacts(boolean player, boolean creative, boolean worn, boolean held, boolean acceleratedDecay) {
            if ((!player && (creative || held)) || (worn && held)) {
                throw new IllegalArgumentException(
                    "Creative/held facts require a player and held is separate from worn");
            }
            this.player = player;
            this.creative = creative;
            this.worn = worn;
            this.held = held;
            this.acceleratedDecay = acceleratedDecay;
        }
    }

    /**
     * Applies owner/material gates, modifiers, per-point resistance, then the destruction limit.
     * Positive modifier overflow is explicitly rejected before drawing (a new project boundary).
     * Draw count and explicit no-op results are testable project contracts, not old API signatures.
     */
    public static Result evaluate(ItemState item, int requestedDamage, SourceFacts source, MaterialFacts material,
        OwnerFacts owner, RandomSource random) {
        if (item == null || source == null || material == null || owner == null || random == null) {
            throw new IllegalArgumentException("Item, source, material, owner and random facts are required");
        }
        if (!owner.player && owner.worn && item.count != 1) {
            throw new IllegalArgumentException("The isolated mob equipment sample requires exactly one item");
        }
        if (requestedDamage < 1) {
            return noDamage(item, requestedDamage, Gate.NON_POSITIVE_DAMAGE);
        }
        if (item.maxDamage == 0) {
            return noDamage(item, requestedDamage, Gate.NOT_DAMAGEABLE);
        }
        if (!material.harmedBySource) {
            return noDamage(item, requestedDamage, Gate.MATERIAL_IMMUNE);
        }
        if (owner.player && owner.creative) {
            return noDamage(item, requestedDamage, Gate.CREATIVE_PLAYER);
        }

        boolean preventDestruction = owner.worn;
        long modified = requestedDamage;
        if (source.acid || source.enzyme) {
            preventDestruction = false;
        }
        if (source.fire) {
            if (material.containsLeather) {
                preventDestruction = false;
            }
        } else if (source.lava) {
            preventDestruction = false;
            if (owner.worn && material.containsMetal) {
                modified *= 10L;
            }
        }
        if (owner.acceleratedDecay) {
            modified *= 2L;
        }
        if (modified > Integer.MAX_VALUE) {
            throw new ArithmeticException("Modified item damage exceeds the signed int range");
        }

        int modifiedDamage = (int) modified;
        int resisted = 0;
        float probability = 0.75f * item.unbreakingFraction;
        if (probability > 0.0f) {
            for (int point = 0; point < modifiedDamage; point++) {
                float draw = random.nextFloat();
                if (Float.isNaN(draw) || draw < 0.0f || draw >= 1.0f) {
                    throw new IllegalArgumentException("Random draw must be in [0,1)");
                }
                if (draw < probability) {
                    resisted++;
                }
            }
        }
        int afterResistance = modifiedDamage - resisted;
        int limit = preventDestruction ? item.maxDamage - 1 : item.maxDamage;
        int damage = (int) Math.min((long) item.damage + afterResistance, limit);
        boolean destroyed = damage == item.maxDamage;
        Breakage breakage = Breakage.NONE;
        if (destroyed) {
            if (owner.player && owner.held) {
                breakage = Breakage.CONVERT_ONE_HELD_ITEM;
            } else if (!owner.player && owner.worn) {
                breakage = Breakage.CLEAR_MOB_EQUIPMENT;
            } else {
                breakage = Breakage.REMOVE_ONE_ITEM;
            }
        }
        return new Result(
            item,
            requestedDamage,
            Gate.OPEN,
            modifiedDamage,
            resisted,
            damage,
            preventDestruction,
            breakage);
    }

    private static Result noDamage(ItemState item, int requestedDamage, Gate gate) {
        return new Result(item, requestedDamage, gate, 0, 0, item.damage, false, Breakage.NONE);
    }

    /** Immutable calculation; damage==max denotes a destroyed item and must not be saved as a live stack. */
    public static final class Result {

        private final int oldDamage;
        private final int originalCount;
        private final int requestedDamage;
        private final Gate gate;
        private final int modifiedDamage;
        private final int resistedDamage;
        private final int damage;
        private final boolean preventDestruction;
        private final Breakage breakage;

        private Result(ItemState item, int requestedDamage, Gate gate, int modifiedDamage, int resistedDamage,
            int damage, boolean preventDestruction, Breakage breakage) {
            oldDamage = item.damage;
            originalCount = item.count;
            this.requestedDamage = requestedDamage;
            this.gate = gate;
            this.modifiedDamage = modifiedDamage;
            this.resistedDamage = resistedDamage;
            this.damage = damage;
            this.preventDestruction = preventDestruction;
            this.breakage = breakage;
        }

        public Gate getGate() {
            return gate;
        }

        public int getRequestedDamage() {
            return requestedDamage;
        }

        public int getModifiedDamage() {
            return modifiedDamage;
        }

        public int getResistedDamage() {
            return resistedDamage;
        }

        public int getDamage() {
            return damage;
        }

        public int getActualDamage() {
            return damage - oldDamage;
        }

        public boolean lostDurability() {
            return damage > oldDamage;
        }

        public boolean isDestroyed() {
            return breakage != Breakage.NONE;
        }

        public boolean isDestructionPrevented() {
            return preventDestruction;
        }

        public Breakage getBreakage() {
            return breakage;
        }

        /** Count after consuming the broken original, before any held-item residue conversion. */
        public int getOriginalItemsRemaining() {
            return originalCount - (isDestroyed() ? 1 : 0);
        }

        public boolean requiresHeldResidueLookup() {
            return breakage == Breakage.CONVERT_ONE_HELD_ITEM;
        }

        /** Caller supplies the actual hand state after conversion; this method starts no timer. */
        public int pickupBlockMillisAfterConversion(boolean resultingHandEmpty) {
            return requiresHeldResidueLookup() && resultingHandEmpty ? 1500 : 0;
        }
    }
}
