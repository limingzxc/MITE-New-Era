package com.github.limingzxc.mitenewera.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Properties;

import org.junit.Test;

public class MetalTest {

    private static final String[] KEYS = { "copper", "silver", "gold", "iron", "mithril", "adamantium",
        "ancient_metal" };

    @Test
    public void recipeOrderAndDurabilityFollowTheMaterialTable() {
        float[] factors = { 4, 4, 4, 8, 64, 256, 16 };
        Metal[] metals = Metal.values();
        assertEquals(KEYS.length, metals.length);
        for (int i = 0; i < KEYS.length; i++) {
            assertEquals(KEYS[i], metals[i].key);
            assertEquals(KEYS[i], factors[i], metals[i].durability, 0f);
        }
    }

    @Test
    public void registrationPlanCapsOnlyTheKnownFamilies() {
        Map<String, OptionalInt> limits = R196ContentItems.materialLimits();
        assertEquals(34, limits.size());
        for (String key : KEYS) {
            assertEquals(key, OptionalInt.of(64), limits.get(key + "_nugget"));
            assertEquals(key, OptionalInt.of(8), limits.get(key + "_ingot"));
            assertEquals(key, OptionalInt.of(8), limits.get(key + "_chain"));
            assertEquals(key, OptionalInt.of(4), limits.get(key + "_block"));
        }
        for (String name : new String[] { "glass_shard", "flint_fragment", "obsidian_fragment", "emerald_shard",
            "diamond_shard", "quartz_shard" }) {
            assertEquals(name, OptionalInt.empty(), limits.get(name));
        }
        assertThrows(UnsupportedOperationException.class, limits::clear);
    }

    @Test
    public void bothLanguagesNameTheMaterialsBlocksAndBenches() throws IOException {
        for (String locale : new String[] { "zh_CN", "en_US" }) {
            Properties names = new Properties();
            try (InputStream stream = getClass().getResourceAsStream("/assets/mitenewera/lang/" + locale + ".lang")) {
                assertNotNull(locale, stream);
                names.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            }
            assertName(names, "item.mitenewera.glass_shard");
            for (String key : KEYS) {
                if (!key.equals("iron") && !key.equals("gold")) {
                    assertName(names, "item.mitenewera." + key + "_ingot");
                    assertName(names, "tile.mitenewera." + key + "_block");
                }
                if (!key.equals("gold")) assertName(names, "item.mitenewera." + key + "_nugget");
                assertName(names, "item.mitenewera." + key + "_chain");
                assertName(names, "tile.mitenewera." + key + "_bench");
            }
        }
    }

    private static void assertName(Properties names, String key) {
        assertTrue(
            key,
            !names.getProperty(key + ".name", "")
                .trim()
                .isEmpty());
    }
}
