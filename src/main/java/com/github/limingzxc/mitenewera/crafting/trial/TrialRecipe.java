package com.github.limingzxc.mitenewera.crafting.trial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.github.limingzxc.mitenewera.content.Metal;
import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Context;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Observation;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/** Guide order is independent of the catalogue numbers used for first-match resolution. */
public final class TrialRecipe {

    enum Bench {

        HAND("trial_station", 0f, 0f),
        FLINT("flint_bench", 1f, .2f),
        COPPER(Metal.COPPER, .3f),
        SILVER(Metal.SILVER, .3f),
        GOLD(Metal.GOLD, .3f),
        IRON(Metal.IRON, .4f),
        ANCIENT_METAL(Metal.ANCIENT_METAL, .5f),
        MITHRIL(Metal.MITHRIL, .6f),
        ADAMANTIUM(Metal.ADAMANTIUM, .7f);

        final String id;
        final Metal metal;
        final float durability;
        final float bonus;

        Bench(String id, float durability, float bonus) {
            this.id = id;
            this.metal = null;
            this.durability = durability;
            this.bonus = bonus;
        }

        Bench(Metal metal, float bonus) {
            this.id = metal.key + "_bench";
            this.metal = metal;
            this.durability = metal.durability;
            this.bonus = bonus;
        }
    }

    // D06. Apart from sinew the tutorial's base difficulties are provisional.
    public static final TrialRecipe FLINT = entry(
        306,
        Bench.HAND,
        "flint",
        1,
        50,
        2,
        "flint_fragment",
        "flint_fragment",
        "flint_fragment",
        "flint_fragment");
    public static final TrialRecipe SINEW = entry(713, Bench.HAND, "sinew", 4, 50, 1, "leather");
    public static final TrialRecipe KNIFE = entry(
        651,
        Bench.HAND,
        "flint_knife",
        1,
        75,
        2,
        "flint",
        "sinew",
        "stick",
        null);
    public static final TrialRecipe FLINT_BENCH = entry(
        582,
        Bench.HAND,
        "flint_bench",
        1,
        100,
        1,
        "flint_knife",
        "log");
    public static final TrialRecipe PLANKS = planks(783, 0);
    public static final TrialRecipe COPPER_BENCH = upgrade(598, Bench.FLINT, Bench.COPPER);
    public static final TrialRecipe PICKAXE = entry(
        2,
        Bench.COPPER,
        "copper_pickaxe",
        1,
        1200,
        3,
        "copper_ingot",
        "copper_ingot",
        "copper_ingot",
        null,
        "stick",
        null,
        null,
        "stick",
        null);
    public static final TrialRecipe SPRUCE_PLANKS = planks(784, 1);
    public static final TrialRecipe BIRCH_PLANKS = planks(785, 2);
    public static final TrialRecipe JUNGLE_PLANKS = planks(786, 3);
    public static final TrialRecipe STICKS = entry(787, Bench.HAND, "stick", 4, 50, 1, "planks", "planks");

    public static final List<TrialRecipe> TUTORIAL = Collections.unmodifiableList(
        Arrays.asList(
            FLINT,
            SINEW,
            KNIFE,
            FLINT_BENCH,
            PLANKS,
            COPPER_BENCH,
            PICKAXE,
            SPRUCE_PLANKS,
            BIRCH_PLANKS,
            JUNGLE_PLANKS,
            STICKS));
    public static final List<TrialRecipe> ALL = catalogue();
    private static final OrderedCraftingRules RULES = new OrderedCraftingRules(
        ALL.stream()
            .map(entry -> entry.recipe)
            .collect(Collectors.toList()));

    final Bench bench;
    public final String result;
    public final int outputSubtype;
    final Map<String, Integer> costs;
    public final CraftingRecipe recipe;
    public final Grid grid;

    private static List<TrialRecipe> catalogue() {
        List<TrialRecipe> entries = new ArrayList<>(TUTORIAL);
        // Explicit row numbers keep the material mappings stable if the enum gains new entries.
        metal(entries, Bench.COPPER, 0, 278);
        metal(entries, Bench.SILVER, 1, 280);
        metal(entries, Bench.GOLD, 2, 282);
        metal(entries, Bench.IRON, 3, 284);
        metal(entries, Bench.ANCIENT_METAL, 6, 290);
        metal(entries, Bench.MITHRIL, 4, 286);
        metal(entries, Bench.ADAMANTIUM, 5, 288);
        entries.add(upgrade(602, Bench.FLINT, Bench.SILVER));
        entries.add(upgrade(606, Bench.FLINT, Bench.GOLD));
        entries.add(upgrade(610, Bench.COPPER, Bench.IRON));
        entries.add(upgrade(614, Bench.IRON, Bench.ANCIENT_METAL));
        entries.add(upgrade(618, Bench.ANCIENT_METAL, Bench.MITHRIL));
        entries.add(upgrade(622, Bench.MITHRIL, Bench.ADAMANTIUM));
        mineral(entries, 117, "emerald_shard", "emerald");
        mineral(entries, 118, "diamond_shard", "diamond");
        mineral(entries, 119, "quartz_shard", "quartz");
        mineral(entries, 120, "glass_shard", "glass_pane");
        mineral(entries, 121, "obsidian_fragment", "obsidian");
        entries.add(entry(307, Bench.HAND, "flint_fragment", 4, 50, 1, "flint"));
        return Collections.unmodifiableList(entries);
    }

    private static void metal(List<TrialRecipe> entries, Bench tier, int offset, int blockRow) {
        String key = tier.metal.key;
        String ingot = key + "_ingot", nugget = key + "_nugget", chain = key + "_chain", block = key + "_block";
        // DIFF-P-008/051. Provisional automatic cost where per-recipe overrides are unavailable.
        float unit = tier.durability * 100f;
        float nuggetCost = unit / 9f;
        float links = sum(nuggetCost, 4);
        entries.add(entry(110 + offset, Bench.HAND, ingot, 1, sum(nuggetCost, 9), 3, square(nugget)));
        entries.add(entry(blockRow + 1, Bench.HAND, ingot, 9, unit * 9f, 1, block));
        entries.add(entry(103 + offset, tier, nugget, 9, unit, 1, ingot));
        // The abbreviated first and last rows are provisionally centered.
        String[] ring = { null, nugget, null, nugget, null, nugget, null, nugget, null };
        entries.add(entry(127 + offset, tier, chain, 1, links, 3, ring));
        entries.add(entry(150 + offset, tier, nugget, 4, links, 1, chain));
        entries.add(entry(blockRow, tier, block, 1, sum(unit, 9), 3, square(ingot)));
    }

    private static float sum(float cost, int cells) {
        float total = 0;
        for (int i = 0; i < cells; i++) total += cost;
        return total;
    }

    private static String[] square(String part) {
        String[] cells = new String[9];
        Arrays.fill(cells, part);
        return cells;
    }

    private static void mineral(List<TrialRecipe> entries, int number, String shard, String whole) {
        // Provisional trial D0=50 in both directions. Only exact, plain 1.7.10 inputs are supported.
        entries.add(entry(number, Bench.HAND, whole, 1, 50, 3, square(shard)));
        entries.add(entry(number + 5, Bench.HAND, shard, 9, 50, 1, whole));
    }

    private static TrialRecipe upgrade(int number, Bench previous, Bench target) {
        // First wood variant of each upgrade only. The base difficulty provisionally uses one ingot.
        return entry(
            number,
            previous,
            target.id,
            1,
            target.durability * 100f,
            2,
            target.metal.key + "_ingot",
            "leather",
            "stick",
            "planks");
    }

    private static TrialRecipe entry(int number, Bench bench, String output, int count, float difficulty, int width,
        String... pattern) {
        boolean singleUnordered = number == 713 || number >= 103 && number <= 109 || number >= 122 && number <= 126;
        return new TrialRecipe(
            number,
            bench,
            output,
            count,
            difficulty,
            bench == Bench.HAND ? null : bench.durability,
            width,
            0,
            !singleUnordered,
            pattern);
    }

    private static TrialRecipe planks(int number, int wood) {
        return new TrialRecipe(number, Bench.FLINT, "planks", 4, 50, .5f, 1, wood, true, "log");
    }

    private TrialRecipe(int number, Bench bench, String result, int count, float difficulty, Float minimum, int width,
        int subtype, boolean shaped, String... pattern) {
        this.outputSubtype = subtype;
        this.bench = bench;
        this.result = result;
        List<Ingredient> ingredients = new ArrayList<>();
        List<Stack> cells = new ArrayList<>();
        Map<String, Integer> units = new LinkedHashMap<>();
        for (String part : pattern) {
            ingredients.add(
                part == null ? null
                    : new Ingredient("item:" + part, number == 787 ? CraftingRecipe.WILDCARD_SUBTYPE : subtype));
            cells.add(part == null ? null : new Stack("item:" + part, subtype, 1, 0));
            if (part != null) units.merge(part, 1, Integer::sum);
        }
        costs = Collections.unmodifiableMap(units);
        int height = pattern.length / width;
        grid = new Grid(width, height, cells);
        boolean tool = result.equals("flint_knife") || result.equals("copper_pickaxe");
        recipe = new CraftingRecipe(
            "recipe:trial_" + number,
            number,
            Arrays.asList("CRAFT-001", "CRAFT-002", "catalogue/" + number),
            width,
            height,
            ingredients,
            shaped,
            "item:" + result,
            count,
            difficulty,
            tool ? 2 : null,
            minimum,
            null,
            false,
            false);
    }

    public String benchId() {
        return bench.id;
    }

    /** Match the grid for the read-only preview before checking the open station. */
    static TrialRecipe match(Grid input) {
        if (input == null) return null;
        for (Stack cell : input.getCells()) {
            if (cell != null && "item:planks".equals(cell.getItemId()) && cell.getSubtype() > 3) return null;
        }
        OrderedCraftingRules.Match match = RULES.firstMatch(input);
        if (match == null) return null;
        for (TrialRecipe entry : ALL) {
            if (entry.recipe == match.getRecipe()) return entry;
        }
        return null;
    }

    Observation observe(int rawXp, boolean energy, boolean web) {
        return observe(bench, grid, rawXp, energy, web, 0);
    }

    Observation observe(Bench station, Grid input, int rawXp, boolean energy, boolean web, long inputVersion) {
        return CraftingSessionRules.observe(
            RULES,
            input,
            context(station, rawXp, energy, web),
            recipe.getMaximumQuality(),
            result + "#" + outputSubtype,
            inputVersion);
    }

    Context context(Bench station, int rawXp, boolean energy, boolean web) {
        float levelBonus = .02f * ProgressionRules.levelForRawXp(rawXp, false);
        // CRAFT-001: recipes without a material check get the same bonus at any workbench.
        float bonus = station != Bench.HAND && recipe.getRequiredBenchDurability() == null ? .2f : station.bonus;
        return new Context(
            rawXp,
            2,
            2,
            energy,
            web,
            station != Bench.HAND,
            station.durability,
            levelBonus,
            bonus,
            false,
            false,
            0);
    }
}
