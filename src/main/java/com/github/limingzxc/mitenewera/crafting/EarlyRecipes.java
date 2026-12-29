package com.github.limingzxc.mitenewera.crafting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;

/** The selected R196 final list, indexed by sorted_index, including subtype-specific outputs. */
public final class EarlyRecipes {

    public static final String PICK = "item:copper_pickaxe";
    public static final String HOE = "item:copper_hoe";
    public static final String FLOUR = "item:flour";
    public static final String DOUGH = "item:dough";
    public static final String WATER_BOWL = "item:water_bowl";
    public static final String HATCHET = "item:flint_hatchet";
    public static final String SHOVEL = "item:flint_shovel";
    public static final String AXE = "item:flint_axe";
    public static final String KNIFE = "item:flint_knife";
    public static final String BENCH = "item:tool_bench";
    public static final String INGOT = "item:copper_ingot";
    public static final String NUGGET = "item:copper_nugget";
    public static final String SINEW = "item:sinew";
    public static final String CHIP = "item:flint_fragment";
    public static final String LOG = "item:log";
    public static final String PLANK = "item:planks";
    public static final String STICK = "item:stick";
    public static final String FLINT = "item:flint";
    public static final String HIDE = "item:leather";
    public static final String SILK = "item:string";
    public static final String CLAY_FURNACE = "item:clay_furnace";
    public static final String STONE_FURNACE = "item:stone_furnace";
    public static final EarlyRecipes INSTANCE = new EarlyRecipes();

    private final OrderedCraftingRules rules;
    private final Map<Integer, Integer> variants = new HashMap<>();
    private final Map<Integer, CraftingRecipe> entries = new HashMap<>();

    private EarlyRecipes() {
        Ingredient stick = exact(STICK);
        Ingredient ingot = exact(INGOT);
        Ingredient leather = exact(HIDE);
        Ingredient sinew = exact(SINEW);
        Ingredient flint = exact(FLINT);
        Ingredient planks = any(PLANK);

        add(2, PICK, 1, 0, 1250, 4f, 4, 256, 3, ingot, ingot, ingot, null, stick, null, null, stick, null);
        add(200, HOE, 1, 0, 850, 4f, 4, 256, 2, ingot, ingot, null, stick, null, stick);
        add(213, SHOVEL, 1, 0, 175, null, 3, 16, 2, flint, null, stick, null, stick, sinew);
        add(214, AXE, 1, 0, 375, null, 3, 16, 2, flint, flint, flint, stick, sinew, stick);
        add(278, "item:bowl", 4, 0, 240, null, null, 128, 3, planks, null, planks, null, planks, null);
        Ingredient wheat = exact("item:wheat");
        add(400, FLOUR, 1, 0, 75, null, null, 0, 3, wheat, wheat, wheat);
        add(401, FLOUR, 1, 0, 75, null, null, 0, 1, wheat, wheat, wheat);
        add(490, "item:wheat_seeds", 2, 0, 25, null, null, 0, 1, wheat);
        add(
            703,
            "item:mushroom_stew",
            1,
            0,
            25,
            null,
            null,
            8,
            3,
            exact("item:brown_mushroom"),
            exact("item:red_mushroom"),
            exact(WATER_BOWL));
        add(788, DOUGH, 1, 0, 50, null, null, 0, 2, exact(FLOUR), exact(WATER_BOWL));
        add(54, INGOT, 1, 0, 400, null, null, 256, 3, filled(exact(NUGGET), 9));
        add(68, "item:chest", 1, 0, 640, null, null, 128, 3, ring(planks));
        add(104, STONE_FURNACE, 1, 0, 1600, null, null, 16, 3, ring(any("item:cobblestone")));
        add(
            165,
            "item:ladder",
            2,
            0,
            175,
            null,
            null,
            128,
            3,
            stick,
            null,
            stick,
            stick,
            stick,
            stick,
            stick,
            null,
            stick);
        add(218, "item:wooden_door", 1, 0, 480, null, null, 128, 2, filled(planks, 6));
        add(272, "item:fence", 2, 0, 150, null, null, 128, 3, filled(stick, 6));
        Ingredient wool = any("item:wool");
        add(285, "item:bed", 1, 0, 480, null, null, 128, 3, wool, wool, wool, planks, planks, planks);
        add(300, HATCHET, 1, 0, 175, null, 3, 16, 2, flint, stick, sinew, stick);
        add(302, KNIFE, 1, 0, 150, null, 3, 16, 2, flint, sinew, stick, null);
        add(305, FLINT, 1, 0, 100, null, null, 0, 2, filled(exact(CHIP), 4));
        add(310, CLAY_FURNACE, 1, 0, 320, null, null, 0, 2, filled(any("item:clay"), 4));
        for (int wood = 0; wood < 4; wood++) {
            Ingredient log = new Ingredient(LOG, wood);
            add(311 + 2 * wood, BENCH, 1, wood, 270, null, null, 0, 2, flint, exact(SILK), stick, log);
            add(312 + 2 * wood, BENCH, 1, wood, 270, null, null, 0, 2, flint, sinew, stick, log);
            add(319 + wood, BENCH, 1, 4, 605, 1f, null, 0, 2, ingot, leather, stick, new Ingredient(PLANK, wood));
            add(419 + wood, BENCH, 1, wood, 270, null, null, 0, 1, exact(KNIFE), log);
            add(492 + wood, KNIFE, 1, 0, 25, null, 3, 0, 1, new Ingredient(BENCH, wood));
            add(503 + wood, PLANK, 4, wood, 120.00001f, .5f, null, 128, 1, log);
        }
        add(357, "item:clay", 1, 0, 100, null, null, 0, 2, filled(exact("item:clay_ball"), 4));
        add(448, STICK, 4, 0, 160, null, null, 0, 1, planks, planks);
        add(449, "item:torch", 4, 0, 50, null, null, 0, 1, exact("item:coal"), stick);
        add(450, "item:torch", 4, 0, 50, null, null, 0, 1, new Ingredient("item:coal", 1), stick);
        add(491, SINEW, 4, 0, 50, null, null, 0, 1, leather);
        add(477, CHIP, 4, 0, 100, null, null, 0, 1, flint);
        add(837, NUGGET, 9, 0, 400, null, null, 0, 1, ingot);
        rules = new OrderedCraftingRules(new ArrayList<>(entries.values()));
    }

    private void add(int index, String output, int count, int variant, float difficulty, Float bench, Integer quality,
        int skills, int width, Ingredient... pattern) {
        List<Ingredient> cells = new ArrayList<>();
        Collections.addAll(cells, pattern);
        CraftingRecipe recipe = new CraftingRecipe(
            "recipe:r196/" + index,
            index,
            Collections.singletonList("mite-evaluated.json#recipes/" + index),
            width,
            pattern.length / width,
            cells,
            index != 837 && index != 703 && index != 788,
            output,
            count,
            difficulty,
            quality,
            bench,
            index == 278 ? new int[] { 128, 1024 } : skills == 0 ? null : new int[] { skills },
            false,
            false);
        if (entries.put(index, recipe) != null) throw new IllegalStateException("Repeated R196 recipe index");
        variants.put(index, variant);
    }

    private static Ingredient[] filled(Ingredient cell, int size) {
        Ingredient[] result = new Ingredient[size];
        java.util.Arrays.fill(result, cell);
        return result;
    }

    private static Ingredient[] ring(Ingredient cell) {
        Ingredient[] result = filled(cell, 9);
        result[4] = null;
        return result;
    }

    private static Ingredient exact(String item) {
        return new Ingredient(item, 0);
    }

    private static Ingredient any(String item) {
        return new Ingredient(item, CraftingRecipe.WILDCARD_SUBTYPE);
    }

    public OrderedCraftingRules rules() {
        return rules;
    }

    public CraftingRecipe at(int index) {
        return entries.get(index);
    }

    public int subtype(CraftingRecipe recipe) {
        return variants.get(recipe.getMatchOrder());
    }

    /** Bench metadata -1 denotes the personal grid. Skill checks are disabled in the ordinary preset. */
    public static CraftingQuoteRules.Context context(CraftingRecipe recipe, int bench, int rawXp, int level,
        boolean hasEnergy, boolean inWeb) {
        if (bench < -1 || bench > 4) throw new IllegalArgumentException("Unknown bench material");
        boolean checked = recipe.getRequiredBenchDurability() != null;
        float bonus = bench < 0 ? 0 : checked && bench == 4 ? .3f : .2f;
        return new CraftingQuoteRules.Context(
            rawXp,
            Math.max(0, Math.min(2, 2 + level / 10)),
            7,
            hasEnergy,
            inWeb,
            bench >= 0,
            bench < 0 ? 0f : bench == 4 ? 4f : 1f,
            .02f * level,
            bonus,
            false,
            false,
            0);
    }
}
