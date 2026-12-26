package com.github.limingzxc.mitenewera.combat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MeleeDamageRulesTest {

    @Test
    public void matchesPc012ModifierOrderAndLiquidCompression() {
        assertEquals(
            35.0F,
            MeleeDamageRules.calculate(inputs(8.0F, 2.0F, 20, true, false, true, true, true, true, true, false)),
            0.0F);
        assertEquals(
            18.0F,
            MeleeDamageRules.calculate(inputs(8.0F, 2.0F, 20, true, false, true, true, true, true, true, true)),
            0.0F);
    }

    @Test
    public void nonPositiveAttackAttributeReturnsZeroBeforeOtherBonuses() {
        assertEquals(
            0.0F,
            MeleeDamageRules.calculate(inputs(0.0F, 100.0F, 20, true, false, true, true, true, true, true, true)),
            0.0F);
        assertEquals(
            0.0F,
            MeleeDamageRules.calculate(inputs(-4.0F, 100.0F, -10, true, false, true, true, true, true, true, true)),
            0.0F);
    }

    @Test
    public void positiveLevelBonusRequiresFightingWhenSkillsAreEnabled() {
        assertEquals(
            8.0F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, 20, false, true, false, false, false, false, false, false)),
            0.0F);
        assertEquals(
            8.8F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, 20, false, true, true, false, false, false, false, false)),
            0.0F);
        assertEquals(
            8.8F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, 20, false, false, false, false, false, false, false, false)),
            0.0F);
    }

    @Test
    public void negativeLevelPenaltyAppliesEvenWithoutFighting() {
        assertEquals(
            6.4F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, -10, false, true, false, false, false, false, false, false)),
            0.0F);
    }

    @Test
    public void materialAndCreatureBonusesRequireBothMatchingFacts() {
        assertEquals(
            8.0F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, 0, false, false, false, true, false, false, false, false)),
            0.0F);
        assertEquals(
            10.0F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, 0, false, false, false, true, true, false, true, false)),
            0.0F);
        assertEquals(
            8.0F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, 0, false, false, false, false, false, true, false, false)),
            0.0F);
        assertEquals(
            16.0F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, 0, false, false, false, false, true, true, true, false)),
            0.0F);
        assertEquals(
            20.0F,
            MeleeDamageRules.calculate(inputs(8.0F, 0.0F, 0, false, false, false, true, true, true, true, false)),
            0.0F);
    }

    @Test
    public void liquidCompressionStartsAboveOneAfterEnchantmentAddition() {
        assertEquals(
            1.0F,
            MeleeDamageRules.calculate(inputs(0.5F, 0.5F, 0, false, false, false, false, false, false, false, true)),
            0.0F);
        assertEquals(
            1.5F,
            MeleeDamageRules.calculate(inputs(2.0F, 0.0F, 0, false, false, false, false, false, false, false, true)),
            0.0F);
        assertEquals(
            2.0F,
            MeleeDamageRules.calculate(inputs(2.0F, 0.0F, 0, false, false, false, false, false, false, false, false)),
            0.0F);
    }

    private static MeleeDamageRules.Inputs inputs(float attackAttribute, float enchantmentDamage, int level,
        boolean critical, boolean skillsEnabled, boolean hasFighting, boolean silverWeapon, boolean undeadTarget,
        boolean clubOrWarhammer, boolean skeletonTarget, boolean floatingLiquid) {
        return new MeleeDamageRules.Inputs(
            attackAttribute,
            enchantmentDamage,
            level,
            critical,
            skillsEnabled,
            hasFighting,
            silverWeapon,
            undeadTarget,
            clubOrWarhammer,
            skeletonTarget,
            floatingLiquid);
    }
}
