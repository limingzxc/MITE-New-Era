package com.github.limingzxc.mitenewera.crafting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;

/** First structural match, then eligibility. A blocked first recipe never exposes a later result. */
public final class OrderedCraftingRules {

    private final List<CraftingRecipe> recipes;

    public OrderedCraftingRules(List<CraftingRecipe> recipes) {
        if (recipes == null) throw new IllegalArgumentException("Recipe list is required");
        List<CraftingRecipe> copied = new ArrayList<CraftingRecipe>(recipes);
        Set<Integer> orders = new HashSet<Integer>();
        Set<String> ids = new HashSet<String>();
        for (CraftingRecipe recipe : copied) {
            if (recipe == null || !orders.add(recipe.getMatchOrder()) || !ids.add(recipe.getId())) {
                throw new IllegalArgumentException("Recipes need unique IDs and resolved match orders");
            }
        }
        Collections.sort(copied, Comparator.comparingInt(CraftingRecipe::getMatchOrder));
        this.recipes = Collections.unmodifiableList(copied);
    }

    public List<CraftingRecipe> getRecipes() {
        return recipes;
    }

    /** Returns null for no structural recipe. Damaged ingredients still match and fail eligibility later. */
    public Match firstMatch(Grid grid) {
        if (grid == null) throw new IllegalArgumentException("Grid is required");
        for (CraftingRecipe recipe : recipes) {
            if (matches(recipe, grid)) return new Match(recipe, grid);
        }
        return null;
    }

    public CraftingQuoteRules.Quote quote(Grid grid, CraftingQuoteRules.Context context, Integer quality) {
        return CraftingQuoteRules.quote(firstMatch(grid), context, quality);
    }

    private static boolean matches(CraftingRecipe recipe, Grid grid) {
        if (!recipe.isShaped()) {
            // Preserve ordinary ShapelessRecipes scan/remove ordering, including overlapping wildcards.
            List<Ingredient> remaining = new ArrayList<Ingredient>(recipe.getIngredients());
            for (Stack stack : grid.cells) {
                if (stack == null) continue;
                int found = -1;
                for (int index = 0; index < remaining.size(); index++) {
                    if (remaining.get(index)
                        .matches(stack)) {
                        found = index;
                        break;
                    }
                }
                if (found < 0) return false;
                remaining.remove(found);
            }
            return remaining.isEmpty();
        }
        for (int y = 0; y <= grid.height - recipe.getHeight(); y++) {
            for (int x = 0; x <= grid.width - recipe.getWidth(); x++) {
                if (matchShaped(recipe, grid, x, y, false) || matchShaped(recipe, grid, x, y, true)) return true;
            }
        }
        return false;
    }

    private static boolean matchShaped(CraftingRecipe recipe, Grid grid, int offsetX, int offsetY, boolean mirror) {
        for (int y = 0; y < grid.height; y++) {
            for (int x = 0; x < grid.width; x++) {
                int rx = x - offsetX;
                int ry = y - offsetY;
                Ingredient ingredient = null;
                if (rx >= 0 && ry >= 0 && rx < recipe.getWidth() && ry < recipe.getHeight()) {
                    if (mirror) rx = recipe.getWidth() - rx - 1;
                    ingredient = recipe.getIngredients()
                        .get(ry * recipe.getWidth() + rx);
                }
                Stack stack = grid.cells.get(y * grid.width + x);
                if (ingredient == null ? stack != null : !ingredient.matches(stack)) return false;
            }
        }
        return true;
    }

    public static final class Grid {

        private final int width;
        private final int height;
        private final List<Stack> cells;

        public Grid(int width, int height, List<Stack> cells) {
            if (width < 1 || width > 3 || height < 1 || height > 3 || cells == null || cells.size() != width * height)
                throw new IllegalArgumentException("Invalid crafting grid");
            this.width = width;
            this.height = height;
            this.cells = Collections.unmodifiableList(new ArrayList<Stack>(cells));
        }

        public int getWidth() {
            return width;
        }

        public int getHeight() {
            return height;
        }

        public List<Stack> getCells() {
            return cells;
        }
    }

    public static final class Match {

        private final CraftingRecipe recipe;
        private final Grid grid;
        private final List<Integer> matchedInputSlots;

        private Match(CraftingRecipe recipe, Grid grid) {
            this.recipe = recipe;
            this.grid = grid;
            List<Integer> slots = new ArrayList<Integer>();
            for (int index = 0; index < grid.cells.size(); index++) {
                if (grid.cells.get(index) != null) slots.add(index);
            }
            matchedInputSlots = Collections.unmodifiableList(slots);
        }

        public CraftingRecipe getRecipe() {
            return recipe;
        }

        public Grid getGrid() {
            return grid;
        }

        /** Occupied cells that participated in structural matching; this is not a consumption plan. */
        public List<Integer> getMatchedInputSlots() {
            return matchedInputSlots;
        }
    }
}
