package com.github.limingzxc.mitenewera.world.time;

import java.util.EnumSet;

/** DIFF-W-128. These gates apply only to age and normal random block ticks. Queues have their own rules. */
public final class DimensionAgeRules {

    private DimensionAgeRules() {}

    public enum Mode {
        DEDICATED,
        SINGLE_PLAYER
    }

    public enum Dimension {
        OVERWORLD,
        UNDERWORLD,
        NETHER,
        END
    }

    public enum Connections {
        NONE,
        GHOSTS_ONLY,
        HAS_NON_GHOST
    }

    public enum Gate {
        ALLOW,
        DENY,
        UNRESOLVED
    }

    public static final class Decision {

        private final Gate ageAdvance;
        private final Gate normalRandomTicks;

        private Decision(Gate ageAdvance, Connections connections) {
            this.ageAdvance = ageAdvance;
            normalRandomTicks = connections == Connections.HAS_NON_GHOST ? ageAdvance : Gate.DENY;
        }

        /** ALLOW advances the raw dimension age by one tick. DENY leaves it unchanged. */
        public Gate getAgeAdvance() {
            return ageAdvance;
        }

        public Gate getNormalRandomTicks() {
            return normalRandomTicks;
        }
    }

    /**
     * The visit flag belongs to the target dimension. Connections are server-wide, while occupied contains
     * the dimensions with non-ghost players. An unresolved result must not drive a host clock.
     */
    public static Decision evaluate(Mode mode, Dimension target, boolean visited, Connections connections,
        EnumSet<Dimension> occupied) {
        if (mode == null || target == null || connections == null || occupied == null) {
            throw new IllegalArgumentException("Mode, dimension, connections and player locations are required");
        }
        boolean inFirstThree = occupied.contains(Dimension.OVERWORLD) || occupied.contains(Dimension.UNDERWORLD)
            || occupied.contains(Dimension.NETHER);
        boolean advance;
        if (mode == Mode.SINGLE_PLAYER) {
            if (connections == Connections.GHOSTS_ONLY) return new Decision(Gate.DENY, connections);
            // The design only specifies the single-player overworld outside the all-ghost case.
            if (target != Dimension.OVERWORLD) return new Decision(Gate.UNRESOLVED, connections);
            advance = connections == Connections.NONE || inFirstThree;
        } else {
            switch (target) {
                case OVERWORLD:
                    advance = true;
                    break;
                case UNDERWORLD:
                case NETHER:
                    advance = visited && inFirstThree;
                    break;
                case END:
                    advance = occupied.contains(Dimension.END);
                    break;
                default:
                    throw new IllegalArgumentException("Unsupported dimension");
            }
        }
        return new Decision(advance ? Gate.ALLOW : Gate.DENY, connections);
    }
}
