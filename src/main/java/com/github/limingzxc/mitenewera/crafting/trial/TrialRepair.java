package com.github.limingzxc.mitenewera.crafting.trial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.github.limingzxc.mitenewera.crafting.CraftingRecipe;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Observation;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe.Bench;
import com.github.limingzxc.mitenewera.item.repair.SameItemRepairRules;
import com.github.limingzxc.mitenewera.item.repair.SameItemRepairRules.ItemFacts;
import com.github.limingzxc.mitenewera.item.repair.SameItemRepairRules.Terms;

/** P19. A private dynamic order issued only after both ordinary copper tools have passed validation. */
final class TrialRepair {

    private static final CraftingRecipe TOOL = TrialRecipe.PICKAXE.recipe;
    private static final SameItemRepairRules.Context CONTEXT = new SameItemRepairRules.Context(
        TOOL.getUnmodifiedDifficulty(),
        TOOL.getMaximumQuality(),
        false,
        false,
        true);

    final int damage;
    private final String key;
    private final OrderedCraftingRules rules;
    private final Grid grid;

    static TrialRepair quote(int first, int wear, int second, int otherWear, int maximum, TrialRepair previous) {
        if (first < 0 || first >= second
            || second >= 9
            || wear <= 0
            || wear >= maximum
            || otherWear <= 0
            || otherWear >= maximum) return null;
        String key = "repair/" + first + "/" + wear + "/" + second + "/" + otherWear + "/" + maximum;
        if (previous != null && previous.key.equals(key)) return previous;
        Terms terms = SameItemRepairRules.quote(tool(wear, maximum), tool(otherWear, maximum), CONTEXT)
            .getTerms();
        return terms == null ? null : new TrialRepair(first, second, key, terms);
    }

    private static ItemFacts tool(int damage, int maximum) {
        return new ItemFacts(TOOL.getOutputId(), 0, 1, 2, false, true, maximum, damage, false, null);
    }

    private TrialRepair(int first, int second, String key, Terms terms) {
        this.key = key;
        ItemFacts output = terms.getOutput();
        damage = output.getDamage();
        // Occupied slots represent validated repair inputs. Ordinary recipes still reject damaged ingredients.
        String id = "item:trial_repair_input";
        Ingredient input = new Ingredient(id, 0);
        List<Stack> cells = new ArrayList<>(Collections.nCopies(9, null));
        cells.set(first, new Stack(id, 0, terms.getConsumedFirstCount(), 0));
        cells.set(second, new Stack(id, 0, terms.getConsumedSecondCount(), 0));
        grid = new Grid(3, 3, cells);
        CraftingRecipe order = new CraftingRecipe(
            "recipe:trial_copper_repair",
            0,
            Collections.singletonList("DIFF-P-009"),
            2,
            1,
            Arrays.asList(input, input),
            false,
            output.getItemId(),
            output.getCount(),
            terms.getUnmodifiedDifficulty(),
            output.getQuality(),
            TOOL.getRequiredBenchDurability(),
            null,
            terms.isManufacturingXpExempt(),
            false);
        rules = new OrderedCraftingRules(Collections.singletonList(order));
    }

    Observation observe(Bench station, int rawXp, boolean energy, boolean web, long version) {
        return CraftingSessionRules
            .observe(rules, grid, TrialRecipe.PICKAXE.context(station, rawXp, energy, web), 2, key, version);
    }
}
