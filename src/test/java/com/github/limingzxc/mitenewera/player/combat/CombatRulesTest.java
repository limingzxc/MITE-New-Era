package com.github.limingzxc.mitenewera.player.combat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

public class CombatRulesTest {

    private static final class Draws extends Random {

        int drawn;
        float[] sequence;

        Draws(float... sequence) {
            this.sequence = sequence;
        }

        @Override
        public float nextFloat() {
            return sequence[drawn++];
        }
    }

    @Test
    public void pc012CriticalLevelMaterialEnchantAndLiquidOrder() {
        assertEquals(35, CombatRules.melee(8, true, 20, true, true, true, 2, false), 0);
        assertEquals(18, CombatRules.melee(8, true, 20, true, true, true, 2, true), 0);
        assertEquals(8, CombatRules.melee(8, false, 20, false, false, false, 0, false), 0);
        assertEquals(6.4f, CombatRules.melee(8, false, -10, false, false, false, 0, false), 1e-6);
        assertEquals(0, CombatRules.melee(0, true, 20, true, true, true, 9, true), 0);
        assertEquals(13, CombatRules.monster(10, 6, 0, true), 0);
    }

    @Test
    public void pc014PiercingDoesNotReduceWearOrAllowNegativeDefense() {
        CombatRules.Defense d = new CombatRules.Defense(10, false, false, 8, 8, 1, true);
        assertEquals(8, d.armorWear, 0);
        assertEquals(3, d.effective, 0);
        assertEquals(7, d.resolve(0, null).healthDamage, 0);
        d = new CombatRules.Defense(10, true, true, 8, 12, 0, true);
        assertEquals(0, d.armorWear, 0);
        assertEquals(10, d.resolve(0, null).healthDamage, 0);
        d = new CombatRules.Defense(1, false, true, 2, 2, 1, true);
        assertEquals(0, d.effective, 0);
        assertEquals(1, d.amount, 0);
    }

    @Test
    public void pc015NoDrawForMobsAndStrictPlayerBoundary() {
        CombatRules.Defense d = new CombatRules.Defense(4, false, false, 6, 6, 0, true);
        Draws miss = new Draws(.2f, .2f, .2f);
        assertEquals(1, d.resolve(0, miss).healthDamage, 0);
        assertEquals(3, miss.drawn);
        Draws success = new Draws(.2f, .199f);
        CombatRules.Result prevented = d.resolve(10, success);
        assertTrue(prevented.fullyPrevented);
        assertEquals(0, prevented.healthDamage, 0);
        assertEquals(10, prevented.remainingAbsorption, 0);
        assertEquals(2, success.drawn);
        assertEquals(1, new CombatRules.Defense(4, false, false, 6, 6, 0, false).resolve(0, null).healthDamage, 0);
    }

    @Test
    public void pc016AbsorptionStillAllowsOnePointUnlessDefenseAlreadyPrevented() {
        CombatRules.Result player = new CombatRules.Defense(3, false, false, 0, 0, 0, true).resolve(10, null);
        assertEquals(7, player.remainingAbsorption, 0);
        assertEquals(1, player.healthDamage, 0);
        assertEquals(
            6,
            new CombatRules.Defense(3, false, false, 0, 0, 0, false).resolve(10, null).remainingAbsorption,
            0);
    }

    @Test
    public void pc017MaterialAndDamageFraction() {
        float sum = 0;
        for (int count : new int[] { 4, 7, 8, 5 }) sum += CombatRules.armorPiece(count, 8, 0, 1);
        assertEquals(7, (int) sum);
        assertEquals(8, CombatRules.armorTotal(sum), 0);
        assertEquals(7.999f, CombatRules.armorTotal(7.999f), 0);
        assertEquals(8, CombatRules.armorTotal(8.00001f), 0);
        assertEquals(8f * 8 / 24, CombatRules.armorPiece(8, 8, 0, 1), 0);
        assertEquals(1, CombatRules.armorCondition(100, 50, true), 0);
        assertEquals(.5f, CombatRules.armorCondition(100, 75, true), 0);
        assertEquals(0, CombatRules.armorCondition(100, 99, true), 0);
        assertEquals(.5f, CombatRules.armorCondition(100, 99, false), 0);
    }

    @Test
    public void pc018ProtectionAndFoodEnergy() {
        assertTrue(CombatRules.weak(false, 6, false, 1));
        assertTrue(CombatRules.weak(false, 1, true, 1));
        assertTrue(CombatRules.weak(false, 2, true, .99));
        assertFalse(CombatRules.weak(false, 2, true, 1));
        assertFalse(CombatRules.weak(true, 1, false, .5));
    }
}
