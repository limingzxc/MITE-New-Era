package com.github.limingzxc.mitenewera.player.combat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.combat.SilverXpResistance.Kind;
import com.github.limingzxc.mitenewera.player.combat.SilverXpResistance.Piece;
import com.github.limingzxc.mitenewera.player.combat.SilverXpResistance.Slot;

public class SilverXpResistanceTest {

    @Test
    public void emptyAndNonSilverSlotsGiveNoResistance() {
        assertDrain(new SilverXpResistance(), 0.0, 60);
        assertDrain(fullSet(Kind.NON_SILVER), 0.0, 60);
    }

    @Test
    public void fullSilverHalvesTheDrain() {
        assertDrain(fullSet(Kind.SILVER), 1.0, 30);
    }

    @Test
    public void fullSilverChainBlocksOneQuarterOfTheDrain() {
        assertDrain(fullSet(Kind.SILVER_CHAIN), 0.5, 45);
    }

    @Test
    public void eachSlotHasItsOwnComponentCount() {
        assertEquals(43, single(Slot.HEAD, Kind.SILVER, 1.0).actualDrain(48));
        assertEquals(40, single(Slot.CHEST, Kind.SILVER, 1.0).actualDrain(48));
        assertEquals(41, single(Slot.LEGS, Kind.SILVER, 1.0).actualDrain(48));
        assertEquals(44, single(Slot.BOOTS, Kind.SILVER, 1.0).actualDrain(48));
    }

    @Test
    public void mixedPiecesContributeIndependentlyInAnyOrder() {
        Piece head = new Piece(Slot.HEAD, Kind.SILVER, 1.0);
        Piece chest = new Piece(Slot.CHEST, Kind.SILVER_CHAIN, 1.0);
        Piece legs = new Piece(Slot.LEGS, Kind.NON_SILVER, 1.0);
        Piece boots = new Piece(Slot.BOOTS, Kind.SILVER, 0.5);
        assertDrain(new SilverXpResistance(head, chest, legs, boots), 11.0 / 24, 46);
        assertDrain(new SilverXpResistance(boots, legs, chest, head), 11.0 / 24, 46);
    }

    @Test
    public void suppliedConditionScalesOnlyTheEquippedPiece() {
        assertDrain(single(Slot.CHEST, Kind.SILVER, 1.0), 8.0 / 24, 50);
        assertDrain(single(Slot.CHEST, Kind.SILVER, 0.5), 4.0 / 24, 55);
        assertDrain(single(Slot.CHEST, Kind.SILVER, 0.0), 0.0, 60);
        assertDrain(single(Slot.CHEST, Kind.SILVER_CHAIN, 0.5), 2.0 / 24, 58);
    }

    @Test
    public void roundsTheRemainingDrainAtAndAroundHalfPoints() {
        SilverXpResistance chain = fullSet(Kind.SILVER_CHAIN);
        assertEquals(2, chain.actualDrain(3));
        assertEquals(2, chain.actualDrain(2));
        assertEquals(1, chain.actualDrain(1));
        assertEquals(5, single(Slot.CHEST, Kind.SILVER, 0.500001).actualDrain(6));
        assertEquals(6, single(Slot.CHEST, Kind.SILVER, 0.5).actualDrain(6));
        assertEquals(6, single(Slot.CHEST, Kind.SILVER, 0.499999).actualDrain(6));
    }

    @Test
    public void mixedFourteenComponentsKeepTheExactHalfPoint() {
        SilverXpResistance mixed = new SilverXpResistance(
            new Piece(Slot.HEAD, Kind.SILVER, 1.0),
            new Piece(Slot.LEGS, Kind.SILVER, 1.0),
            new Piece(Slot.BOOTS, Kind.SILVER_CHAIN, 1.0));
        assertDrain(mixed, 14.0 / 24, 43);
    }

    @Test
    public void zeroAndLargeDrainsKeepIntegerPrecision() {
        assertEquals(0, fullSet(Kind.SILVER).actualDrain(0));
        assertEquals(Integer.MAX_VALUE, new SilverXpResistance().actualDrain(Integer.MAX_VALUE));
        assertEquals(1073741824, fullSet(Kind.SILVER).actualDrain(Integer.MAX_VALUE));
        assertEquals(16777217, new SilverXpResistance().actualDrain(16777217));
    }

    @Test
    public void rejectsMissingFactsAndRepeatedSlots() {
        assertThrows(IllegalArgumentException.class, () -> new SilverXpResistance((Piece[]) null));
        assertThrows(IllegalArgumentException.class, () -> new SilverXpResistance((Piece) null));
        assertThrows(IllegalArgumentException.class, () -> new Piece(null, Kind.SILVER, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new Piece(Slot.HEAD, null, 1.0));
        Piece first = new Piece(Slot.HEAD, Kind.SILVER, 1.0);
        Piece second = new Piece(Slot.HEAD, Kind.SILVER_CHAIN, 0.5);
        assertThrows(IllegalArgumentException.class, () -> new SilverXpResistance(first, second));
    }

    @Test
    public void rejectsInvalidMultipliersAndNegativeDrain() {
        for (double invalid : new double[] { -0.01, 1.01, Double.NaN, Double.NEGATIVE_INFINITY,
            Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> new Piece(Slot.CHEST, Kind.SILVER, invalid));
        }
        assertThrows(IllegalArgumentException.class, () -> new SilverXpResistance().actualDrain(-1));
    }

    @Test
    public void shadowUsesFullSilverAndChainResistance() {
        assertEquals(1.0, fullSet(Kind.SILVER).shadowAmount(2.0), 0.0);
        assertEquals(1.5, fullSet(Kind.SILVER_CHAIN).shadowAmount(2.0), 0.0);
    }

    @Test
    public void shadowWeightsMixedArmorByCondition() {
        SilverXpResistance mixed = new SilverXpResistance(
            new Piece(Slot.HEAD, Kind.SILVER, 1.0),
            new Piece(Slot.CHEST, Kind.SILVER_CHAIN, 0.5),
            new Piece(Slot.LEGS, Kind.SILVER, 0.0),
            new Piece(Slot.BOOTS, Kind.NON_SILVER, 1.0));
        // 5 + 2 covered components give 7/48 resistance.
        assertEquals(2.5625, mixed.shadowAmount(3.0), 0.0);
    }

    @Test
    public void shadowIsUnchangedWithoutSilver() {
        assertEquals(2.0, new SilverXpResistance().shadowAmount(2.0), 0.0);
        assertEquals(0.625, fullSet(Kind.NON_SILVER).shadowAmount(0.625), 0.0);
    }

    @Test
    public void shadowPreservesFractionsOnEachIndependentCall() {
        SilverXpResistance silver = fullSet(Kind.SILVER);
        assertEquals(0.0, silver.shadowAmount(0.0), 0.0);
        assertEquals(0.375, silver.shadowAmount(0.75), 0.0);
        assertEquals(0.375, silver.shadowAmount(0.75), 0.0);
    }

    @Test
    public void shadowRejectsNegativeAndNonFiniteAmounts() {
        SilverXpResistance silver = fullSet(Kind.SILVER);
        for (double invalid : new double[] { -0.01, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> silver.shadowAmount(invalid));
        }
    }

    private static SilverXpResistance single(Slot slot, Kind kind, double multiplier) {
        return new SilverXpResistance(new Piece(slot, kind, multiplier));
    }

    private static SilverXpResistance fullSet(Kind kind) {
        return new SilverXpResistance(
            new Piece(Slot.HEAD, kind, 1.0),
            new Piece(Slot.CHEST, kind, 1.0),
            new Piece(Slot.LEGS, kind, 1.0),
            new Piece(Slot.BOOTS, kind, 1.0));
    }

    private static void assertDrain(SilverXpResistance armor, double coverage, int expectedDrain) {
        assertEquals(coverage, armor.getCoverage(), 0.0);
        assertEquals(coverage / 2, armor.getResistance(), 0.0);
        assertEquals(expectedDrain, armor.actualDrain(60));
    }
}
