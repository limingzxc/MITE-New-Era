package com.github.limingzxc.mitenewera.crafting.trial;

import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe.Bench;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** D06-01 single-order workstations. The hand station supplies no bench bonus or tier. */
public final class TrialCrafting {

    private static Block station;

    public static void register() {
        List<IRecipe> recipes = CraftingManager.getInstance()
            .getRecipeList();
        InstantMetalRecipes.restrict(recipes);
        if (Boolean.getBoolean("mitenewera.copperCamp") || Boolean.getBoolean("mitenewera.runHostTests")
            || (Boolean.getBoolean("mitenewera.enableHostTests")
                && "trial-grid".equals(System.getProperty("mitenewera.pairScenario")))) {
            removeInstantWoodPlanks(recipes);
            restrictInstantSticks(recipes);
            removeVanillaSmelting(Item.getItemFromBlock(Blocks.sand), new ItemStack(Blocks.glass));
            removeVanillaSmelting(Items.clay_ball, new ItemStack(Items.brick));
        }
        GameRegistry.registerItem(
            new Item().setUnlocalizedName("mitenewera.sinew")
                .setTextureName("minecraft:sinew")
                .setCreativeTab(CreativeTabs.tabMaterials),
            "sinew");
        GameRegistry.registerItem(
            new Item().setUnlocalizedName("mitenewera.flint_knife")
                .setTextureName("minecraft:tools/flint_knife")
                .setMaxStackSize(1)
                .setCreativeTab(CreativeTabs.tabTools),
            "flint_knife");
        for (Bench bench : Bench.values()) {
            Station block = new Station(bench);
            GameRegistry.registerBlock(block, bench.id);
            if (bench == Bench.HAND) station = block;
        }
        MinecraftForge.EVENT_BUS.register(new HandcraftingAccess());
        FMLCommonHandler.instance()
            .bus()
            .register(new TrialCrafting());
    }

    /** D05-04. Vanilla uses wildcard inputs, so this also defers 1.7 red sand in the camp. */
    private static void removeVanillaSmelting(Item input, ItemStack output) {
        Map<ItemStack, ItemStack> recipes = FurnaceRecipes.smelting()
            .getSmeltingList();
        ItemStack expected = new ItemStack(input, 1, OreDictionary.WILDCARD_VALUE);
        ItemStack target = null;
        for (Map.Entry<ItemStack, ItemStack> recipe : recipes.entrySet()) {
            ItemStack key = recipe.getKey();
            if (key.getItem() != input) continue;
            if (target != null || !ItemStack.areItemStacksEqual(key, expected)
                || !ItemStack.areItemStacksEqual(recipe.getValue(), output)) {
                throw new IllegalStateException("Unexpected vanilla smelting recipe for " + input);
            }
            target = key;
        }
        if (target == null) throw new IllegalStateException("Missing vanilla smelting recipe for " + input);
        recipes.remove(target);
    }

    /** D05-01/02. Defer log2 in the camp until its species have timed recipes. */
    private static void removeInstantWoodPlanks(List<IRecipe> recipes) {
        ShapedRecipes[] targets = new ShapedRecipes[6];
        for (IRecipe recipe : recipes) {
            if (recipe.getClass() != ShapedRecipes.class) continue;
            ShapedRecipes shaped = (ShapedRecipes) recipe;
            if (shaped.recipeWidth != 1 || shaped.recipeHeight != 1 || shaped.recipeItems.length != 1) continue;
            ItemStack input = shaped.recipeItems[0];
            if (input == null) continue;
            boolean newer = input.getItem() == Item.getItemFromBlock(Blocks.log2);
            if (!newer && input.getItem() != Item.getItemFromBlock(Blocks.log)) continue;
            int subtype = input.getItemDamage();
            if (subtype < 0 || subtype >= (newer ? 2 : 4)) continue;
            int wood = newer ? subtype + 4 : subtype;
            if (!ItemStack.areItemStacksEqual(input, new ItemStack(newer ? Blocks.log2 : Blocks.log, 1, subtype))
                || !ItemStack.areItemStacksEqual(shaped.getRecipeOutput(), new ItemStack(Blocks.planks, 4, wood)))
                continue;
            if (targets[wood] != null) throw new IllegalStateException("Ambiguous instant plank recipe: " + wood);
            targets[wood] = shaped;
        }
        for (ShapedRecipes target : targets) {
            if (target == null) throw new IllegalStateException("Missing vanilla plank recipe");
            recipes.remove(target);
        }
    }

    /** D05-03. Forge replaces vanilla sticks with a two-cell plankWood recipe. Preserve its position. */
    private static void restrictInstantSticks(List<IRecipe> recipes) {
        int index = -1;
        List<ItemStack> planks = OreDictionary.getOres("plankWood");
        for (int i = 0; i < recipes.size(); i++) {
            IRecipe recipe = recipes.get(i);
            if (recipe.getClass() != ShapedOreRecipe.class
                || !ItemStack.areItemStacksEqual(recipe.getRecipeOutput(), new ItemStack(Items.stick, 4))) continue;
            Object[] inputs = ((ShapedOreRecipe) recipe).getInput();
            if (inputs.length != 2 || inputs[0] != planks || inputs[1] != planks) continue;
            if (index != -1) throw new IllegalStateException("Ambiguous instant stick recipe");
            index = i;
        }
        if (index < 0) throw new IllegalStateException("Missing Forge stick recipe");
        IRecipe original = recipes.get(index);
        recipes.set(index, new IRecipe() {

            @Override
            public boolean matches(InventoryCrafting grid, World world) {
                if (!original.matches(grid, world)) return false;
                for (int i = 0; i < grid.getSizeInventory(); i++) {
                    ItemStack stack = grid.getStackInSlot(i);
                    // A 1.7-only plank must not unlock instant crafting for the other slot.
                    if (stack != null && stack.getItem() != Item.getItemFromBlock(Blocks.planks)) return true;
                }
                return false;
            }

            @Override
            public ItemStack getCraftingResult(InventoryCrafting grid) {
                return original.getCraftingResult(grid);
            }

            @Override
            public int getRecipeSize() {
                return original.getRecipeSize();
            }

            @Override
            public ItemStack getRecipeOutput() {
                return original.getRecipeOutput();
            }
        });
    }

    public static Block station() {
        return station;
    }

    private static final class Station extends Block {

        private final Bench bench;

        @SideOnly(Side.CLIENT)
        private IIcon top, front;

        Station(Bench bench) {
            super(Material.wood);
            this.bench = bench;
            setBlockName("mitenewera." + bench.id);
            setStepSound(soundTypeWood);
            setHardness(2.5f);
            setCreativeTab(CreativeTabs.tabDecorations);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister icons) {
            String faces = bench.metal == null ? "crafting_table_" : "crafting_table/" + bench.metal.key + "/";
            blockIcon = icons.registerIcon(faces + "side");
            front = icons.registerIcon(faces + "front");
            top = icons.registerIcon(bench == Bench.FLINT ? "crafting_table/flint/top" : "crafting_table_top");
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IIcon getIcon(int side, int metadata) {
            if (side == 0) return Blocks.planks.getIcon(0, 0);
            if (side == 1) return top;
            return side == 2 || side == 4 ? front : blockIcon;
        }

        @Override
        public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
            float hitY, float hitZ) {
            if (!world.isRemote && player instanceof EntityPlayerMP && player.worldObj == world) {
                player.openGui(MiteNewEra.INSTANCE, 1, world, x, y, z);
            }
            return true;
        }
    }

    public static TrialContainer container(EntityPlayer player, World world, int x, int y, int z) {
        if (player.worldObj != world || !world.blockExists(x, y, z)) return null;
        Block block = world.getBlock(x, y, z);
        if (block == Blocks.crafting_table) return new TrialContainer(player, world, x, y, z, block, Bench.HAND);
        if (!(block instanceof Station)) return null;
        return new TrialContainer(player, world, x, y, z, block, ((Station) block).bench);
    }

    // In 1.7.10 PlayerTickEvent on a server player follows movement packets. A quiet client must
    // still get one opportunity to craft per world tick. TrialContainer rejects duplicate player ages.
    @SubscribeEvent
    public void tick(ServerTickEvent event) {
        if (event.phase != Phase.END) return;
        for (EntityPlayerMP player : MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList) {
            advance(player);
        }
    }

    static void advance(EntityPlayerMP player) {
        if (player.openContainer instanceof TrialContainer) {
            ((TrialContainer) player.openContainer).advance(player);
        }
    }
}
