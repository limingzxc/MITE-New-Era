package com.github.limingzxc.mitenewera.testing.pair;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.testing.pair.PairState.Life;

public class PairStateTest {

    @Test
    public void dimensionAndReloadKeepBothDistinctVectors() {
        for (boolean a : new boolean[] { true, false }) {
            PlayerState clone = PlayerState.createNewPlayer();
            clone.copyForClone(seeded(a), PlayerState.CloneKind.DIMENSION_CHANGE);
            PlayerState loaded = reload(clone);
            assertTrue(PairState.matchesState(loaded, a, Life.INITIAL));
            assertFalse(PairState.matchesState(loaded, !a, Life.INITIAL));
            assertFalse(PairState.matchesState(PlayerState.createNewPlayer(), a, Life.INITIAL));
        }
    }

    @Test
    public void onlyAResetsAfterDeathAndRetainsItsHysteresisTierAndSkills() {
        PlayerState a = seeded(true);
        PlayerState b = seeded(false);
        PlayerState respawned = PlayerState.createNewPlayer();
        respawned.copyForClone(a, PlayerState.CloneKind.DEATH);
        assertFalse(PairState.matchesState(a, true, Life.RESPAWNED));
        assertFalse(PairState.matchesState(respawned, true, Life.INITIAL));
        assertTrue(PairState.matchesState(reload(respawned), true, Life.RESPAWNED));
        assertEquals(-1, respawned.getRawXp());
        assertEquals(95999, respawned.getInsulinResistance());
        assertEquals(2, respawned.getResistanceTier());
        assertEquals(a.getSkillIds(), respawned.getSkillIds());
        assertEquals(4294967305L, b.getLastSkillLearningDay());
        assertTrue(PairState.matchesState(reload(b), false, Life.RESPAWNED));
        assertFalse(PairState.matchesState(respawned, false, Life.RESPAWNED));
    }

    @Test
    public void recoveryRequiresExactlySixAndKeepsOtherFieldsUnchanged() {
        PlayerState a = PlayerState.createNewPlayer();
        a.copyForClone(seeded(true), PlayerState.CloneKind.DEATH);
        a.changeExperience(3, false, 6);
        assertFalse(PairState.matchesState(a, true, Life.RECOVERED));
        a.changeExperience(3, false, 6);
        assertTrue(PairState.matchesState(reload(a), true, Life.RECOVERED));
        assertEquals(5, a.getRawXp());
        assertFalse(PairState.matchesState(a, true, Life.RESPAWNED));
        a.changeExperience(1, false, 6);
        assertFalse(PairState.matchesState(a, true, Life.RECOVERED));
        assertTrue(PairState.matchesState(seeded(false), false, Life.RECOVERED));
    }

    @Test
    public void everySchemaFieldIsRequiredAndAnyLossRejectsTheWholeInput() {
        NBTTagCompound complete = PairState.vector(true, Life.INITIAL);
        PlayerState b = seeded(false);
        for (String key : complete.func_150296_c()) {
            NBTTagCompound partial = (NBTTagCompound) complete.copy();
            partial.removeTag(key);
            assertThrows(key, IllegalArgumentException.class, () -> b.readFromNBT(partial));
            assertTrue(key, PairState.matchesState(b, false, Life.INITIAL));
        }
    }

    @Test
    public void changingEvenOneProgressFieldOrTheHistoricalTierFailsTheComparison() {
        PlayerState a = seeded(true);
        a.setInsulinResistance(95999, 1);
        assertFalse(PairState.matchesState(a, true, Life.INITIAL));
        a.setInsulinResistance(95999, 2);
        a.setFoodState(4, 2, 3.9f, 1.25f, .8f, .31f);
        assertFalse(PairState.matchesState(a, true, Life.INITIAL));
    }

    private static PlayerState seeded(boolean a) {
        PlayerState state = PlayerState.createNewPlayer();
        state.readFromNBT(PairState.vector(a, Life.INITIAL));
        return state;
    }

    private static PlayerState reload(PlayerState state) {
        NBTTagCompound root = new NBTTagCompound();
        state.saveNBTData(root);
        PlayerState loaded = PlayerState.createNewPlayer();
        loaded.loadNBTData(root);
        return loaded;
    }
}
