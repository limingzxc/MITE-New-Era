package com.github.limingzxc.mitenewera.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Set;

import org.junit.Test;

import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.SpecialDrop;

public class GravelMaterialsTest {

    @Test
    public void eachAdditionalCandidateResolvesOnceWithoutRegisteringVanillaOrCopper() {
        Set<String> names = new HashSet<>();
        for (GravelMaterials material : GravelMaterials.registrationPlan()) {
            assertTrue(names.add(material.registryName()));
        }
        assertEquals(
            new HashSet<>(
                Arrays.asList(
                    "flint_fragment",
                    "silver_nugget",
                    "mithril_nugget",
                    "adamantium_nugget",
                    "obsidian_fragment",
                    "emerald_shard",
                    "diamond_shard",
                    "quartz_shard")),
            names);
        for (SpecialDrop drop : SpecialDrop.values()) {
            if (drop == SpecialDrop.FLINT || drop == SpecialDrop.GOLD_NUGGET || drop == SpecialDrop.COPPER_NUGGET) {
                continue;
            }
            assertEquals(
                drop.name()
                    .toLowerCase(Locale.ROOT),
                GravelMaterials.valueOf(drop.name())
                    .registryName());
        }
        assertThrows(
            UnsupportedOperationException.class,
            () -> GravelMaterials.registrationPlan()
                .clear());
    }

    @Test
    public void onlyNuggetsReceiveAnExplicitStackLimit() {
        for (GravelMaterials material : GravelMaterials.registrationPlan()) {
            OptionalInt expected = material.registryName()
                .endsWith("_nugget") ? OptionalInt.of(64) : OptionalInt.empty();
            assertEquals(material.registryName(), expected, material.stackLimit());
        }
    }
}
