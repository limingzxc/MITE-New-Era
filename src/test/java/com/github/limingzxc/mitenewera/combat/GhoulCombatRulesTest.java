package com.github.limingzxc.mitenewera.combat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GhoulCombatRulesTest {

    @Test
    public void appliesSlownessOnlyWhenAnAcceptedHitWoundsALivingTarget() {
        assertTrue(GhoulCombatRules.shouldApplySlowness(true, 20, 15, true));
        assertFalse(GhoulCombatRules.shouldApplySlowness(false, 20, 20, true));
        assertFalse(GhoulCombatRules.shouldApplySlowness(true, 20, 20, true));
        assertFalse(GhoulCombatRules.shouldApplySlowness(true, 1, 0, false));
    }

    @Test
    public void rejectsAnUnacceptedHitEvenWhenHealthChanged() {
        assertFalse(GhoulCombatRules.shouldApplySlowness(false, 6, 1, true));
    }

    @Test
    public void rejectsHealingAndDestroyedTargetsWithResidualHealth() {
        assertFalse(GhoulCombatRules.shouldApplySlowness(true, 1, 6, true));
        assertFalse(GhoulCombatRules.shouldApplySlowness(true, 6, 1, false));
        assertTrue(GhoulCombatRules.shouldApplySlowness(true, 6, 5.99F, true));
    }

    @Test
    public void onlyAdultsWithoutATameOwnerArePotentialPrey() {
        assertTrue(GhoulCombatRules.canPreyUpon(true, false));
        assertFalse(GhoulCombatRules.canPreyUpon(false, false));
        assertFalse(GhoulCombatRules.canPreyUpon(true, true));
        assertFalse(GhoulCombatRules.canPreyUpon(false, true));
    }
}
