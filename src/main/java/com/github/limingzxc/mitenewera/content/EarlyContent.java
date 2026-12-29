package com.github.limingzxc.mitenewera.content;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;

import com.github.limingzxc.mitenewera.crafting.ToolBench;
import com.github.limingzxc.mitenewera.furnace.FurnaceBlock;
import com.github.limingzxc.mitenewera.furnace.SurvivalFurnace;
import com.github.limingzxc.mitenewera.harvest.CopperOre;
import com.github.limingzxc.mitenewera.item.EarlyTool;
import com.github.limingzxc.mitenewera.world.agriculture.WheatField;

import cpw.mods.fml.common.registry.GameRegistry;

/** Host identities are initialized once at preInit, never from a recipe lookup or a client class. */
public final class EarlyContent {

    private EarlyContent() {}

    public static final Item WATER_BOWL = new Item().setMaxStackSize(4)
        .setCreativeTab(CreativeTabs.tabFood)
        .setTextureName("minecraft:bowl");
    public static final Item FLOUR = new Item().setMaxStackSize(16)
        .setCreativeTab(CreativeTabs.tabMaterials)
        .setTextureName("minecraft:sugar");
    public static final Item DOUGH = new ItemFood(6, 0f, false).setTextureName("minecraft:clay_ball")
        .setMaxStackSize(16);
    public static final Item LAMB = new ItemFood(3, 0f, true).setTextureName("minecraft:porkchop_raw")
        .setMaxStackSize(16);
    public static final Item COOKED_LAMB = new ItemFood(6, 0f, true).setTextureName("minecraft:porkchop_cooked")
        .setMaxStackSize(16);
    public static final EarlyTool HOE = new EarlyTool(EarlyTool.Kind.HOE, "minecraft:iron_hoe");
    public static final WheatField.Dead DEAD_WHEAT = new WheatField.Dead();
    public static final Item ORANGE = new ItemFood(2, 0f, false).setTextureName("minecraft:apple")
        .setMaxStackSize(16);
    public static final Item BANANA = new ItemFood(2, 0f, false).setTextureName("minecraft:melon")
        .setMaxStackSize(16);
    public static final Item SINEW = new Item().setMaxStackSize(16)
        .setCreativeTab(CreativeTabs.tabMaterials)
        .setTextureName("minecraft:string");
    public static final EarlyTool KNIFE = new EarlyTool(EarlyTool.Kind.KNIFE, "minecraft:stone_sword");
    public static final EarlyTool HATCHET = new EarlyTool(EarlyTool.Kind.HATCHET, "minecraft:stone_axe");
    public static final EarlyTool SHOVEL = new EarlyTool(EarlyTool.Kind.SHOVEL, "minecraft:stone_shovel");
    public static final EarlyTool AXE = new EarlyTool(EarlyTool.Kind.AXE, "minecraft:iron_axe");
    public static final EarlyTool PICK = new EarlyTool(EarlyTool.Kind.PICK, "minecraft:iron_pickaxe");
    public static final ToolBench BENCH = new ToolBench();
    public static final CopperOre COPPER_ORE = new CopperOre();
    public static final FurnaceBlock CLAY_FURNACE = new FurnaceBlock(true);
    public static final FurnaceBlock STONE_FURNACE = new FurnaceBlock(false);

    public static void register() {
        register(WATER_BOWL, "water_bowl");
        register(FLOUR, "flour");
        register(DOUGH, "dough");
        register(LAMB, "lamb");
        register(COOKED_LAMB, "cooked_lamb");
        register(HOE, "copper_hoe");
        GameRegistry.registerBlock(DEAD_WHEAT, "dead_wheat");
        register(SINEW, "sinew");
        register(ORANGE, "orange");
        register(BANANA, "banana");
        register(KNIFE, "flint_knife");
        register(HATCHET, "flint_hatchet");
        register(SHOVEL, "flint_shovel");
        register(AXE, "flint_axe");
        register(PICK, "copper_pickaxe");
        GameRegistry.registerBlock(BENCH, ToolBench.BenchItem.class, "tool_bench");
        GameRegistry.registerBlock(COPPER_ORE, CopperOre.OreItem.class, "copper_ore");
        GameRegistry.registerBlock(CLAY_FURNACE, FurnaceBlock.FurnaceItem.class, "clay_furnace");
        GameRegistry.registerBlock(STONE_FURNACE, FurnaceBlock.FurnaceItem.class, "stone_furnace");
        GameRegistry.registerTileEntity(SurvivalFurnace.Clay.class, "mitenewera:clay_furnace");
        GameRegistry.registerTileEntity(SurvivalFurnace.Stone.class, "mitenewera:stone_furnace");
        // Evaluated item limits (not the vanilla Inventory limit), scoped to the survival route.
        blockLimits(
            4,
            Blocks.stone,
            Blocks.grass,
            Blocks.dirt,
            Blocks.cobblestone,
            Blocks.sand,
            Blocks.sandstone,
            Blocks.gravel,
            Blocks.log,
            Blocks.log2,
            Blocks.leaves,
            Blocks.leaves2,
            Blocks.web,
            Blocks.clay,
            Blocks.chest,
            Blocks.coal_ore,
            Blocks.iron_ore,
            Blocks.gold_ore,
            Blocks.redstone_ore,
            Blocks.emerald_ore,
            Blocks.diamond_ore,
            Blocks.lapis_ore,
            Blocks.quartz_ore,
            Blocks.crafting_table);
        blockLimits(8, Blocks.planks, Blocks.wool, Blocks.ladder, Blocks.fence);
        blockLimits(16, Blocks.torch, Blocks.sapling);
        blockLimits(32, Blocks.tallgrass, Blocks.brown_mushroom, Blocks.red_mushroom);
        blockLimits(1, Blocks.furnace);
        Items.string.setMaxStackSize(16);
        Items.clay_ball.setMaxStackSize(16);
        Items.coal.setMaxStackSize(16);
        Items.wheat.setMaxStackSize(16);
        Items.bowl.setMaxStackSize(16);
        Items.leather.setMaxStackSize(16);
        Items.flint.setMaxStackSize(16);
        Items.stick.setMaxStackSize(32);
        Items.iron_ingot.setMaxStackSize(8);
        Items.brick.setMaxStackSize(8);
        Items.mushroom_stew.setMaxStackSize(4);
        for (Item food : new Item[] { Items.apple, Items.bread, Items.beef, Items.cooked_beef, Items.porkchop,
            Items.cooked_porkchop, Items.chicken, Items.cooked_chicken }) food.setMaxStackSize(16);
    }

    private static void blockLimits(int limit, Block... blocks) {
        for (Block block : blocks) Item.getItemFromBlock(block)
            .setMaxStackSize(limit);
    }

    private static void register(Item item, String name) {
        GameRegistry.registerItem(item.setUnlocalizedName("mitenewera." + name), name);
    }
}
