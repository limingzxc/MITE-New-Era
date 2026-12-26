package com.github.limingzxc.mitenewera.client.hud;

import java.util.function.ToIntFunction;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/** Two numeric columns above the drumsticks. All coordinates are scaled GUI pixels. */
final class FoodHudLayout {

    static final int ROW_HEIGHT = 10;
    static final int TOTAL_HEIGHT = 2 * ROW_HEIGHT;
    static final int CELL_WIDTH = 40;
    static final int EMPTY_COLOR = 0xFF8585;
    private static final int SATIATION_COLOR = 0xFFCF77;
    private static final int NUTRITION_COLOR = 0x98F1BE;
    private static final int MAX_TEXT_WIDTH = CELL_WIDTH - 2;

    final int top;
    final int drumsticks;
    private final int food;
    final Cell satiation;
    final Cell nutrition;

    private FoodHudLayout(int top, int capacity, int food, Cell satiation, Cell nutrition) {
        this.top = top;
        this.drumsticks = capacity / 2;
        this.food = food;
        this.satiation = satiation;
        this.nutrition = nutrition;
    }

    int fill(int slot) {
        return food <= 2 * slot ? 0 : Math.min(2, food - 2 * slot);
    }

    /** A null layout leaves the original FOOD event and its height accounting untouched. */
    static FoodHudLayout create(PlayerState state, String language, int width, int height, int rightHeight,
        int fontHeight, ToIntFunction<String> measure) {
        int right = width / 2 + 91;
        int top = height - rightHeight - ROW_HEIGHT;
        if (state == null || right > width
            || top < 0
            || rightHeight < ROW_HEIGHT
            || fontHeight <= 0
            || fontHeight >= ROW_HEIGHT) return null;

        // Forge only dispatches FOOD for survival/adventure. Read capacity from the same snapshot as both stores.
        int capacity = ProgressionRules.capacityForLevel(ProgressionRules.levelForRawXp(state.getRawXp(), false));
        int s = state.getSatiation();
        int n = state.getNutrition();
        String sValue = s + "/" + capacity;
        String nValue = n + "/" + capacity;
        boolean chinese = "zh_CN".equalsIgnoreCase(language);
        String sText = (chinese ? "饱食" : "S ") + sValue;
        String nText = (chinese ? "营养" : "N ") + nValue;
        int sWidth = measure.applyAsInt(sText);
        int nWidth = measure.applyAsInt(nText);
        if (sWidth > MAX_TEXT_WIDTH || nWidth > MAX_TEXT_WIDTH) {
            sText = "S" + sValue;
            nText = "N" + nValue;
            sWidth = measure.applyAsInt(sText);
            nWidth = measure.applyAsInt(nText);
        }
        if (sWidth <= 0 || nWidth <= 0 || sWidth > MAX_TEXT_WIDTH || nWidth > MAX_TEXT_WIDTH) return null;

        return new FoodHudLayout(
            top,
            capacity,
            s,
            new Cell(right - 2 * CELL_WIDTH - 1, sText, sWidth, s == 0 ? EMPTY_COLOR : SATIATION_COLOR),
            new Cell(right - CELL_WIDTH, nText, nWidth, n == 0 ? EMPTY_COLOR : NUTRITION_COLOR));
    }

    static final class Cell {

        final int left;
        final String text;
        final int textX;
        final int color;

        private Cell(int left, String text, int textWidth, int color) {
            this.left = left;
            this.text = text;
            this.textX = left + (CELL_WIDTH - textWidth) / 2;
            this.color = color;
        }
    }
}
