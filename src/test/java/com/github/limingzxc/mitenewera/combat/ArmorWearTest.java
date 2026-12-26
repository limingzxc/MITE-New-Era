package com.github.limingzxc.mitenewera.combat;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.function.IntUnaryOperator;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules;

public class ArmorWearTest {

    @Test
    public void creativeUnblockableAndNoDamageableWearableDoNotDraw() {
        Gear gear = new Gear();
        gear.damage[1] = 0;
        assertEquals(0, ArmorWear.apply(5, true, false, gear, new Draws()).budget);
        assertEquals(0, ArmorWear.apply(5, false, true, gear, new Draws()).budget);
        assertEquals(0, ArmorWear.apply(5, false, false, new Gear(), new Draws()).budget);
        assertEquals(0, gear.calls);
    }

    @Test
    public void emptySlotCanConsumePartBeforeSolePieceTakesTheRest() {
        Gear gear = new Gear();
        gear.damage[3] = 0;
        ArmorWear.Result result = gear.apply(5.9F, 4, 0, 5, 1, 4, 3);
        assertEquals(5, result.budget);
        assertEquals(2, result.unassigned);
        assertEquals(3, result.actualDamage);
        assertEquals(3, gear.damage[3]);
        assertTrue(result.lostDurability);
        assertFalse(result.destroyed);
    }

    @Test
    public void missedSlotCanConsumeEntireMinimumBudgetWithoutDamage() {
        Gear gear = new Gear();
        gear.damage[0] = 0;
        for (float amount : new float[] { 0, 0.99F, 1 }) {
            ArmorWear.Result result = gear.apply(amount, 4, 2, 1, 0);
            assertEquals(1, result.budget);
            assertEquals(1, result.unassigned);
            assertEquals(0, result.actualDamage);
            assertFalse(result.lostDurability);
            assertFalse(result.destroyed);
        }
        assertEquals(0, gear.calls);
    }

    @Test
    public void multiplePiecesAllowRepeatedDrawsAndSpendUnscaledInternalUnits() {
        Gear gear = new Gear();
        gear.damage[0] = 0;
        gear.damage[2] = 0;
        ArmorWear.Result result = gear.apply(7, 4, 2, 7, 0, 4, 2, 6, 1, 4, 0, 4, 3);
        assertArrayEquals(new int[] { 4, -1, 3, -1 }, gear.damage);
        assertEquals(3, gear.calls);
        assertEquals(0, result.unassigned);
        assertEquals(7, result.actualDamage);
    }

    @Test
    public void resistanceAndWornCapConsumeBudgetWithoutNegativeResult() {
        Gear gear = new Gear();
        gear.damage[1] = 5;
        gear.unbreaking = 1;
        ArmorWear.Result resisted = gear.apply(3, 4, 1);
        assertEquals(3, gear.resistanceDraws);
        assertEquals(5, gear.damage[1]);
        assertEquals(0, resisted.unassigned);
        assertEquals(0, resisted.actualDamage);
        assertFalse(resisted.lostDurability);
        gear.unbreaking = 0;
        gear.damage[1] = 99;
        ArmorWear.Result capped = gear.apply(8, 4, 1);
        assertEquals(99, gear.damage[1]);
        assertFalse(capped.lostDurability);
        assertFalse(capped.destroyed);
    }

    @Test
    public void destructionChangesLaterSlotChoicesAndSurvivesResultMerging() {
        Gear gear = new Gear();
        gear.acid = true;
        gear.damage[1] = 99;
        gear.damage[3] = 0;
        ArmorWear.Result result = gear.apply(6, 4, 1, 6, 1, 4, 1, 4, 0, 4, 3);
        assertEquals(2, gear.calls);
        assertArrayEquals(new int[] { -1, -1, -1, 3 }, gear.damage);
        assertEquals(1, result.unassigned);
        assertEquals(4, result.actualDamage);
        assertTrue(result.lostDurability);
        assertTrue(result.destroyed);
    }

    @Test
    public void rejectsNonFiniteOrOutOfRangeBudgetsAndDraws() {
        Gear gear = new Gear();
        gear.damage[0] = 0;
        for (float amount : new float[] { -1, Float.NaN, Float.POSITIVE_INFINITY, 0x1.0p31F }) {
            assertThrows(IllegalArgumentException.class, () -> gear.apply(amount));
        }
        assertThrows(IllegalArgumentException.class, () -> gear.apply(2, 4, 4));
        assertThrows(IllegalArgumentException.class, () -> gear.apply(2, 4, 1, 2, -1));
        assertEquals(0, gear.calls);
    }

    private static final class Gear implements ArmorWear.Equipment {

        private final int[] damage = { -1, -1, -1, -1 };
        private boolean acid;
        private float unbreaking;
        private int resistanceDraws;
        private int calls;

        private ArmorWear.Result apply(float amount, int... script) {
            Draws draws = new Draws(script);
            ArmorWear.Result result = ArmorWear.apply(amount, false, false, this, draws);
            assertEquals(script.length, draws.index);
            return result;
        }

        @Override
        public boolean hasDamageableWearable() {
            for (int value : damage) {
                if (value >= 0) return true;
            }
            return false;
        }

        @Override
        public boolean isArmor(int slot) {
            return damage[slot] >= 0;
        }

        @Override
        public ItemDamageRules.Result damage(int slot, int amount) {
            calls++;
            ItemDamageRules.Result result = ItemDamageRules.evaluate(
                new ItemDamageRules.ItemState(100, damage[slot], 1, unbreaking),
                amount,
                new ItemDamageRules.SourceFacts(acid, false, false, false),
                new ItemDamageRules.MaterialFacts(true, false, true),
                new ItemDamageRules.OwnerFacts(true, false, true, false, false),
                () -> {
                    resistanceDraws++;
                    return 0.74F;
                });
            damage[slot] = result.isDestroyed() ? -1 : result.getDamage();
            return result;
        }
    }

    /** Alternating expected exclusive bound and draw. */
    private static final class Draws implements IntUnaryOperator {

        private final int[] script;
        private int index;

        private Draws(int... script) {
            this.script = script;
        }

        @Override
        public int applyAsInt(int bound) {
            assertEquals(script[index++], bound);
            return script[index++];
        }
    }
}
