package com.github.limingzxc.mitenewera.crafting;

/** One ordinary route through the real recipe list. The guide cannot submit a recipe or change the grid. */
public enum FirstPickGuide {

    FLINT(305),
    SINEW(491),
    HATCHET(300),
    FLINT_BENCH(312),
    PLANKS(503),
    STICKS(448),
    INGOT(54),
    COPPER_BENCH(319),
    PICK(2);

    public enum Station {
        PERSONAL,
        FLINT,
        COPPER
    }

    public final CraftingRecipe recipe;
    public final Station station;

    FirstPickGuide(int index) {
        recipe = EarlyRecipes.INSTANCE.at(index);
        Float required = recipe.getRequiredBenchDurability();
        if (required != null && required > 1f) station = Station.COPPER;
        else if (required != null || recipe.getWidth() > 2 || recipe.getHeight() > 2) station = Station.FLINT;
        else station = Station.PERSONAL;
    }

    public int gridSize() {
        return station == Station.PERSONAL ? 2 : 3;
    }

    public CraftingRecipe.Ingredient cell(int column, int row) {
        if (column < 0 || row < 0 || column >= gridSize() || row >= gridSize())
            throw new IndexOutOfBoundsException("Outside guide grid");
        if (column >= recipe.getWidth() || row >= recipe.getHeight()) return null;
        return recipe.getIngredients()
            .get(row * recipe.getWidth() + column);
    }
}
