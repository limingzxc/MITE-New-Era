package com.github.limingzxc.mitenewera.harvest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

public class OreHardnessTest {

    @Test
    public void actualOreHardnessAndMinimumLevelsAreIndependentOfMaterialDefaults() {
        check(OreHardness.COAL, 1.2f, 2);
        check(OreHardness.COPPER, 2.5f, 2);
        check(OreHardness.SILVER, 2.5f, 2);
        check(OreHardness.GOLD, 2.4f, 2);
        check(OreHardness.IRON, 3f, 2);
        check(OreHardness.LAPIS, 3f, 2);
        check(OreHardness.QUARTZ, 3f, 2);
        check(OreHardness.EMERALD, 3f, 3);
        check(OreHardness.MITHRIL, 3.5f, 3);
        check(OreHardness.DIAMOND, 3f, 4);
        check(OreHardness.ADAMANTIUM, 4f, 4);
    }

    private static void check(OreHardness ore, float hardness, int level) {
        assertEquals(ore.name(), hardness, ore.target.getHardness(), 0f);
        assertEquals(ore.name(), level, ore.target.getMinimumHarvestLevel());
        assertTrue(ore.target.requiresTool());
    }

    @Test
    public void onlyGoldAdmitsTheAdditionalHostRockBit() {
        Set<String> names = new HashSet<>();
        for (OreHardness ore : OreHardness.values()) {
            assertTrue(names.add(ore.target.getBlockId()));
            for (int meta = -1; meta <= 16; meta++) {
                boolean allowed = meta == 0 || meta == 1 || (ore == OreHardness.GOLD && (meta == 2 || meta == 3));
                assertEquals(ore.name() + " " + meta, allowed, ore.supportsMetadata(meta));
            }
        }
        assertEquals(11, names.size());
    }
}
