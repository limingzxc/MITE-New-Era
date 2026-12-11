package com.github.limingzxc.mitenewera.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

public class PlayerStateTest {

    @Test
    public void newLevelZeroPlayerHasDocumentedInitialState() {
        PlayerState state = PlayerState.createNewPlayer();
        assertEquals(6, state.getSatiation());
        assertEquals(6, state.getNutrition());
        assertEquals(0.0f, state.getHunger(), 0.0f);
        assertEquals(0.0f, state.getHealProgress(), 0.0f);
        assertEquals(160000, state.getProtein());
        assertEquals(160000, state.getEssentialFat());
        assertEquals(160000, state.getPhytonutrients());
        assertTrue(
            state.getSkillIds()
                .isEmpty());
    }

    @Test
    public void nbtRoundTripPreservesEveryOwnedProgressField() {
        PlayerState original = stateWithProgress();
        PlayerState restored = PlayerState.createNewPlayer();
        restored.readFromNBT(original.toNBT());
        assertEquals(original.toNBT(), restored.toNBT());
    }

    @Test
    public void dimensionCloneCopiesWholeStateAndDoesNotAliasSkillSet() {
        PlayerState original = stateWithProgress();
        PlayerState clone = PlayerState.createNewPlayer();
        clone.copyForClone(original, PlayerState.CloneKind.DIMENSION_CHANGE);
        assertEquals(original.toNBT(), clone.toNBT());
        clone.setSkillIds(Arrays.asList("smithing"));
        assertTrue(
            original.getSkillIds()
                .contains("mining"));
    }

    @Test
    public void deathCloneKeepsOnlyDocumentedLongTermFields() {
        PlayerState original = stateWithProgress();
        PlayerState clone = PlayerState.createNewPlayer();
        clone.copyForClone(original, PlayerState.CloneKind.DEATH);

        assertEquals(6, clone.getSatiation());
        assertEquals(6, clone.getNutrition());
        assertEquals(0.0f, clone.getHunger(), 0.0f);
        assertEquals(0.0f, clone.getHealProgress(), 0.0f);
        assertEquals(original.getProtein(), clone.getProtein());
        assertEquals(original.getEssentialFat(), clone.getEssentialFat());
        assertEquals(original.getPhytonutrients(), clone.getPhytonutrients());
        assertEquals(original.getInsulinResistance(), clone.getInsulinResistance());
        assertEquals(original.getResistanceTier(), clone.getResistanceTier());
        assertEquals(original.getLastSkillLearningDay(), clone.getLastSkillLearningDay());
        assertEquals(original.getSkillIds(), clone.getSkillIds());
    }

    @Test
    public void rejectsUnknownStateSchemaInsteadOfSilentlyResettingProgress() {
        NBTTagCompound tag = PlayerState.createNewPlayer()
            .toNBT();
        tag.setInteger("schemaVersion", PlayerState.CURRENT_SCHEMA_VERSION + 1);
        try {
            PlayerState.createNewPlayer()
                .readFromNBT(tag);
            fail("Expected an unsupported version to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(
                expected.getMessage()
                    .contains("schema version"));
        }
    }

    private static PlayerState stateWithProgress() {
        PlayerState state = PlayerState.createNewPlayer();
        state.setFoodState(4, 2, 3.9f, 1.25f, .8f, .3f);
        state.setLongTermNutrition(0, 1234, 96000);
        state.setInsulinResistance(95999, 2);
        state.setLastSkillLearningDay(123456789L);
        state.setSkillIds(Arrays.asList("mining", "combat"));
        return state;
    }
}
