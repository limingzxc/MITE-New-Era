package com.github.limingzxc.mitenewera.combat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.combat.DamageResolution.Block;
import com.github.limingzxc.mitenewera.combat.DamageResolution.Result;
import com.github.limingzxc.mitenewera.combat.HitRules.Hit;
import com.github.limingzxc.mitenewera.combat.HitRules.Kind;
import com.github.limingzxc.mitenewera.combat.HitRules.Window;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules;

public class DamageResolutionTest {

    @Test
    public void pc016FullAbsorptionStillCostsOneHealth() {
        Result player = DamageResolution.resolveUnarmored(fresh(3), true, 6, 10);
        assertEquals(7, player.absorption, 0);
        assertEquals(5, player.health, 0);
        assertEquals(1, player.healthLost, 0);
        assertTrue(player.lostHealth());
        assertTrue(player.negativelyAffected());
        assertFalse(player.destroyed);
        assertEquals(3, player.window.lastDamage, 0);
        assertEquals(20, player.window.remaining);
        assertEquals(1, DamageResolution.resolveUnarmored(fresh(3), true, 6, 2.5F).healthLost, 0);
        assertEquals(2, DamageResolution.resolveUnarmored(fresh(3), true, 6, 1).healthLost, 0);
    }

    @Test
    public void nonPlayersHaveAnAdditionalAbsorptionDebitAndHealthLossIsBounded() {
        Result mob = DamageResolution.resolveUnarmored(fresh(3), false, 6, 10);
        assertEquals(6, mob.absorption, 0);
        assertEquals(5, mob.health, 0);
        Result lethal = DamageResolution.resolveUnarmored(fresh(10), false, 2, 3);
        assertEquals(0, lethal.absorption, 0);
        assertEquals(0, lethal.health, 0);
        assertEquals(2, lethal.healthLost, 0);
        assertTrue(lethal.destroyed);
    }

    @Test
    public void pc017ImmunityPreservesWearWithoutTriggeringBloodLoss() {
        Equipment gear = new Equipment();
        Result result = DamageResolution.resolve(fresh(3), true, 6, 10, false, false, Block.NONE, 0, gear, () -> {
            assertEquals(3, gear.damage);
            return 0.199;
        });
        assertEquals(1, gear.snapshots);
        assertEquals(0, result.afterDefense, 0);
        assertEquals(0, result.window.lastDamage, 0);
        assertEquals(20, result.window.remaining);
        assertEquals(10, result.absorption, 0);
        assertEquals(6, result.health, 0);
        assertFalse(result.lostHealth());
        assertTrue(result.armorWorn);
        assertFalse(result.armorDestroyed);
        assertTrue(result.negativelyAffected());
    }

    @Test
    public void resistedWearAloneIsNotNegativeAndBrokenToolIs() {
        Equipment gear = new Equipment();
        gear.resist = true;
        Result immune = DamageResolution.resolve(fresh(2), true, 6, 10, false, false, Block.NONE, 0, gear, () -> 0);
        assertFalse(immune.armorWorn);
        assertFalse(immune.negativelyAffected());
        Result block = DamageResolution.resolve(fresh(4), true, 6, 10, false, false, Block.WITH_TOOL, 0, gear, () -> 0);
        assertTrue(block.toolWorn);
        assertTrue(block.toolDestroyed);
        assertFalse(block.lostHealth());
        assertTrue(block.negativelyAffected());
    }

    @Test
    public void armorDestroyedByTheHitStillProtectsAgainstIt() {
        Equipment gear = new Equipment();
        gear.acid = true;
        gear.damage = 99;
        gear.natural = 4;
        Result result = DamageResolution.resolve(fresh(4), true, 6, 10, false, false, Block.NONE, 0, gear, () -> 0);
        assertTrue(result.armorDestroyed);
        assertTrue(result.armorWorn);
        assertEquals(100, gear.damage);
        assertTrue(result.negativelyAffected());
        assertFalse(result.lostHealth());
    }

    @Test
    public void weakAndProtectedHitsRetainKnockbackAndSkipEquipmentAndAbsorption() {
        Window window = new Window(15, 20, 6);
        for (Kind kind : Kind.values()) {
            Hit hit = HitRules.admit(6.5F, kind, window, weak -> true);
            Result result = DamageResolution.resolve(hit, true, 6, 10, false, false, Block.WITH_TOOL, 0, null, null);
            assertSame(window, result.window);
            assertEquals(10, result.absorption, 0);
            assertFalse(result.lostHealth());
            assertTrue(result.negativelyAffected());
            assertFalse(result.toolWorn);
            assertFalse(result.armorWorn);
        }
    }

    @Test
    public void absoluteStillUsesWindowAndAbsorptionButSkipsDefense() {
        Hit hit = HitRules.admit(9, Kind.NORMAL, new Window(15, 20, 6), weak -> false);
        Result result = DamageResolution.resolve(hit, true, 6, 10, true, false, Block.WITH_TOOL, 1, null, null);
        assertEquals(3, result.afterDefense, 0);
        assertEquals(7, result.absorption, 0);
        assertEquals(5, result.health, 0);
        assertEquals(9, result.window.lastDamage, 0);
    }

    @Test
    public void rejectsInvalidVitalsBeforeTouchingEquipment() {
        assertThrows(
            IllegalArgumentException.class,
            () -> DamageResolution.resolve(fresh(2), true, 0, 0, false, false, Block.WITH_TOOL, 0, null, null));
        assertThrows(
            IllegalArgumentException.class,
            () -> DamageResolution.resolveUnarmored(fresh(2), true, 6, Float.NaN));
    }

    private static Hit fresh(float amount) {
        return HitRules.admit(amount, Kind.NORMAL, new Window(0, 20, 0), weak -> false);
    }

    private static final class Equipment implements DamageResolution.Equipment, ArmorWear.Equipment {

        int snapshots;
        int damage;
        float natural;
        boolean resist;
        boolean acid;

        @Override
        public ItemDamageRules.Result wearHeldTool(float blockedAmount) {
            assertEquals(2, blockedAmount, 0);
            return evaluate(99, 1, false);
        }

        @Override
        public ArmorProtection snapshot() {
            snapshots++;
            ArmorProtection.Piece chest = new ArmorProtection.Piece(
                ArmorProtection.Slot.CHEST,
                ArmorProtection.Material.MITHRIL,
                false,
                damage,
                100,
                0,
                0,
                0);
            return ArmorProtection.snapshot(true, ArmorProtection.Source.ORDINARY, natural, -1, chest);
        }

        @Override
        public ArmorWear.Result wearArmor(float budget) {
            return ArmorWear.apply(budget, false, false, this, bound -> 1);
        }

        @Override
        public boolean hasDamageableWearable() {
            return true;
        }

        @Override
        public boolean isArmor(int slot) {
            return slot == 1;
        }

        @Override
        public ItemDamageRules.Result damage(int slot, int amount) {
            ItemDamageRules.Result result = evaluate(damage, amount, true);
            damage = result.getDamage();
            return result;
        }

        private ItemDamageRules.Result evaluate(int previous, int amount, boolean worn) {
            return ItemDamageRules.evaluate(
                new ItemDamageRules.ItemState(100, previous, 1, worn && resist ? 1 : 0),
                amount,
                new ItemDamageRules.SourceFacts(acid, false, false, false),
                new ItemDamageRules.MaterialFacts(true, false, true),
                new ItemDamageRules.OwnerFacts(true, false, worn, !worn, false),
                () -> 0);
        }
    }
}
