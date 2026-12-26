package com.github.limingzxc.mitenewera.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.event.entity.EntityEvent.EntityConstructing;

import org.junit.Test;

public class PlayerStateTest {

    @Test
    public void onlyAnAppliedSnapshotMakesTheLocalFoodReadingReady() {
        PlayerState local = PlayerState.createNewPlayer();
        PlayerState server = stateWithProgress();
        local.readFromNBT(server.toNBT());
        assertFalse(local.hasClientSnapshot());
        try {
            local.applyClientSnapshot(new NBTTagCompound());
            fail("Malformed snapshot accepted");
        } catch (IllegalArgumentException expected) {
            assertFalse(local.hasClientSnapshot());
        }
        local.applyClientSnapshot(server.toNBT());
        assertTrue(local.hasClientSnapshot());
        assertEquals(server.toNBT(), local.toNBT());
        PlayerState replacement = PlayerState.createNewPlayer();
        replacement.copyForClone(local, PlayerState.CloneKind.DIMENSION_CHANGE);
        assertFalse(replacement.hasClientSnapshot());
    }

    @Test
    public void newLevelZeroPlayerHasDocumentedInitialState() {
        PlayerState state = PlayerState.createNewPlayer();
        assertEquals(0, state.getRawXp());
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
        assertEquals(0, clone.getRawXp());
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

    @Test
    public void malformedSaveIsRejectedBeforeChangingAnyProgress() {
        PlayerState original = stateWithProgress();
        NBTTagCompound before = original.toNBT();
        NBTTagCompound malformed = PlayerState.createNewPlayer()
            .toNBT();
        malformed.removeTag("protein");
        try {
            original.readFromNBT(malformed);
            fail("Missing fields must not reset live progress");
        } catch (IllegalArgumentException expected) {
            assertEquals(before, original.toNBT());
        }
    }

    @Test
    public void nonFiniteProgressIsRejectedBeforeChangingAnyProgress() {
        PlayerState original = stateWithProgress();
        NBTTagCompound before = original.toNBT();
        NBTTagCompound malformed = original.toNBT();
        malformed.setFloat("hunger", Float.NaN);
        try {
            original.readFromNBT(malformed);
            fail("NaN must not enter live progress");
        } catch (IllegalArgumentException expected) {
            assertEquals(before, original.toNBT());
        }
    }

    @Test
    public void deathCloneResetsFoodEvenWhenDestinationWasAlreadyModified() {
        PlayerState clone = stateWithProgress();
        clone.copyForClone(stateWithProgress(), PlayerState.CloneKind.DEATH);
        assertEquals(6, clone.getSatiation());
        assertEquals(6, clone.getNutrition());
        assertEquals(0.0f, clone.getHunger(), 0.0f);
        assertEquals(0.0f, clone.getNutritionOnlyHunger(), 0.0f);
        assertEquals(0.0f, clone.getHealProgress(), 0.0f);
        assertEquals(0.0f, clone.getStarveProgress(), 0.0f);
    }

    @Test
    public void invalidOuterStateTagIsRejectedWithoutClearingProgressAndBlocksPersistence() {
        PlayerState original = stateWithProgress();
        NBTTagCompound before = original.toNBT();
        NBTTagCompound entitySave = new NBTTagCompound();
        entitySave.setString(PlayerState.NBT_KEY, "broken compound");
        try {
            original.loadNBTData(entitySave);
            fail("An existing but invalid outer state tag must be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals(before.getInteger("protein"), original.getProtein());
            assertEquals(before.getInteger("satiation"), original.getSatiation());
            org.junit.Assert.assertThrows(IllegalStateException.class, original::toNBT);
        }
    }

    @Test
    public void entitySaveWithoutMiteStateKeepsDefaultsOrCurrentProgress() {
        PlayerState original = stateWithProgress();
        NBTTagCompound before = original.toNBT();
        original.loadNBTData(new NBTTagCompound());
        assertEquals(before, original.toNBT());
    }

    @Test
    public void allFoodProgressSettersRejectNonFiniteValuesBeforeChangingState() {
        PlayerState original = stateWithProgress();
        NBTTagCompound before = original.toNBT();
        for (int index = 0; index < 4; index++) {
            for (float invalid : new float[] { Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
                float[] progress = { 1, 2, 3, 4 };
                progress[index] = invalid;
                try {
                    original.setFoodState(1, 1, progress[0], progress[1], progress[2], progress[3]);
                    fail("Non-finite progress must be rejected for field " + index);
                } catch (IllegalArgumentException expected) {
                    assertEquals(before, original.toNBT());
                }
            }
        }
    }

    @Test
    public void replacingSkillsFromTheCurrentViewDoesNotForgetLearnedSkills() {
        PlayerState state = stateWithProgress();
        Set<String> expected = new LinkedHashSet<String>(state.getSkillIds());
        state.setSkillIds(state.getSkillIds());
        assertEquals(expected, state.getSkillIds());
    }

    @Test
    public void failedSkillSourceDoesNotPartiallyReplaceLearnedSkills() {
        PlayerState state = stateWithProgress();
        NBTTagCompound before = state.toNBT();
        Iterable<String> brokenSource = () -> new Iterator<String>() {

            private boolean first = true;

            @Override
            public boolean hasNext() {
                if (!first) throw new IllegalStateException("skill source failed");
                return true;
            }

            @Override
            public String next() {
                first = false;
                return "smithing";
            }
        };
        try {
            state.setSkillIds(brokenSource);
            fail("A failed source must be reported");
        } catch (IllegalStateException expected) {
            assertEquals(before, state.toNBT());
        }
    }

    @Test
    public void inPlaceDeathResetPreservesLearnedSkillsAndLongTermState() {
        PlayerState state = stateWithProgress();
        Set<String> expectedSkills = new LinkedHashSet<String>(state.getSkillIds());
        state.copyForClone(state, PlayerState.CloneKind.DEATH);
        assertEquals(expectedSkills, state.getSkillIds());
        assertEquals(0, state.getProtein());
        assertEquals(1234, state.getEssentialFat());
        assertEquals(96000, state.getPhytonutrients());
        assertEquals(95999, state.getInsulinResistance());
        assertEquals(2, state.getResistanceTier());
        assertEquals(123456789L, state.getLastSkillLearningDay());
        assertEquals(6, state.getSatiation());
        assertEquals(6, state.getNutrition());
        assertEquals(0.0f, state.getHunger(), 0.0f);
        assertEquals(0.0f, state.getNutritionOnlyHunger(), 0.0f);
        assertEquals(0.0f, state.getHealProgress(), 0.0f);
        assertEquals(0.0f, state.getStarveProgress(), 0.0f);
    }

    @Test
    public void forgeEventSubscriberAndConstructingHandlerArePubliclyAccessible() throws Exception {
        Class<?> subscriber = PlayerStateModule.PlayerStateEvents.class;
        assertTrue(Modifier.isPublic(subscriber.getModifiers()));
        assertTrue(
            Modifier.isPublic(
                subscriber.getConstructor()
                    .getModifiers()));
        assertTrue(
            Modifier.isPublic(
                subscriber.getMethod("onEntityConstructing", EntityConstructing.class)
                    .getModifiers()));
    }

    @Test
    public void experienceChangeCommitsRawXpAndDowngradedFoodTogetherWithoutResettingTimers() {
        PlayerState state = PlayerState.createNewPlayer();
        state.changeExperience(200, false, 6);
        state.setFoodState(8, 8, 3.9f, 1.25f, .8f, .3f);
        assertEquals(
            6.0f,
            state.changeExperience(-1, false, 8)
                .getHealth(),
            0.0f);
        assertEquals(199, state.getRawXp());
        assertEquals(6, state.getSatiation());
        assertEquals(6, state.getNutrition());
        assertEquals(3.9f, state.getHunger(), 0.0f);
        assertEquals(1.25f, state.getNutritionOnlyHunger(), 0.0f);
        assertEquals(.8f, state.getHealProgress(), 0.0f);
        assertEquals(.3f, state.getStarveProgress(), 0.0f);
        assertEquals(
            6.0f,
            state.changeExperience(1, false, 6)
                .getHealth(),
            0.0f);
        assertEquals(6, state.getSatiation());
        assertEquals(6, state.getNutrition());
    }

    @Test
    public void rejectedExperienceOverflowDoesNotPartlyCommitOwnedState() {
        PlayerState state = stateWithProgress();
        state.changeExperience(Integer.MAX_VALUE - state.getRawXp(), false, 4);
        NBTTagCompound before = state.toNBT();
        try {
            state.changeExperience(1, false, 4);
            fail("Raw XP overflow must reject the entire mutation");
        } catch (ArithmeticException expected) {
            assertEquals(before, state.toNBT());
        }
    }

    @Test
    public void schemaOneMigrationKeepsItsExistingFieldsAndStartsUnownedXpAtZero() {
        PlayerState old = stateWithProgress();
        NBTTagCompound legacy = old.toNBT();
        legacy.setInteger("schemaVersion", 1);
        legacy.removeTag("rawXp");
        PlayerState restored = PlayerState.createNewPlayer();
        restored.changeExperience(100, false, 6);
        restored.readFromNBT(legacy);
        assertEquals(0, restored.getRawXp());
        assertEquals(old.getNutrition(), restored.getNutrition());
        assertEquals(old.getProtein(), restored.getProtein());
        assertEquals(old.getSkillIds(), restored.getSkillIds());
        assertEquals(
            PlayerState.CURRENT_SCHEMA_VERSION,
            restored.toNBT()
                .getInteger("schemaVersion"));
    }

    @Test
    public void malformedSchemaTwoExperienceCannotReplaceAnyCurrentState() {
        PlayerState state = stateWithProgress();
        NBTTagCompound before = state.toNBT();
        for (int malformedCase = 0; malformedCase < 3; malformedCase++) {
            NBTTagCompound invalid = state.toNBT();
            if (malformedCase == 0) invalid.removeTag("rawXp");
            if (malformedCase == 1) invalid.setString("rawXp", "200");
            if (malformedCase == 2) invalid.setInteger("rawXp", -801);
            try {
                state.readFromNBT(invalid);
                fail("Schema-two raw XP must be present, correctly typed and at least -800");
            } catch (IllegalArgumentException expected) {
                assertEquals(before, state.toNBT());
            }
        }
    }

    @Test
    public void onlyDeathChangesSignedExperienceAfterNbtAndDimensionClone() {
        PlayerState state = PlayerState.createNewPlayer();
        state.changeExperience(-21, false, 6);
        PlayerState restored = PlayerState.createNewPlayer();
        restored.readFromNBT(state.toNBT());
        assertEquals(-21, restored.getRawXp());
        PlayerState clone = PlayerState.createNewPlayer();
        clone.copyForClone(restored, PlayerState.CloneKind.DIMENSION_CHANGE);
        assertEquals(-21, clone.getRawXp());
        clone.copyForClone(restored, PlayerState.CloneKind.DEATH);
        assertEquals(-41, clone.getRawXp());
    }

    @Test
    public void ordinaryDeathUsesSourceXpOnceAndKeepsTheDebtFloor() {
        int[][] cases = { { 0, -20 }, { 19, -1 }, { 20, 0 }, { 650, 0 }, { -790, -800 }, { -800, -800 } };
        for (int[] sample : cases) {
            PlayerState original = stateWithProgress();
            original.changeExperience(sample[0] - original.getRawXp(), false, 6);
            NBTTagCompound before = original.toNBT();
            PlayerState clone = stateWithProgress();
            clone.copyForClone(original, PlayerState.CloneKind.DEATH);
            assertEquals(sample[1], clone.getRawXp());
            assertEquals(0, clone.getProtein());
            assertTrue(
                clone.getSkillIds()
                    .contains("mining"));
            assertEquals(6, clone.getSatiation());
            assertEquals(6, clone.getNutrition());
            assertEquals(0f, clone.getHunger(), 0f);
            PlayerState reloaded = PlayerState.createNewPlayer();
            reloaded.readFromNBT(clone.toNBT());
            assertEquals(sample[1], reloaded.getRawXp());
            clone.copyForClone(original, PlayerState.CloneKind.DEATH);
            assertEquals(reloaded.toNBT(), clone.toNBT());
            assertEquals(before, original.toNBT());
        }
    }

    private static PlayerState stateWithProgress() {
        PlayerState state = PlayerState.createNewPlayer();
        state.changeExperience(200, false, 6);
        state.setFoodState(4, 2, 3.9f, 1.25f, .8f, .3f);
        state.setLongTermNutrition(0, 1234, 96000);
        state.setInsulinResistance(95999, 2);
        state.setLastSkillLearningDay(123456789L);
        state.setSkillIds(Arrays.asList("mining", "combat"));
        return state;
    }
}
