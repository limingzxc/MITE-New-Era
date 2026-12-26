package com.github.limingzxc.mitenewera.crafting.trial;

import java.util.Arrays;
import java.util.List;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

/** D05-05. Reserve the six native metal conversions for the timed grid in every game mode. */
final class InstantMetalRecipes {

    private InstantMetalRecipes() {}

    static void restrict(List<IRecipe> recipes) {
        // Forge converts only the three ingot-input recipes from RecipesIngots to ore recipes.
        restrictOre(recipes, "ingotGold", Items.gold_ingot, 1, new ItemStack(Items.gold_nugget, 9));
        restrictOre(recipes, "ingotGold", Items.gold_ingot, 9, new ItemStack(Blocks.gold_block));
        restrictOre(recipes, "ingotIron", Items.iron_ingot, 9, new ItemStack(Blocks.iron_block));
        remove(recipes, 3, new ItemStack(Items.gold_nugget), new ItemStack(Items.gold_ingot));
        remove(
            recipes,
            1,
            new ItemStack(Blocks.gold_block, 1, OreDictionary.WILDCARD_VALUE),
            new ItemStack(Items.gold_ingot, 9));
        remove(
            recipes,
            1,
            new ItemStack(Blocks.iron_block, 1, OreDictionary.WILDCARD_VALUE),
            new ItemStack(Items.iron_ingot, 9));
    }

    private static void remove(List<IRecipe> recipes, int side, ItemStack input, ItemStack output) {
        recipes.removeIf(recipe -> {
            if (recipe.getClass() != ShapedRecipes.class
                || !ItemStack.areItemStacksEqual(recipe.getRecipeOutput(), output)) return false;
            ShapedRecipes shaped = (ShapedRecipes) recipe;
            return shaped.recipeWidth == side && shaped.recipeHeight == side
                && shaped.recipeItems.length == side * side
                && Arrays.stream(shaped.recipeItems)
                    .allMatch(stack -> ItemStack.areItemStacksEqual(stack, input));
        });
    }

    private static void restrictOre(List<IRecipe> recipes, String name, Item ingot, int cells, ItemStack output) {
        List<ItemStack> ores = OreDictionary.getOres(name);
        for (int i = 0; i < recipes.size(); i++) {
            IRecipe recipe = recipes.get(i);
            if (recipe.getClass() != ShapedOreRecipe.class || recipe.getRecipeSize() != cells
                || !ItemStack.areItemStacksEqual(recipe.getRecipeOutput(), output)) continue;
            Object[] inputs = ((ShapedOreRecipe) recipe).getInput();
            if (!Arrays.stream(inputs)
                .allMatch(input -> input == ores)) continue;
            // Retain the live ore list and the original list position for other mods' ingots.
            String[] pattern = cells == 1 ? new String[] { "#" } : new String[] { "###", "###", "###" };
            recipes.set(i, new ShapedOreRecipe(output, pattern, '#', name) {

                @Override
                public boolean matches(InventoryCrafting grid, World world) {
                    if (!super.matches(grid, world)) return false;
                    for (int slot = 0; slot < grid.getSizeInventory(); slot++) {
                        ItemStack stack = grid.getStackInSlot(slot);
                        if (stack != null && stack.getItem() == ingot) return false;
                    }
                    return true;
                }
            });
        }
    }
}
