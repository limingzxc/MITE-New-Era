package com.github.limingzxc.mitenewera.world.portal;

import static com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Material.ADAMANTIUM_RUNE;
import static com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Material.MITHRIL_RUNE;
import static com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.encode;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.EnumSet;
import java.util.OptionalInt;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Corner;
import com.github.limingzxc.mitenewera.world.portal.RuneAddressRules.Material;

/** G04-09 / ADV-011. All inputs are already ordered a, b, c, d. */
public class RuneAddressRulesTest {

    @Test
    public void r1DistinctMetadataFollowTheSuppliedOrderForBothMaterials() {
        for (Material material : EnumSet.of(MITHRIL_RUNE, ADAMANTIUM_RUNE)) {
            assertEquals(0x4321, address(material, 1, 2, 3, 4));
            assertEquals(0x1234, address(material, 4, 3, 2, 1));
        }
    }

    @Test
    public void r2OnlyTwoOfAllMaterialCombinationsHaveAnAddress() {
        for (Material a : Material.values()) {
            for (Material b : Material.values()) {
                for (Material c : Material.values()) {
                    for (Material d : Material.values()) {
                        assertEligibility(a, b, c, d);
                    }
                }
            }
        }
    }

    @Test
    public void r3ZeroAndUnsignedMaximumAreBothValid() {
        for (Material material : EnumSet.of(MITHRIL_RUNE, ADAMANTIUM_RUNE)) {
            assertEquals(0, address(material, 0, 0, 0, 0));
            assertEquals(65535, address(material, 15, 15, 15, 15));
        }
    }

    @Test
    public void r3EveryAddressMatchesItsFourBaseSixteenDigits() {
        for (Material material : EnumSet.of(MITHRIL_RUNE, ADAMANTIUM_RUNE)) {
            for (int n = 0; n <= 65535; n++) {
                assertEquals(n, address(material, n % 16, n / 16 % 16, n / 256 % 16, n / 4096));
            }
        }
    }

    @Test
    public void r4InvalidMetadataCannotWrapIntoAnAddress() {
        for (int invalid : new int[] { -1, 16, Integer.MIN_VALUE, Integer.MAX_VALUE }) {
            assertThrows(IllegalArgumentException.class, () -> new Corner(MITHRIL_RUNE, invalid));
        }
    }

    @Test
    public void r4MissingMaterialOrCornerIsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> new Corner(null, 0));
        Corner rune = new Corner(ADAMANTIUM_RUNE, 0);
        assertThrows(IllegalArgumentException.class, () -> encode(null, rune, rune, rune));
        assertThrows(IllegalArgumentException.class, () -> encode(rune, null, rune, rune));
        assertThrows(IllegalArgumentException.class, () -> encode(rune, rune, null, rune));
        assertThrows(IllegalArgumentException.class, () -> encode(rune, rune, rune, null));
    }

    private static void assertEligibility(Material a, Material b, Material c, Material d) {
        EnumSet<Material> kinds = EnumSet.of(a, b, c, d);
        boolean valid = kinds.equals(EnumSet.of(MITHRIL_RUNE)) || kinds.equals(EnumSet.of(ADAMANTIUM_RUNE));
        OptionalInt actual = encode(new Corner(a, 0), new Corner(b, 0), new Corner(c, 0), new Corner(d, 0));
        assertEquals(a + "/" + b + "/" + c + "/" + d, valid ? OptionalInt.of(0) : OptionalInt.empty(), actual);
    }

    private static int address(Material material, int a, int b, int c, int d) {
        return encode(
            new Corner(material, a),
            new Corner(material, b),
            new Corner(material, c),
            new Corner(material, d)).getAsInt();
    }
}
