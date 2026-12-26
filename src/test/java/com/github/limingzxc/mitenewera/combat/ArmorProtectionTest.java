package com.github.limingzxc.mitenewera.combat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.combat.ArmorProtection.Material;
import com.github.limingzxc.mitenewera.combat.ArmorProtection.Piece;
import com.github.limingzxc.mitenewera.combat.ArmorProtection.Slot;
import com.github.limingzxc.mitenewera.combat.ArmorProtection.Source;

public class ArmorProtectionTest {

    @Test
    public void fullSetsMatchAllNineMaterialValuesAndChainPenalty() {
        assertSet(Material.LEATHER, false, 2);
        assertSet(Material.RUSTED_IRON, false, 6);
        assertSet(Material.COPPER, false, 7);
        assertSet(Material.SILVER, false, 7);
        assertSet(Material.GOLD, false, 6);
        assertSet(Material.IRON, false, 8);
        assertSet(Material.ANCIENT_METAL, false, 8);
        assertSet(Material.MITHRIL, false, 9);
        assertSet(Material.ADAMANTIUM, false, 10);
        assertSet(Material.MITHRIL, true, 7);
    }

    @Test
    public void ironSlotWeightsUseTwentyFourComponents() {
        assertEquals(5 * 8 / 24.0F, iron(Slot.HEAD, 0), 0.0F);
        assertEquals(8 * 8 / 24.0F, iron(Slot.CHEST, 0), 0.0F);
        assertEquals(7 * 8 / 24.0F, iron(Slot.LEGS, 0), 0.0F);
        assertEquals(4 * 8 / 24.0F, iron(Slot.FEET, 0), 0.0F);
    }

    @Test
    public void pc017PlayerLosesProtectionAfterHalfAndAtLastPoint() {
        float full = 8 * 8 / 24.0F;
        assertEquals(full, iron(Slot.CHEST, 50), 0.0F);
        assertEquals(full * 0.98F, iron(Slot.CHEST, 51), 0.000001F);
        assertEquals(full * 0.5F, iron(Slot.CHEST, 75), 0.0F);
        assertEquals(full * 0.04F, iron(Slot.CHEST, 98), 0.000001F);
        assertEquals(0.0F, iron(Slot.CHEST, 99), 0.0F);
        assertEquals(0.0F, iron(Slot.CHEST, 100), 0.0F);
        Piece onePoint = new Piece(Slot.CHEST, Material.IRON, false, 0, 1, 0, 0, 0);
        check(ArmorProtection.snapshot(true, Source.ORDINARY, 0, -1, onePoint), full, full);
    }

    @Test
    public void nonPlayerHalfProtectionOverridesLastPointPenalty() {
        Piece worn = new Piece(Slot.CHEST, Material.MITHRIL, false, 99, 100, 0, 0, 0);
        check(ArmorProtection.snapshot(false, Source.ORDINARY, 0, -1, worn), 1.5F, 1.5F);
    }

    @Test
    public void separatesWearBasisFromSpecialNaturalAndPotionProtection() {
        Piece chest = new Piece(Slot.CHEST, Material.IRON, false, 75, 100, 1, 0, 0);
        Piece boots = new Piece(Slot.FEET, Material.GOLD, false, 0, 100, 0, 0.5F, 0);
        check(ArmorProtection.snapshot(true, Source.ORDINARY, 2, 1, chest, boots), 15.5F, 3);
        check(ArmorProtection.snapshot(true, Source.ORDINARY, 2, 0), 7, 0);
        check(ArmorProtection.snapshot(true, Source.ORDINARY, 0, -1), 0, 0);
    }

    @Test
    public void bypassRetainsApplicableSpecialProtectionUntilUnblockable() {
        Piece chest = new Piece(Slot.CHEST, Material.IRON, false, 75, 100, 0, 0.75F, 0);
        Piece feet = new Piece(Slot.FEET, Material.GOLD, false, 0, 100, 0, 0.5F, 0);
        check(ArmorProtection.snapshot(true, Source.BYPASS_MUNDANE, 2, 0, chest, feet), 8.5F, 0);
        check(ArmorProtection.snapshot(true, Source.UNBLOCKABLE, 2, 0, chest, feet), 7, 0);
    }

    @Test
    public void fallProtectionUsesFifteenIndependentOfBaseAndScalesWithWear() {
        Piece boots = new Piece(Slot.FEET, Material.IRON, false, 75, 100, 1, 0, 0.5F);
        check(ArmorProtection.snapshot(true, Source.BYPASS_MUNDANE, 0, -1, boots), 3.75F, 0);
        Piece worn = new Piece(Slot.FEET, Material.IRON, false, 99, 100, 1, 0, 1);
        check(ArmorProtection.snapshot(true, Source.BYPASS_MUNDANE, 0, -1, worn), 0, 0);
    }

    @Test
    public void rejectsInvalidDurabilityFractionsAndDuplicateSlots() {
        assertThrows(IllegalArgumentException.class, () -> iron(Slot.HEAD, -1));
        assertThrows(IllegalArgumentException.class, () -> new Piece(Slot.HEAD, Material.IRON, false, 0, 0, 0, 0, 0));
        assertThrows(
            IllegalArgumentException.class,
            () -> new Piece(Slot.HEAD, Material.IRON, false, 0, 100, Float.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Piece(Slot.HEAD, Material.IRON, false, 0, 100, 0, 2, 0));
        Piece chest = new Piece(Slot.CHEST, Material.IRON, false, 0, 100, 0, 0, 0);
        assertThrows(
            IllegalArgumentException.class,
            () -> ArmorProtection.snapshot(true, Source.ORDINARY, 0, -1, chest, chest));
    }

    private static void assertSet(Material material, boolean chain, float expected) {
        Piece[] pieces = new Piece[4];
        for (Slot slot : Slot.values()) {
            pieces[slot.ordinal()] = new Piece(slot, material, chain, 0, 100, 0, 0, 0);
        }
        check(ArmorProtection.snapshot(true, Source.ORDINARY, 0, -1, pieces), expected, expected);
        check(ArmorProtection.snapshot(false, Source.ORDINARY, 0, -1, pieces), expected / 2, expected / 2);
    }

    private static float iron(Slot slot, int damage) {
        Piece piece = new Piece(slot, Material.IRON, false, damage, 100, 0, 0, 0);
        ArmorProtection result = ArmorProtection.snapshot(true, Source.ORDINARY, 0, -1, piece);
        return result.totalProtection;
    }

    private static void check(ArmorProtection snapshot, float total, float wearBasis) {
        assertEquals(total, snapshot.totalProtection, 0.0F);
        assertEquals(wearBasis, snapshot.armorProtectionForWear, 0.0F);
    }
}
