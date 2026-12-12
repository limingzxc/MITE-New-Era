package com.github.limingzxc.mitenewera.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.Intake;

public class PlayerNutritionStateTest {

    @Test
    public void decayCommitsToTheSameAuthorityAndKeepsUnrelatedProgress() {
        PlayerState state = prepared();
        state.advanceNutritionUpdate(false);
        assertEquals(0, state.getProtein());
        assertEquals(1, state.getEssentialFat());
        assertEquals(2, state.getPhytonutrients());
        assertEquals(95999, state.getInsulinResistance());
        assertEquals(2, state.getResistanceTier());
        assertEquals(50, state.getRawXp());
        assertEquals(3.9f, state.getHunger(), 0);
        assertEquals(.8f, state.getHealProgress(), 0);
    }

    @Test
    public void creativeUpdateDoesNotChangeAnyOwnedState() {
        PlayerState state = prepared();
        NBTTagCompound before = state.toNBT();
        state.advanceNutritionUpdate(true);
        assertEquals(before, state.toNBT());
    }

    @Test
    public void currentUpdateReturnsPostDecayMalnourishment() {
        PlayerState state = prepared();
        assertFalse(
            state.getLongTermNutritionState()
                .isMalnourished());
        assertTrue(
            state.advanceNutritionUpdate(false)
                .isMalnourished());
    }

    @Test
    public void intakeCommitsAllFiveFieldsButOnlyReturnsEffects() {
        PlayerState state = prepared();
        LongTermNutritionRules.IntakeResult result = state
            .applyNutritionIntake(new Intake(2, 10000, true, true, true, true));
        assertEquals(16001, state.getProtein());
        assertEquals(18002, state.getEssentialFat());
        assertEquals(16003, state.getPhytonutrients());
        assertEquals(144000, state.getInsulinResistance());
        assertEquals(3, state.getResistanceTier());
        assertEquals(
            2,
            result.getEffects()
                .size());
        assertEquals(
            LongTermNutritionRules.EffectKind.CONFUSION,
            result.getEffects()
                .get(0)
                .getKind());
        assertEquals(
            LongTermNutritionRules.EffectKind.POISON,
            result.getEffects()
                .get(1)
                .getKind());
        assertEquals(
            1000,
            result.getEffects()
                .get(1)
                .getDuration());
        assertEquals(4, state.getSatiation());
        assertEquals(2, state.getNutrition());
    }

    @Test
    public void missingIntakeCannotPartlyMutateState() {
        PlayerState state = prepared();
        NBTTagCompound before = state.toNBT();
        try {
            state.applyNutritionIntake(null);
            fail("Missing intake must be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals(before, state.toNBT());
        }
    }

    @Test
    public void snapshotsCannotMutateTheAuthorityOrFollowLaterUpdates() {
        PlayerState state = prepared();
        LongTermNutritionRules.State snapshot = state.getLongTermNutritionState();
        state.advanceNutritionUpdate(false);
        assertEquals(1, snapshot.getProtein());
        assertEquals(96000, snapshot.getInsulinResistance());
        assertEquals(0, state.getProtein());
    }

    @Test
    public void allNutrientBoundsRejectAtomicallyInSetters() {
        PlayerState state = prepared();
        NBTTagCompound before = state.toNBT();
        for (int field = 0; field < 3; field++) {
            for (int invalid : new int[] { -1, 160001, Integer.MAX_VALUE }) {
                int[] values = { 1, 2, 3 };
                values[field] = invalid;
                try {
                    state.setLongTermNutrition(values[0], values[1], values[2]);
                    fail("Out-of-range nutrient must be rejected");
                } catch (IllegalArgumentException expected) {
                    assertEquals(before, state.toNBT());
                }
            }
        }
    }

    @Test
    public void invalidResistanceValueOrHistoryCannotChangeAnyField() {
        PlayerState state = prepared();
        NBTTagCompound before = state.toNBT();
        for (int[] invalid : new int[][] { { -1, 0 }, { 192001, 3 }, { 96000, 0 }, { 1, 3 }, { 100, -1 },
            { 100, 4 } }) {
            try {
                state.setInsulinResistance(invalid[0], invalid[1]);
                fail("Invalid resistance history must be rejected");
            } catch (IllegalArgumentException expected) {
                assertEquals(before, state.toNBT());
            }
        }
    }

    @Test
    public void malformedNutritionNbtCannotReplaceXpFoodOrAnyOtherField() {
        PlayerState state = prepared();
        NBTTagCompound before = state.toNBT();
        for (String key : new String[] { "protein", "essentialFat", "phytonutrients", "insulinResistance",
            "resistanceTier" }) {
            NBTTagCompound invalid = PlayerState.createNewPlayer()
                .toNBT();
            invalid.setInteger(key, Integer.MAX_VALUE);
            try {
                state.readFromNBT(invalid);
                fail("Invalid persisted nutrition must be rejected before any state change");
            } catch (IllegalArgumentException expected) {
                assertEquals(before, state.toNBT());
            }
        }
    }

    @Test
    public void saveAndReloadPreserveHysteresisWithoutRecomputingFromThreshold() {
        PlayerState state = prepared();
        state.advanceNutritionUpdate(false);
        PlayerState reloaded = PlayerState.createNewPlayer();
        reloaded.readFromNBT(state.toNBT());
        assertEquals(95999, reloaded.getInsulinResistance());
        assertEquals(2, reloaded.getResistanceTier());
        reloaded.advanceNutritionUpdate(false);
        assertEquals(95998, reloaded.getInsulinResistance());
        assertEquals(2, reloaded.getResistanceTier());
        assertEquals(95999, state.getInsulinResistance());
    }

    @Test
    public void schemaOneMigrationValidatesAndPreservesStoredNutritionHistory() {
        PlayerState state = prepared();
        state.advanceNutritionUpdate(false);
        NBTTagCompound legacy = state.toNBT();
        legacy.setInteger("schemaVersion", 1);
        legacy.removeTag("rawXp");
        PlayerState reloaded = PlayerState.createNewPlayer();
        reloaded.readFromNBT(legacy);
        assertEquals(0, reloaded.getRawXp());
        assertEquals(95999, reloaded.getInsulinResistance());
        assertEquals(2, reloaded.getResistanceTier());
    }

    @Test
    public void deathAndDimensionClonesKeepIndependentNutritionAuthorities() {
        PlayerState state = prepared();
        state.advanceNutritionUpdate(false);
        for (PlayerState.CloneKind kind : PlayerState.CloneKind.values()) {
            PlayerState clone = PlayerState.createNewPlayer();
            clone.copyForClone(state, kind);
            assertEquals(95999, clone.getInsulinResistance());
            assertEquals(2, clone.getResistanceTier());
            assertEquals(0, clone.getProtein());
            clone.advanceNutritionUpdate(false);
            assertEquals(95999, state.getInsulinResistance());
            assertEquals(95998, clone.getInsulinResistance());
        }
    }

    private static PlayerState prepared() {
        PlayerState state = PlayerState.createNewPlayer();
        state.changeExperience(50, false, 6);
        state.setFoodState(4, 2, 3.9f, 1.25f, .8f, .3f);
        state.setLongTermNutrition(1, 2, 3);
        state.setInsulinResistance(96000, 2);
        return state;
    }
}
