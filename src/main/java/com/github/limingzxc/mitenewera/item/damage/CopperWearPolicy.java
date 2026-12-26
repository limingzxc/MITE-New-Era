package com.github.limingzxc.mitenewera.item.damage;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import com.github.limingzxc.mitenewera.harvest.HarvestRules;
import com.github.limingzxc.mitenewera.harvest.OreHardness;

/** EQUIP-001 and DIFF-E-089. Values are internal durability units. */
final class CopperWearPolicy {

    static final int CAPACITY = 4 * 3 * 4 * 100;

    // Temporary project choice: Forge 1.7.10 ItemTool.hitEntity until a pickaxe attack rate is defined.
    static final int MELEE_COST = 2;

    // DIFF-P-003/004 give the usual efficiency but no pickaxe-specific override or decay rate.
    // Provisional trial choices: base 4 and block decay 1. EQUIP-002 supplies copper level 2 and factor 1.75.
    static final HarvestRules.Tool PICKAXE = new HarvestRules.Tool(
        Collections.emptySet(),
        oreIds(),
        2,
        true,
        4.0f,
        1.75f,
        1.0f,
        true);

    private CopperWearPolicy() {}

    // GATHER-004. Match a known ore first, then let Tool check the minimum level for that ore.
    private static Set<String> oreIds() {
        Set<String> ids = new HashSet<>();
        for (OreHardness ore : OreHardness.values()) ids.add(ore.target.getBlockId());
        return ids;
    }

    static float unbreakingFraction(int level) {
        return Math.max(0, Math.min(level, 5)) / 5.0f;
    }

    static boolean isLive(int count, int damage) {
        return count == 1 && damage >= 0 && damage < CAPACITY;
    }

    static boolean stillBlocked(long nowNanos, long untilNanos) {
        return untilNanos - nowNanos > 0;
    }
}
