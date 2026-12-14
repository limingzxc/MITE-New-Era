package com.github.limingzxc.mitenewera.player.combat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.combat.SilverXpResistance.Kind;
import com.github.limingzxc.mitenewera.player.combat.SilverXpResistance.Piece;
import com.github.limingzxc.mitenewera.player.combat.SilverXpResistance.Slot;

public class SilverPoisonResistanceTest {

    @Test
    public void noSilverLeavesPoisonUnchanged() {
        assertEquals(0.625, new SilverXpResistance().poisonAmount(0.625), 0.0);
        assertEquals(0.625, fullSet(Kind.NON_SILVER).poisonAmount(0.625), 0.0);
    }

    @Test
    public void fullSetsPreserveFractionalPoison() {
        SilverXpResistance silver = fullSet(Kind.SILVER);
        assertEquals(0.0, silver.poisonAmount(0.0), 0.0);
        assertEquals(0.375, silver.poisonAmount(0.75), 0.0);
        assertEquals(0.5625, fullSet(Kind.SILVER_CHAIN).poisonAmount(0.75), 0.0);
    }

    @Test
    public void mixedArmorWeightsEachSilverPieceByItsOwnCondition() {
        SilverXpResistance mixed = new SilverXpResistance(
            new Piece(Slot.HEAD, Kind.SILVER, 1.0),
            new Piece(Slot.CHEST, Kind.SILVER_CHAIN, 0.5),
            new Piece(Slot.LEGS, Kind.NON_SILVER, 1.0),
            new Piece(Slot.BOOTS, Kind.SILVER, 0.25));
        // 5 + 2 + 0 + 1 covered components give 8/48 resistance.
        assertEquals(1.25, mixed.poisonAmount(1.5), 0.0);
    }

    @Test
    public void chestProtectionFallsToZeroWithCondition() {
        assertEquals(2.5, new SilverXpResistance(new Piece(Slot.CHEST, Kind.SILVER, 1.0)).poisonAmount(3.0), 0.0);
        assertEquals(2.75, new SilverXpResistance(new Piece(Slot.CHEST, Kind.SILVER, 0.5)).poisonAmount(3.0), 0.0);
        assertEquals(3.0, new SilverXpResistance(new Piece(Slot.CHEST, Kind.SILVER, 0.0)).poisonAmount(3.0), 0.0);
    }

    @Test
    public void repeatedPoisonIsIndependentOfXpRoundingAndShadow() {
        SilverXpResistance mixed = new SilverXpResistance(
            new Piece(Slot.HEAD, Kind.SILVER, 1.0),
            new Piece(Slot.LEGS, Kind.SILVER, 1.0),
            new Piece(Slot.BOOTS, Kind.SILVER_CHAIN, 1.0));
        // 14/48 resistance leaves 42.5. Only XP rounds to 43.
        assertEquals(42.5, mixed.poisonAmount(60.0), 1e-12);
        assertEquals(43, mixed.actualDrain(60));
        assertEquals(42.5, mixed.shadowAmount(60.0), 1e-12);
        assertEquals(42.5, mixed.poisonAmount(60.0), 1e-12);
    }

    @Test
    public void rejectsNegativeAndNonFinitePoison() {
        SilverXpResistance silver = fullSet(Kind.SILVER);
        for (double invalid : new double[] { -0.01, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> silver.poisonAmount(invalid));
        }
    }

    private static SilverXpResistance fullSet(Kind kind) {
        return new SilverXpResistance(
            new Piece(Slot.HEAD, kind, 1.0),
            new Piece(Slot.CHEST, kind, 1.0),
            new Piece(Slot.LEGS, kind, 1.0),
            new Piece(Slot.BOOTS, kind, 1.0));
    }
}
