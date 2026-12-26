package com.github.limingzxc.mitenewera.trial;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** GATHER-003/004. A placed vein stays distinguishable in the chunk, not on the smelting input. */
public final class CopperOre extends Block {

    public static final CopperOre BLOCK = new CopperOre();

    private CopperOre() {
        super(Material.rock);
        setBlockName("mitenewera.copper_ore");
        setBlockTextureName("copper_ore");
    }

    @Override
    public int onBlockPlaced(World world, int x, int y, int z, int face, float hitX, float hitY, float hitZ, int meta) {
        return 1;
    }

    public static final class Check implements HostRuleCheck {

        @Override
        public String id() {
            return "C05-01-copper-ore";
        }

        @Override
        public void verify(HostTestContext context) {
            World world = context.getWorld();
            Item ore = Item.getItemFromBlock(BLOCK);
            if (ore == null || BLOCK.getBlockHardness(world, 0, 0, 0) != 2.5F
                || BLOCK.onBlockPlaced(world, 0, 0, 0, 1, 0, 0, 0, 0) != 1
                || FurnaceRecipes.smelting()
                    .getSmeltingResult(new ItemStack(ore)) != null) {
                throw new AssertionError("Ore identity, placement, hardness or furnace restriction changed");
            }
            for (int meta : new int[] { 0, 1 }) {
                for (int fortune : new int[] { 0, 3 }) {
                    List<ItemStack> drops = BLOCK.getDrops(world, 0, 0, 0, meta, fortune);
                    if (BLOCK.getHarvestLevel(meta) != 2 || !"pickaxe".equals(BLOCK.getHarvestTool(meta))
                        || drops.size() != 1
                        || !ItemStack.areItemStacksEqual(drops.get(0), new ItemStack(ore))) {
                        throw new AssertionError("Expected one ordinary copper ore, meta " + meta + " F" + fortune);
                    }
                }
            }
        }
    }
}
