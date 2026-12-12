package com.github.limingzxc.mitenewera.player.effect;

import java.util.EnumSet;

/**
 * Isolated SURV-049..052 rules. Outputs describe effect changes and requests; the owning simulation must
 * apply healing, damage, hunger and absorption callbacks exactly once. No vanilla state is read or written.
 */
public final class StatusEffectRules {

    private StatusEffectRules() {}

    /** Deliberately excludes instant healing/harming/saturation and attribute-based effects. */
    public enum Type {
        REGENERATION,
        POISON,
        WITHER,
        HUNGER,
        ABSORPTION,
        CONFUSION
    }

    public enum Action {
        NONE,
        HEAL,
        POISON_DAMAGE,
        WITHER_DAMAGE,
        ADD_HUNGER
    }

    /** The int fields retain the source's signed duration and Java shift-count semantics. */
    public static final class Effect {

        private final Type type;
        private final int amplifier;
        private final int duration;

        public Effect(Type type, int amplifier, int duration) {
            if (type == null) {
                throw new IllegalArgumentException("An effect type is required");
            }
            this.type = type;
            this.amplifier = amplifier;
            this.duration = duration;
        }

        public Type getType() {
            return type;
        }

        public int getAmplifier() {
            return amplifier;
        }

        public int getDuration() {
            return duration;
        }
    }

    /** SURV-051: species-specific biological life is a caller-supplied fact, not an undead guess. */
    public static boolean isApplicable(Type type, boolean biologicallyAlive) {
        requireType(type);
        return biologicallyAlive || (type != Type.REGENERATION && type != Type.POISON && type != Type.WITHER);
    }

    /**
     * Prepares a copied incoming poison before merging it. The normalized coverage input [0,1] is this
     * API's project contract; equipment coverage calculation and legacy invalid inputs are outside its scope.
     */
    public static Effect prepareIncoming(Effect incoming, float silverCoverage) {
        requireEffect(incoming);
        if (incoming.type != Type.POISON) {
            return incoming;
        }
        if (Float.isNaN(silverCoverage) || silverCoverage < 0.0f || silverCoverage > 1.0f) {
            throw new IllegalArgumentException("Silver coverage must be finite and within [0,1]");
        }
        int duration = (int) ((float) incoming.duration * (1.0f - silverCoverage * 0.5f));
        return new Effect(incoming.type, incoming.amplifier, duration);
    }

    /** Admission and prepareIncoming must precede this operation; merging does not run callbacks. */
    public static Effect merge(Effect current, Effect incoming) {
        requireEffect(current);
        requireEffect(incoming);
        if (current.type != incoming.type) {
            throw new IllegalArgumentException("Only effects of the same type can be merged");
        }
        if (incoming.amplifier > current.amplifier) {
            return incoming;
        }
        if (incoming.amplifier == current.amplifier && incoming.duration > current.duration) {
            return incoming;
        }
        return current;
    }

    /** DIFF-E-403: Java shifts use only the low five bits of an int shift count. */
    public static int interval(Type type, int amplifier) {
        requireType(type);
        switch (type) {
            case REGENERATION:
                return Math.max(50 >> amplifier, 1);
            case POISON:
                return Math.max(100 >> amplifier, 1);
            case WITHER:
                return Math.max(40 >> amplifier, 1);
            case HUNGER:
                return 1;
            default:
                return -1;
        }
    }

    public static boolean isReady(Effect effect) {
        requireEffect(effect);
        int interval = interval(effect.type, effect.amplifier);
        return effect.duration > 0 && interval > 0 && effect.duration % interval == 0;
    }

    /**
     * Checks the current remaining duration before decrementing it. Poison/Wither emit a damage request
     * without a health>1 gate; the shared damage service remains responsible for immunity and death.
     * Regeneration requests no hunger; Hunger only targets players. No random source is consumed.
     */
    public static Tick advance(Effect effect, boolean healthBelowMaximum, boolean player) {
        requireEffect(effect);
        Action action = Action.NONE;
        float amount = 0.0f;
        if (isReady(effect)) {
            switch (effect.type) {
                case REGENERATION:
                    if (healthBelowMaximum) {
                        action = Action.HEAL;
                        amount = 1.0f;
                    }
                    break;
                case POISON:
                    action = Action.POISON_DAMAGE;
                    amount = 1.0f;
                    break;
                case WITHER:
                    action = Action.WITHER_DAMAGE;
                    amount = 1.0f;
                    break;
                case HUNGER:
                    if (player) {
                        action = Action.ADD_HUNGER;
                        amount = 0.025f * (effect.amplifier + 1);
                    }
                    break;
                default:
                    break;
            }
        }
        Effect remaining = effect.duration > 0 ? new Effect(effect.type, effect.amplifier, effect.duration - 1)
            : effect;
        return new Tick(remaining, action, amount);
    }

    /** SURV-052 callback input, not a new maximum-health value or a replacement absorption total. */
    public static int absorptionAdded(Effect effect) {
        requireEffect(effect);
        return effect.type == Type.ABSORPTION ? 4 * (effect.amplifier + 1) : 0;
    }

    /** Use once for an actual removal, including expiry or clear; merge alone is not a removal. */
    public static int absorptionRemoved(Effect effect) {
        return -absorptionAdded(effect);
    }

    /**
     * Plans clearing the caller's unique-per-type effects. The caller owns the set and must remove it
     * once, applying this callback delta through its absorption setter. No absorption clamp is invented here.
     */
    public static int absorptionCleared(Iterable<Effect> effects) {
        if (effects == null) {
            throw new IllegalArgumentException("Effects are required");
        }
        int delta = 0;
        EnumSet<Type> seen = EnumSet.noneOf(Type.class);
        for (Effect effect : effects) {
            requireEffect(effect);
            if (!seen.add(effect.type)) {
                throw new IllegalArgumentException("Only one effect of each type may be cleared");
            }
            if (effect.type == Type.ABSORPTION) {
                delta = absorptionRemoved(effect);
            }
        }
        return delta;
    }

    private static void requireType(Type type) {
        if (type == null) {
            throw new IllegalArgumentException("An effect type is required");
        }
    }

    private static void requireEffect(Effect effect) {
        if (effect == null) {
            throw new IllegalArgumentException("An effect is required");
        }
    }

    public static final class Tick {

        private final Effect remaining;
        private final Action action;
        private final float amount;

        private Tick(Effect remaining, Action action, float amount) {
            this.remaining = remaining;
            this.action = action;
            this.amount = amount;
        }

        public Effect getRemaining() {
            return remaining;
        }

        public boolean isActive() {
            return remaining.duration > 0;
        }

        public Action getAction() {
            return action;
        }

        public float getAmount() {
            return amount;
        }
    }
}
