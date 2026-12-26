package com.github.limingzxc.mitenewera.harvest;

/** GATHER-004 actual ore registrations. Material defaults and storage blocks have separate rules. */
public enum OreHardness {

    COAL("minecraft:coal_ore", 1.2f, 2),
    COPPER("mitenewera:copper_ore", 2.5f, 2),
    SILVER("mitenewera:silver_ore", 2.5f, 2),
    GOLD("minecraft:gold_ore", 2.4f, 2),
    IRON("minecraft:iron_ore", 3f, 2),
    LAPIS("minecraft:lapis_ore", 3f, 2),
    QUARTZ("minecraft:quartz_ore", 3f, 2),
    EMERALD("minecraft:emerald_ore", 3f, 3),
    MITHRIL("mitenewera:mithril_ore", 3.5f, 3),
    DIAMOND("minecraft:diamond_ore", 3f, 4),
    ADAMANTIUM("mitenewera:adamantium_ore", 4f, 4);

    final String registryName;
    public final HarvestRules.Target target;

    OreHardness(String registryName, float hardness, int level) {
        this.registryName = registryName;
        target = new HarvestRules.Target(
            "block:" + registryName,
            "material:rock",
            hardness,
            level,
            true,
            false,
            false,
            false);
    }

    /** DIFF-P-032. Bit zero marks placement. Only gold has the additional host-rock bit. */
    public boolean supportsMetadata(int metadata) {
        return metadata >= 0 && metadata <= (this == GOLD ? 3 : 1);
    }
}
