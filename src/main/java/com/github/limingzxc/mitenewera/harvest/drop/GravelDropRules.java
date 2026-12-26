package com.github.limingzxc.mitenewera.harvest.drop;

/**
 * GATHER-001/DIFF-P-031 selection only. Ordinary results delegate to the host's ordinary-drop adapter;
 * special results name an abstract candidate, never a spawned item or an inventory transaction.
 */
public final class GravelDropRules {

    private static final SpecialDrop[] MINERALS = { SpecialDrop.COPPER_NUGGET, SpecialDrop.SILVER_NUGGET,
        SpecialDrop.GOLD_NUGGET, SpecialDrop.OBSIDIAN_FRAGMENT, SpecialDrop.EMERALD_SHARD, SpecialDrop.DIAMOND_SHARD,
        SpecialDrop.MITHRIL_NUGGET };

    private GravelDropRules() {}

    /** A draw in [0,bound); no draw is made for an ordinary short circuit. */
    public interface RandomSource {

        int nextInt(int bound);
    }

    public enum OrdinaryReason {

        VILLAGE_ROAD,
        EXPLOSION,
        NON_PLAYER,
        RANDOM_ROLL
    }

    /** Abstract names require an explicit registered-item mapping before any host commit. */
    public enum SpecialDrop {

        FLINT,
        FLINT_FRAGMENT,
        COPPER_NUGGET,
        SILVER_NUGGET,
        GOLD_NUGGET,
        OBSIDIAN_FRAGMENT,
        EMERALD_SHARD,
        DIAMOND_SHARD,
        MITHRIL_NUGGET,
        ADAMANTIUM_NUGGET,
        QUARTZ_SHARD
    }

    /**
     * Invalid metadata and negative Fortune are rejected project boundaries. netherGravel is the
     * caller-resolved gravel identity, not the current dimension; identity resolution is outside this rule.
     */
    public static final class Facts {

        private final int metadata;
        private final boolean playerHarvest;
        private final boolean explosion;
        private final boolean netherGravel;
        private final int fortune;

        public Facts(int metadata, boolean playerHarvest, boolean explosion, boolean netherGravel, int fortune) {
            if (metadata < 0 || metadata > 15 || fortune < 0) {
                throw new IllegalArgumentException("Metadata must be in [0,15] and Fortune must be nonnegative");
            }
            this.metadata = metadata;
            this.playerHarvest = playerHarvest;
            this.explosion = explosion;
            this.netherGravel = netherGravel;
            this.fortune = fortune;
        }
    }

    /**
     * The first special selector uses >0 for the 2/3 flint family and its next draw uses ==0 for
     * complete flint. Those integer labels are project choices; only their probabilities are sourced.
     * The mineral chain's >0 selectors and order are documented. No bit-identical RNG claim is made.
     */
    public static Decision evaluate(Facts facts, RandomSource random) {
        if (facts == null || random == null) {
            throw new IllegalArgumentException("Gravel facts and a random source are required");
        }
        if (facts.metadata == 1) return ordinary(OrdinaryReason.VILLAGE_ROAD);
        if (facts.explosion) return ordinary(OrdinaryReason.EXPLOSION);
        if (!facts.playerHarvest) return ordinary(OrdinaryReason.NON_PLAYER);

        int fortune = Math.min(facts.fortune, 3);
        if (draw(random, 12 - 2 * fortune) > 2) return ordinary(OrdinaryReason.RANDOM_ROLL);
        if (draw(random, 3) > 0) {
            return special(draw(random, 16) == 0 ? SpecialDrop.FLINT : SpecialDrop.FLINT_FRAGMENT);
        }
        for (SpecialDrop mineral : MINERALS) {
            if (draw(random, 3) > 0) return special(mapMineral(mineral, facts.netherGravel));
        }
        return special(mapMineral(SpecialDrop.ADAMANTIUM_NUGGET, facts.netherGravel));
    }

    private static int draw(RandomSource random, int bound) {
        int value = random.nextInt(bound);
        if (value < 0 || value >= bound) {
            throw new IllegalArgumentException("Random draw must be in [0," + bound + ")");
        }
        return value;
    }

    private static SpecialDrop mapMineral(SpecialDrop mineral, boolean netherGravel) {
        if (!netherGravel) return mineral;
        switch (mineral) {
            case COPPER_NUGGET:
            case SILVER_NUGGET:
            case MITHRIL_NUGGET:
            case ADAMANTIUM_NUGGET:
                return SpecialDrop.GOLD_NUGGET;
            case OBSIDIAN_FRAGMENT:
            case EMERALD_SHARD:
            case DIAMOND_SHARD:
                return SpecialDrop.QUARTZ_SHARD;
            default:
                return mineral;
        }
    }

    private static Decision ordinary(OrdinaryReason reason) {
        return new Decision(reason, null);
    }

    private static Decision special(SpecialDrop drop) {
        return new Decision(null, drop);
    }

    /** Exactly one of ordinaryReason/specialDrop is present; quantities and side effects are absent. */
    public static final class Decision {

        private final OrdinaryReason ordinaryReason;
        private final SpecialDrop specialDrop;

        private Decision(OrdinaryReason ordinaryReason, SpecialDrop specialDrop) {
            this.ordinaryReason = ordinaryReason;
            this.specialDrop = specialDrop;
        }

        public boolean delegatesOrdinaryDrop() {
            return ordinaryReason != null;
        }

        /** Null for a special candidate. Ordinary delegation does not promise an actual gravel drop. */
        public OrdinaryReason getOrdinaryReason() {
            return ordinaryReason;
        }

        /** Null for ordinary delegation; never an ItemStack or a registered item identifier. */
        public SpecialDrop getSpecialDrop() {
            return specialDrop;
        }
    }
}
