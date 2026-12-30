package com.github.limingzxc.mitenewera.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;
import com.github.limingzxc.mitenewera.item.EarlyTool;

/** Identity bindings for this finite recipe list, no wildcard registry-name or ore dictionary fallback. */
public final class EarlyCraftingItems {

    private static final Map<Item, String> IDS = new IdentityHashMap<>();
    private static final Map<String, Item> ITEMS = new HashMap<>();
    private static boolean ready;

    private EarlyCraftingItems() {}

    public static void bind() {
        bind(EarlyRecipes.PICK, EarlyContent.PICK);
        bind(EarlyRecipes.HOE, EarlyContent.HOE);
        bind(EarlyRecipes.FLOUR, EarlyContent.FLOUR);
        bind(EarlyRecipes.DOUGH, EarlyContent.DOUGH);
        bind(EarlyRecipes.WATER_BOWL, EarlyContent.WATER_BOWL);
        bind("item:wheat", Items.wheat);
        bind("item:wheat_seeds", Items.wheat_seeds);
        bind("item:bowl", Items.bowl);
        bind("item:brown_mushroom", Blocks.brown_mushroom);
        bind("item:red_mushroom", Blocks.red_mushroom);
        bind("item:mushroom_stew", Items.mushroom_stew);
        bind(EarlyRecipes.KNIFE, EarlyContent.KNIFE);
        bind(EarlyRecipes.HATCHET, EarlyContent.HATCHET);
        bind(EarlyRecipes.SHOVEL, EarlyContent.SHOVEL);
        bind(EarlyRecipes.AXE, EarlyContent.AXE);
        bind(EarlyRecipes.SINEW, EarlyContent.SINEW);
        bind(EarlyRecipes.BENCH, EarlyContent.BENCH);
        bind(EarlyRecipes.CHIP, R196ContentItems.requireItem(R196ContentItems.FLINT_FRAGMENT));
        bind(EarlyRecipes.NUGGET, R196ContentItems.copperNugget());
        bind(EarlyRecipes.INGOT, R196ContentItems.copperIngot());
        bind(EarlyRecipes.HIDE, Items.leather);
        bind(EarlyRecipes.STICK, Items.stick);
        bind(EarlyRecipes.SILK, Items.string);
        bind(EarlyRecipes.FLINT, Items.flint);
        bind(EarlyRecipes.LOG, Blocks.log);
        bind(EarlyRecipes.PLANK, Blocks.planks);
        bind(EarlyRecipes.CLAY_FURNACE, EarlyContent.CLAY_FURNACE);
        bind(EarlyRecipes.STONE_FURNACE, EarlyContent.STONE_FURNACE);
        bind("item:clay", Blocks.clay);
        bind("item:clay_ball", Items.clay_ball);
        bind("item:cobblestone", Blocks.cobblestone);
        bind("item:bed", Items.bed);
        bind("item:chest", Blocks.chest);
        bind("item:wooden_door", Items.wooden_door);
        bind("item:ladder", Blocks.ladder);
        bind("item:fence", Blocks.fence);
        bind("item:wool", Blocks.wool);
        bind("item:coal", Items.coal);
        bind("item:torch", Blocks.torch);
        for (CraftingRecipe recipe : EarlyRecipes.INSTANCE.rules()
            .getRecipes()) {
            if (!ITEMS.containsKey(recipe.getOutputId())) throw new IllegalStateException(recipe.getId());
            for (CraftingRecipe.Ingredient ingredient : recipe.getIngredients()) {
                if (ingredient != null && !ITEMS.containsKey(ingredient.getItemId()))
                    throw new IllegalStateException("Unbound ingredient in " + recipe.getId());
            }
        }
        ready = true;
    }

    private static void bind(String id, Block block) {
        bind(id, Item.getItemFromBlock(block));
    }

    private static void bind(String id, Item item) {
        if (item == null || IDS.put(item, id) != null || ITEMS.put(id, item) != null)
            throw new IllegalStateException("Missing or duplicate binding " + id);
    }

    /** Prevent autonomous lookups, native 2x2 and vanilla workbenches from minting a timed output. */
    public static boolean protectedResult(ItemStack result) {
        if (!ready || result == null) return false;
        Item item = result.getItem();
        if (item == Item.getItemFromBlock(Blocks.crafting_table) || item == Item.getItemFromBlock(Blocks.furnace)
            || item instanceof ItemPickaxe
            || item instanceof ItemAxe
            || item == Items.wooden_sword
            || item == Items.stone_sword
            || item == Items.stone_shovel
            || item == Items.stone_hoe
            || item == Items.wooden_hoe
            || item == Items.bread
            || item == Items.wooden_shovel) return true;
        String id = IDS.get(item);
        if (id != null) for (CraftingRecipe recipe : EarlyRecipes.INSTANCE.rules()
            .getRecipes()) {
                if (recipe.getOutputId()
                    .equals(id)) return true;
            }
        return false;
    }

    static Grid grid(InventoryCrafting matrix) {
        if (!ready) return null;
        int size = matrix.getSizeInventory();
        if (size != 4 && size != 9) return null;
        List<CraftingRecipe.Stack> cells = new ArrayList<>(size);
        boolean occupied = false;
        for (int i = 0; i < size; i++) {
            ItemStack stack = matrix.getStackInSlot(i);
            if (stack == null) {
                cells.add(null);
                continue;
            }
            occupied = true;
            String name = IDS.get(stack.getItem());
            if (name == null || stack.stackSize < 1 || stack.stackSize > stack.getMaxStackSize()) return null;
            boolean tool = stack.getItem() instanceof EarlyTool;
            int meta = tool ? 0 : stack.getItemDamage();
            if (meta < 0 || meta >= CraftingRecipe.WILDCARD_SUBTYPE || EarlyRecipes.PLANK.equals(name) && meta > 3)
                return null;
            cells.add(new CraftingRecipe.Stack(name, meta, stack.stackSize, tool ? stack.getItemDamage() : 0));
        }
        int width = size == 4 ? 2 : 3;
        return occupied ? new Grid(width, width, cells) : null;
    }

    /** Example stacks for the read-only guide. Oak is the example for wildcard planks. */
    public static ItemStack example(CraftingRecipe.Ingredient part) {
        int subtype = part.getSubtype();
        return new ItemStack(ITEMS.get(part.getItemId()), 1, subtype == CraftingRecipe.WILDCARD_SUBTYPE ? 0 : subtype);
    }

    public static ItemStack output(CraftingRecipe recipe, int quality) {
        Item item = ITEMS.get(recipe.getOutputId());
        if (item instanceof EarlyTool) return ((EarlyTool) item).crafted(quality);
        return new ItemStack(item, recipe.getOutputCount(), EarlyRecipes.INSTANCE.subtype(recipe));
    }
}
