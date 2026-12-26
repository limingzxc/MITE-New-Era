package com.github.limingzxc.mitenewera.content;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;

/** GATHER-001 additions. Copper and the two vanilla items already have owners. */
public enum GravelMaterials {

    SILVER_NUGGET("silver_nugget", 64),
    MITHRIL_NUGGET("mithril_nugget", 64),
    ADAMANTIUM_NUGGET("adamantium_nugget", 64),
    FLINT_FRAGMENT("flint_fragment"),
    OBSIDIAN_FRAGMENT("obsidian_fragment"),
    EMERALD_SHARD("emerald_shard"),
    DIAMOND_SHARD("diamond_shard"),
    QUARTZ_SHARD("quartz_shard");

    private static final List<GravelMaterials> PLAN = Collections.unmodifiableList(Arrays.asList(values()));

    private final String registryName;
    private final OptionalInt stackLimit;

    GravelMaterials(String registryName) {
        this.registryName = registryName;
        this.stackLimit = OptionalInt.empty();
    }

    GravelMaterials(String registryName, int stackLimit) {
        this.registryName = registryName;
        this.stackLimit = OptionalInt.of(stackLimit);
    }

    public static List<GravelMaterials> registrationPlan() {
        return PLAN;
    }

    public String registryName() {
        return registryName;
    }

    /** DIFF-P-051 supplies a limit for nuggets. Empty preserves the host item default. */
    public OptionalInt stackLimit() {
        return stackLimit;
    }
}
