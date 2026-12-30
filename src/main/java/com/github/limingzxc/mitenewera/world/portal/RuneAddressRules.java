package com.github.limingzxc.mitenewera.world.portal;

import java.util.OptionalInt;

/** G04-09 / ADV-011. The caller supplies corners in address order, lowest four bits first. */
public final class RuneAddressRules {

    private RuneAddressRules() {}

    public enum Material {
        MITHRIL_RUNE,
        ADAMANTIUM_RUNE,
        OTHER
    }

    public static final class Corner {

        private final Material material;
        private final int metadata;

        public Corner(Material material, int metadata) {
            if (material == null || metadata < 0 || metadata > 15) {
                throw new IllegalArgumentException("A corner requires a material and metadata in [0, 15]");
            }
            this.material = material;
            this.metadata = metadata;
        }
    }

    /** An empty result means the materials do not qualify. Zero is a valid address. */
    public static OptionalInt encode(Corner a, Corner b, Corner c, Corner d) {
        if (a == null || b == null || c == null || d == null) {
            throw new IllegalArgumentException("Four ordered corners are required");
        }
        Material material = a.material;
        if (material != Material.MITHRIL_RUNE && material != Material.ADAMANTIUM_RUNE) {
            return OptionalInt.empty();
        }
        if (material != b.material || material != c.material || material != d.material) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(a.metadata + (b.metadata << 4) + (c.metadata << 8) + (d.metadata << 12));
    }
}
