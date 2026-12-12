package com.github.limingzxc.mitenewera.item.damage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.Breakage;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.Gate;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.ItemState;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.MaterialFacts;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.OwnerFacts;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.RandomSource;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.Result;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.SourceFacts;

public class ItemDamageRulesTest {

    private static final SourceFacts GENERIC = new SourceFacts(false, false, false, false);
    private static final SourceFacts ACID = new SourceFacts(true, false, false, false);
    private static final SourceFacts ENZYME = new SourceFacts(false, true, false, false);
    private static final SourceFacts FIRE = new SourceFacts(false, false, true, false);
    private static final SourceFacts LAVA = new SourceFacts(false, false, false, true);
    private static final MaterialFacts ORDINARY = new MaterialFacts(true, false, false);
    private static final MaterialFacts LEATHER = new MaterialFacts(true, true, false);
    private static final MaterialFacts METAL = new MaterialFacts(true, false, true);
    private static final OwnerFacts INVENTORY = new OwnerFacts(true, false, false, false, false);
    private static final OwnerFacts WORN = new OwnerFacts(true, false, true, false, false);
    private static final OwnerFacts HELD = new OwnerFacts(true, false, false, true, false);

    @Test
    public void nonPositiveDamageAndNonDamageableItemsReturnExplicitNoOpWithoutRandom() {
        for (int amount : new int[] { Integer.MIN_VALUE, -1, 0 }) {
            Result result = evaluate(new ItemState(100, 5, 1, 1), amount, GENERIC, ORDINARY, INVENTORY);
            assertEquals(Gate.NON_POSITIVE_DAMAGE, result.getGate());
            assertEquals(5, result.getDamage());
            assertFalse(result.lostDurability());
            assertFalse(result.isDestroyed());
        }
        Result nonDamageable = evaluate(new ItemState(0, 0, 4, 1), 10, GENERIC, ORDINARY, INVENTORY);
        assertEquals(Gate.NOT_DAMAGEABLE, nonDamageable.getGate());
        assertEquals(4, nonDamageable.getOriginalItemsRemaining());
    }

    @Test
    public void materialImmunityRejectsEvenDestructiveSourcesBeforeModifiersOrDraws() {
        MaterialFacts immune = new MaterialFacts(false, true, true);
        Result result = evaluate(new ItemState(100, 99, 1, 1), Integer.MAX_VALUE, LAVA, immune, WORN);
        assertEquals(Gate.MATERIAL_IMMUNE, result.getGate());
        assertEquals(99, result.getDamage());
        assertEquals(0, result.getModifiedDamage());
        assertFalse(result.isDestroyed());
    }

    @Test
    public void creativePlayerDoesNotDamageOrDrawEvenWithLavaAndDecayCurse() {
        OwnerFacts creative = new OwnerFacts(true, true, true, false, true);
        Result result = evaluate(new ItemState(100, 99, 1, 1), Integer.MAX_VALUE, LAVA, METAL, creative);
        assertEquals(Gate.CREATIVE_PLAYER, result.getGate());
        assertEquals(0, result.getActualDamage());
    }

    @Test
    public void eachPointUsesThreeQuartersOfTheLevelFractionWithStrictThreshold() {
        Draws draws = new Draws(Math.nextDown(0.375f), 0.375f, 0.99f, 0.0f);
        Result result = ItemDamageRules
            .evaluate(new ItemState(100, 10, 1, 0.5f), 4, GENERIC, ORDINARY, INVENTORY, draws);
        assertEquals(2, result.getResistedDamage());
        assertEquals(2, result.getActualDamage());
        assertEquals(12, result.getDamage());
        draws.assertExhausted(4);
    }

    @Test
    public void fullFractionResistsAtPointSevenFiveRatherThanVanillaLevelProbability() {
        Draws draws = new Draws(Math.nextDown(0.75f), 0.75f, 0.5f, 0.9f);
        Result result = ItemDamageRules
            .evaluate(new ItemState(100, 0, 1, 1.0f), 4, GENERIC, ORDINARY, INVENTORY, draws);
        assertEquals(2, result.getResistedDamage());
        assertEquals(2, result.getActualDamage());
        draws.assertExhausted(4);
    }

    @Test
    public void zeroFractionConsumesNoRandomAndFullResistanceIsNotDurabilityLoss() {
        Result noEnchantment = evaluate(new ItemState(100, 5, 1, 0), 3, GENERIC, ORDINARY, INVENTORY);
        assertEquals(8, noEnchantment.getDamage());
        Draws draws = new Draws(0, 0, 0);
        Result resisted = ItemDamageRules.evaluate(new ItemState(100, 5, 1, 1), 3, GENERIC, ORDINARY, INVENTORY, draws);
        assertEquals(Gate.OPEN, resisted.getGate());
        assertEquals(3, resisted.getResistedDamage());
        assertFalse(resisted.lostDurability());
        assertFalse(resisted.isDestroyed());
        draws.assertExhausted(3);
    }

    @Test
    public void wornEquipmentStopsAtMaxMinusOneAndAnAlreadyProtectedItemLosesNothing() {
        Result first = evaluate(new ItemState(100, 97, 1, 0), 10, GENERIC, ORDINARY, WORN);
        assertEquals(99, first.getDamage());
        assertEquals(2, first.getActualDamage());
        assertTrue(first.isDestructionPrevented());
        assertFalse(first.isDestroyed());
        Result again = evaluate(new ItemState(100, 99, 1, 0), 10, GENERIC, ORDINARY, WORN);
        assertEquals(0, again.getActualDamage());
        assertFalse(again.lostDurability());
        Result minimum = evaluate(new ItemState(1, 0, 1, 0), 10, GENERIC, ORDINARY, WORN);
        assertEquals(0, minimum.getDamage());
        assertFalse(minimum.isDestroyed());
    }

    @Test
    public void inventoryAndHeldItemsHaveNoAutomaticProtectionAndBreakAtTheExactMaximum() {
        Result inventory = evaluate(new ItemState(100, 99, 1, 0), 1, GENERIC, ORDINARY, INVENTORY);
        assertTrue(inventory.isDestroyed());
        assertTrue(inventory.lostDurability());
        assertEquals(100, inventory.getDamage());
        assertEquals(Breakage.REMOVE_ONE_ITEM, inventory.getBreakage());
        Result held = evaluate(new ItemState(100, 99, 1, 0), 1, GENERIC, ORDINARY, HELD);
        assertEquals(Breakage.CONVERT_ONE_HELD_ITEM, held.getBreakage());
    }

    @Test
    public void acidAndEnzymeCancelWornProtectionWhenTheMaterialIsSusceptible() {
        for (SourceFacts source : new SourceFacts[] { ACID, ENZYME }) {
            Result result = evaluate(new ItemState(100, 99, 1, 0), 1, source, ORDINARY, WORN);
            assertFalse(result.isDestructionPrevented());
            assertTrue(result.isDestroyed());
            assertEquals(1, result.getActualDamage());
        }
    }

    @Test
    public void fireCancelsLeatherProtectionButDoesNotCancelOtherSusceptibleMaterials() {
        Result leather = evaluate(new ItemState(100, 99, 1, 0), 1, FIRE, LEATHER, WORN);
        assertTrue(leather.isDestroyed());
        Result metal = evaluate(new ItemState(100, 99, 1, 0), 1, FIRE, METAL, WORN);
        assertTrue(metal.isDestructionPrevented());
        assertFalse(metal.isDestroyed());
        assertEquals(1, metal.getModifiedDamage());
    }

    @Test
    public void nonFireLavaCancelsProtectionAndScalesOnlyWornMetalByTen() {
        Result metal = evaluate(new ItemState(100, 85, 1, 0), 2, LAVA, METAL, WORN);
        assertEquals(20, metal.getModifiedDamage());
        assertEquals(15, metal.getActualDamage());
        assertTrue(metal.isDestroyed());
        Result ordinary = evaluate(new ItemState(100, 0, 1, 0), 2, LAVA, ORDINARY, WORN);
        assertEquals(2, ordinary.getModifiedDamage());
        assertFalse(ordinary.isDestructionPrevented());
        Result inventory = evaluate(new ItemState(100, 0, 1, 0), 2, LAVA, METAL, INVENTORY);
        assertEquals(2, inventory.getActualDamage());
        Result held = evaluate(new ItemState(100, 0, 1, 0), 2, LAVA, METAL, HELD);
        assertEquals(2, held.getActualDamage());
    }

    @Test
    public void fireBranchTakesPrecedenceWhenSourceAlsoReportsLava() {
        SourceFacts fireAndLava = new SourceFacts(false, false, true, true);
        Result metal = evaluate(new ItemState(100, 0, 1, 0), 2, fireAndLava, METAL, WORN);
        assertEquals(2, metal.getModifiedDamage());
        assertTrue(metal.isDestructionPrevented());
        Result leather = evaluate(new ItemState(100, 99, 1, 0), 1, fireAndLava, LEATHER, WORN);
        assertTrue(leather.isDestroyed());
    }

    @Test
    public void lavaAndDecayMultipliersPrecedePerPointResistance() {
        OwnerFacts cursed = new OwnerFacts(true, false, true, false, true);
        float[] values = new float[20];
        for (int i = 0; i < values.length; i++) {
            values[i] = i % 2 == 0 ? 0.0f : 0.75f;
        }
        Draws draws = new Draws(values);
        Result result = ItemDamageRules.evaluate(new ItemState(100, 0, 1, 1), 1, LAVA, METAL, cursed, draws);
        assertEquals(20, result.getModifiedDamage());
        assertEquals(10, result.getResistedDamage());
        assertEquals(10, result.getActualDamage());
        draws.assertExhausted(20);
    }

    @Test
    public void decayAlsoDoublesDamageWithoutTheLavaModifier() {
        OwnerFacts cursed = new OwnerFacts(true, false, false, true, true);
        Result result = evaluate(new ItemState(100, 0, 1, 0), 3, GENERIC, ORDINARY, cursed);
        assertEquals(6, result.getModifiedDamage());
        assertEquals(6, result.getActualDamage());
    }

    @Test
    public void heldBreakageRequestsOneConversionAndBlocksPickupOnlyIfTheResultingHandIsEmpty() {
        Result result = evaluate(new ItemState(100, 99, 3, 0), 1000, GENERIC, ORDINARY, HELD);
        assertEquals(Breakage.CONVERT_ONE_HELD_ITEM, result.getBreakage());
        assertEquals(2, result.getOriginalItemsRemaining());
        assertTrue(result.requiresHeldResidueLookup());
        assertEquals(0, result.pickupBlockMillisAfterConversion(false));
        assertEquals(1500, result.pickupBlockMillisAfterConversion(true));
        assertEquals(1, result.getActualDamage());
    }

    @Test
    public void nonHeldBreakageRemovesOneAndMobEquipmentRequestsSlotClearing() {
        Result inventory = evaluate(new ItemState(100, 99, 2, 0), 10, ACID, ORDINARY, INVENTORY);
        assertEquals(Breakage.REMOVE_ONE_ITEM, inventory.getBreakage());
        assertEquals(1, inventory.getOriginalItemsRemaining());
        assertFalse(inventory.requiresHeldResidueLookup());
        assertEquals(0, inventory.pickupBlockMillisAfterConversion(true));
        OwnerFacts mob = new OwnerFacts(false, false, true, false, false);
        Result equipment = evaluate(new ItemState(100, 99, 1, 0), 10, ACID, ORDINARY, mob);
        assertEquals(Breakage.CLEAR_MOB_EQUIPMENT, equipment.getBreakage());
        assertEquals(0, equipment.getOriginalItemsRemaining());
    }

    @Test
    public void damageRemainsIntegerAcrossShortBoundariesAndHighTierValues() {
        int[] initialDamage = { 32766, 32767, 32768, 65534, 65535, 76800 };
        for (int damage : initialDamage) {
            Result result = evaluate(new ItemState(268800, damage, 1, 0), 2, GENERIC, ORDINARY, INVENTORY);
            assertEquals(damage + 2, result.getDamage());
            assertEquals(2, result.getActualDamage());
        }
        Result intLimit = evaluate(
            new ItemState(Integer.MAX_VALUE, Integer.MAX_VALUE - 2, 1, 0),
            10,
            GENERIC,
            ORDINARY,
            INVENTORY);
        assertEquals(Integer.MAX_VALUE, intLimit.getDamage());
        assertEquals(2, intLimit.getActualDamage());
        assertTrue(intLimit.isDestroyed());
    }

    @Test
    public void randomIsDrawnForAllModifiedPointsBeforeTheProtectionLimitAsAProjectContract() {
        Draws draws = new Draws(0.8f, 0.8f, 0.8f);
        Result result = ItemDamageRules.evaluate(new ItemState(2, 1, 1, 1), 3, GENERIC, ORDINARY, WORN, draws);
        assertEquals(1, result.getDamage());
        assertEquals(0, result.getActualDamage());
        draws.assertExhausted(3);
    }

    @Test
    public void modifierOverflowIsRejectedBeforeAnyRandomRatherThanWrapping() {
        ItemState item = new ItemState(100, 0, 1, 1);
        OwnerFacts cursed = new OwnerFacts(true, false, false, true, true);
        assertThrows(
            ArithmeticException.class,
            () -> ItemDamageRules.evaluate(item, Integer.MAX_VALUE, GENERIC, ORDINARY, cursed, new Draws()));
        assertThrows(
            ArithmeticException.class,
            () -> ItemDamageRules.evaluate(item, Integer.MAX_VALUE, LAVA, METAL, WORN, new Draws()));
    }

    @Test
    public void invalidFactsAndMissingRequiredObjectsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ItemState(-1, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new ItemState(0, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new ItemState(10, 10, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new ItemState(10, -1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new ItemState(10, 0, 0, 0));
        for (float fraction : new float[] { -0.1f, 1.1f, Float.NaN, Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> new ItemState(10, 0, 1, fraction));
        }
        assertThrows(IllegalArgumentException.class, () -> new OwnerFacts(false, true, false, false, false));
        assertThrows(IllegalArgumentException.class, () -> new OwnerFacts(false, false, false, true, false));
        assertThrows(IllegalArgumentException.class, () -> new OwnerFacts(true, false, true, true, false));
        ItemState item = new ItemState(100, 0, 1, 0);
        assertThrows(
            IllegalArgumentException.class,
            () -> ItemDamageRules.evaluate(null, 1, GENERIC, ORDINARY, INVENTORY, new Draws()));
        assertThrows(
            IllegalArgumentException.class,
            () -> ItemDamageRules.evaluate(item, 1, null, ORDINARY, INVENTORY, new Draws()));
        assertThrows(
            IllegalArgumentException.class,
            () -> ItemDamageRules.evaluate(item, 1, GENERIC, null, INVENTORY, new Draws()));
        assertThrows(
            IllegalArgumentException.class,
            () -> ItemDamageRules.evaluate(item, 1, GENERIC, ORDINARY, null, new Draws()));
        assertThrows(
            IllegalArgumentException.class,
            () -> ItemDamageRules.evaluate(item, 1, GENERIC, ORDINARY, INVENTORY, null));
        assertThrows(
            IllegalArgumentException.class,
            () -> ItemDamageRules.evaluate(
                new ItemState(100, 0, 2, 0),
                1,
                GENERIC,
                ORDINARY,
                new OwnerFacts(false, false, true, false, false),
                new Draws()));
    }

    @Test
    public void invalidRandomDrawsFailAndTheImmutableInputCanStillBeEvaluated() {
        ItemState item = new ItemState(100, 5, 1, 1);
        for (float draw : new float[] { -0.1f, 1.0f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> ItemDamageRules.evaluate(item, 1, GENERIC, ORDINARY, INVENTORY, new Draws(draw)));
        }
        Result afterFailure = ItemDamageRules.evaluate(item, 1, GENERIC, ORDINARY, INVENTORY, new Draws(0.9f));
        assertEquals(6, afterFailure.getDamage());
        Result sameInput = ItemDamageRules.evaluate(item, 1, GENERIC, ORDINARY, INVENTORY, new Draws(0.0f));
        assertEquals(5, sameInput.getDamage());
    }

    private static Result evaluate(ItemState item, int amount, SourceFacts source, MaterialFacts material,
        OwnerFacts owner) {
        return ItemDamageRules.evaluate(item, amount, source, material, owner, new Draws());
    }

    /** Float sequence is separate from the existing integer-only ScriptedRandom test helper. */
    private static final class Draws implements RandomSource {

        private final float[] values;
        private int calls;

        private Draws(float... values) {
            this.values = values.clone();
        }

        @Override
        public float nextFloat() {
            if (calls == values.length) {
                throw new AssertionError("Unexpected random draw " + (calls + 1));
            }
            return values[calls++];
        }

        private void assertExhausted(int expectedCalls) {
            assertEquals(expectedCalls, calls);
            assertEquals(values.length, calls);
        }
    }
}
