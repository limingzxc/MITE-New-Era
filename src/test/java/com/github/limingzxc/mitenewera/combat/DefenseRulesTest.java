package com.github.limingzxc.mitenewera.combat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;

import org.junit.Test;

public class DefenseRulesTest {

    @Test
    public void pc014UsesProtectionBeforeWearAndAppliesPiercingAfterWear() {
        Hit hit = new Hit(8, 8);
        assertEquals(7, hit.playerHit(10, 1), 0);
        assertEquals(8, hit.armorBudget, 0);
        assertEquals(Arrays.asList("total", "armor", "wear"), hit.events);
    }

    @Test
    public void piercingOffsetsAllProtectionButCannotAmplifyDamage() {
        Hit hit = new Hit(8, 2);
        assertEquals(7, hit.playerHit(10, 1), 0);
        assertEquals(2, hit.armorBudget, 0);
        assertEquals(3, new Hit(8, 2).playerHit(10, 0.2F), 0);
        assertEquals(10, new Hit(2, 2).playerHit(10, 1), 0);
    }

    @Test
    public void pc015SamplesStrictlyBelowOneFifthAfterWearAndStopsOnSuccess() {
        Hit miss = new Hit(6, 6, 0.2, 0.2, 0.2);
        assertEquals(1, miss.playerHit(4, 0), 0);
        assertEquals(Arrays.asList("total", "armor", "wear", "roll", "roll", "roll"), miss.events);
        Hit immune = new Hit(6, 6, 0.2, 0.199);
        assertEquals(0, immune.playerHit(4, 0), 0);
        assertEquals(Arrays.asList("total", "armor", "wear", "roll", "roll"), immune.events);
        assertEquals(4, immune.armorBudget, 0);
    }

    @Test
    public void immunityStartsAtEqualityAndTruncatesFractionalSurplusAfterPiercing() {
        assertEquals(0, new Hit(4, 0, 0.1).playerHit(4, 0), 0);
        assertEquals(1, new Hit(3.99F, 0).playerHit(4, 0), 0);
        Hit fractional = new Hit(6.75F, 1, 0.7, 0.7);
        assertEquals(1, fractional.playerHit(4, 0.2F), 0);
        assertEquals(2, fractional.draws);
    }

    @Test
    public void blockingWearsToolFirstAndCapsArmorBudgetAtHalvedAmount() {
        Hit hit = new Hit(6, 6);
        assertEquals(3.5F, DefenseRules.apply(9, true, false, false, true, true, 1, hit, hit), 0);
        assertEquals(Arrays.asList("tool", "total", "armor", "wear"), hit.events);
        assertEquals(4.5F, hit.toolAmount, 0);
        assertEquals(4.5F, hit.armorBudget, 0);
        Hit minimum = new Hit(0, 0);
        assertEquals(1, DefenseRules.apply(1, true, false, false, true, true, 0, minimum, minimum), 0);
        assertEquals(1, minimum.toolAmount, 0);
    }

    @Test
    public void distinguishesBlockingWithoutToolAndHoldingWithoutBlocking() {
        Hit empty = new Hit(1, 1);
        assertEquals(4, DefenseRules.apply(10, true, false, false, false, true, 0, empty, empty), 0);
        assertEquals(Arrays.asList("total", "armor", "wear"), empty.events);
        Hit held = new Hit(1, 1);
        assertEquals(9, DefenseRules.apply(10, true, false, false, true, false, 0, held, held), 0);
        assertEquals(Arrays.asList("total", "armor", "wear"), held.events);
    }

    @Test
    public void bypassingMundaneArmorSkipsBlockingButKeepsOtherProtection() {
        Hit hit = new Hit(3, 0);
        assertEquals(7, DefenseRules.apply(10, true, false, true, true, true, 0, hit, hit), 0);
        assertEquals(Arrays.asList("total", "armor", "wear"), hit.events);
        assertEquals(0, hit.armorBudget, 0);
    }

    @Test
    public void nonPlayerSkipsBothBlockingAndImmunity() {
        Hit hit = new Hit(6, 5);
        assertEquals(1, DefenseRules.apply(4, false, false, false, true, true, 0, hit, hit), 0);
        assertEquals(Arrays.asList("total", "armor", "wear"), hit.events);
        assertEquals(4, hit.armorBudget, 0);
    }

    @Test
    public void nonPositiveAndAbsoluteAmountsBypassAllDefenseCallbacks() {
        Hit hit = new Hit(5, 5);
        assertEquals(0, hit.playerHit(0, 0), 0);
        assertEquals(0, DefenseRules.apply(-1, true, true, false, true, true, 0, hit, hit), 0);
        assertEquals(0.5F, DefenseRules.apply(0.5F, true, true, false, true, true, 0, hit, hit), 0);
        assertEquals(0, hit.events.size());
    }

    @Test
    public void rejectsInvalidDrawsInsteadOfGrantingImmunity() {
        for (double draw : new double[] { -0.1, 1, Double.NaN }) {
            assertThrows(IllegalArgumentException.class, () -> new Hit(6, 4, draw).playerHit(4, 0));
        }
    }

    @Test
    public void rejectsInvalidInputsBeforeArmorWearOrRandomDraws() {
        Hit hit = new Hit(1, 1);
        assertThrows(IllegalArgumentException.class, () -> hit.playerHit(Float.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> hit.playerHit(1, -0.1F));
        assertThrows(IllegalArgumentException.class, () -> hit.playerHit(1, 1.1F));
        assertEquals(0, hit.events.size());
        Hit infinite = new Hit(Float.POSITIVE_INFINITY, 1);
        assertThrows(IllegalArgumentException.class, () -> infinite.playerHit(1, 0));
        assertEquals(Arrays.asList("total", "armor"), infinite.events);
        assertThrows(IllegalArgumentException.class, () -> new Hit(1, -1).playerHit(1, 0));
    }

    private static final class Hit implements DefenseRules.Target, DoubleSupplier {

        final List<String> events = new ArrayList<>();
        final float armor;
        final double[] rolls;
        float total;
        float armorBudget;
        float toolAmount;
        int draws;

        Hit(float total, float armor, double... rolls) {
            this.total = total;
            this.armor = armor;
            this.rolls = rolls;
        }

        float playerHit(float amount, float piercing) {
            return DefenseRules.apply(amount, true, false, false, false, false, piercing, this, this);
        }

        @Override
        public void wearHeldTool(float amount) {
            events.add("tool");
            toolAmount = amount;
        }

        @Override
        public float totalProtection() {
            events.add("total");
            return total;
        }

        @Override
        public float armorProtectionForWear() {
            events.add("armor");
            return armor;
        }

        @Override
        public void wearArmor(float budget) {
            events.add("wear");
            armorBudget = budget;
            total = 0;
        }

        @Override
        public double getAsDouble() {
            events.add("roll");
            return rolls[draws++];
        }
    }
}
