package com.github.limingzxc.mitenewera.client.hud;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.PlayerState;

public class FoodHudLayoutTest {

    @Test
    public void aDrumstickFillsForEveryTwoSatiationPointsStartingOnTheRight() {
        PlayerState state = PlayerState.createNewPlayer();
        for (int s = 0; s <= 6; s++) {
            state.setFoodState(s, 6 - s, 0, 0, 0, 0);
            FoodHudLayout row = english(state);
            assertEquals(3, row.drumsticks);
            for (int slot = 0; slot < row.drumsticks; slot++) {
                assertEquals(slot < s / 2 ? 2 : slot == s / 2 ? s % 2 : 0, row.fill(slot));
            }
        }
        state.changeExperience(6650, false, 6);
        FoodHudLayout max = english(state);
        assertEquals(10, max.drumsticks);
        assertEquals(2, max.fill(2));
        assertEquals(0, max.fill(3));
        assertEquals(0, max.fill(9));
    }

    @Test
    public void independentEmptyStoresTrackTheSamePlayerWithoutChangingItsState() {
        PlayerState state = PlayerState.createNewPlayer();
        for (int[] pair : new int[][] { { 6, 0 }, { 0, 6 }, { 0, 0 }, { 6, 6 } }) {
            state.setFoodState(pair[0], pair[1], 3.5f, 1.5f, 0.25f, 0.75f);
            NBTTagCompound before = state.toNBT();
            FoodHudLayout row = english(state);
            assertEquals("S " + pair[0] + "/6", row.satiation.text);
            assertEquals("N " + pair[1] + "/6", row.nutrition.text);
            assertEquals(pair[0] == 0, row.satiation.color == FoodHudLayout.EMPTY_COLOR);
            assertEquals(pair[1] == 0, row.nutrition.color == FoodHudLayout.EMPTY_COLOR);
            if (pair[0] != pair[1]) assertNotEquals(row.satiation.color, row.nutrition.color);
            assertEquals(before, state.toNBT());
        }
    }

    @Test
    public void rawXpChangesTheDenominatorWithoutRefillingEitherStore() {
        PlayerState state = PlayerState.createNewPlayer();
        state.setFoodState(3, 4, 0, 0, 0, 0);
        for (int[] sample : new int[][] { { -800, 6 }, { 199, 6 }, { 200, 8 }, { 6650, 20 }, { 199, 6 } }) {
            state.changeExperience(sample[0] - state.getRawXp(), false, 6);
            FoodHudLayout row = english(state);
            assertEquals("S 3/" + sample[1], row.satiation.text);
            assertEquals("N 4/" + sample[1], row.nutrition.text);
        }
    }

    @Test
    public void unicodeChineseFitsTheFoodSlotAboveTheHotbarAtDifferentGuiSizes() {
        PlayerState state = PlayerState.createNewPlayer();
        state.changeExperience(6650, false, 6);
        state.setFoodState(20, 19, 0, 0, 0, 0);
        for (int width : new int[] { 320, 427, 854 }) {
            FoodHudLayout row = FoodHudLayout.create(state, "zh_CN", width, 240, 49, 9, text -> 18 + 5 * 4);
            assertEquals("饱食20/20", row.satiation.text);
            assertEquals("营养19/20", row.nutrition.text);
            assertEquals(181, row.top);
            assertEquals(width / 2 + 10, row.satiation.left);
            assertEquals(width / 2 + 91, row.nutrition.left + FoodHudLayout.CELL_WIDTH);
            assertTrue(row.satiation.left + FoodHudLayout.CELL_WIDTH < row.nutrition.left);
            assertEquals(row.satiation.left + 1, row.satiation.textX);
            assertEquals(row.nutrition.left + 1, row.nutrition.textX);
        }
    }

    @Test
    public void wideLabelsCompactTogetherWithoutLosingDigitsOrSigns() {
        PlayerState state = PlayerState.createNewPlayer();
        state.changeExperience(6650, false, 6);
        state.setFoodState(20, -1, 0, 0, 0, 0);
        FoodHudLayout row = english(state);
        assertEquals("S20/20", row.satiation.text);
        assertEquals("N-1/20", row.nutrition.text);
        assertNotEquals(FoodHudLayout.EMPTY_COLOR, row.nutrition.color);
        state.setFoodState(21, 7, 0, 0, 0, 0);
        row = FoodHudLayout.create(state, "zh_CN", 320, 240, 39, 9, text -> text.length() * 6);
        assertEquals("S21/20", row.satiation.text);
        assertEquals("N7/20", row.nutrition.text);
    }

    @Test
    public void missingStateOrInsufficientSpaceKeepsTheOriginalRow() {
        PlayerState state = PlayerState.createNewPlayer();
        assertNull(english(null));
        assertNull(FoodHudLayout.create(state, "en_US", 160, 240, 39, 9, text -> 24));
        assertNull(FoodHudLayout.create(state, "en_US", 320, 38, 39, 9, text -> 24));
        assertNull(FoodHudLayout.create(state, "en_US", 320, 48, 39, 9, text -> 24));
        assertNull(FoodHudLayout.create(state, "en_US", 320, 240, 39, 10, text -> 24));
        assertNull(FoodHudLayout.create(state, "en_US", 320, 240, 39, 9, text -> 39));
        state.setFoodState(Integer.MIN_VALUE, 3, 0, 0, 0, 0);
        assertNull(english(state));
    }

    private static FoodHudLayout english(PlayerState state) {
        return FoodHudLayout.create(state, "en_US", 320, 240, 39, 9, text -> text.length() * 6);
    }
}
