package com.github.limingzxc.mitenewera.harvest;

import java.util.ArrayList;

import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.harvest.drop.OreYield;

/** Block metadata is provenance. Carried ore is always subtype zero and always places as one. */
public final class CopperOre extends BlockOre {

    public CopperOre() {
        setHardness(2.5f);
        setHarvestLevel("pickaxe", 2);
        setBlockName("mitenewera.copper_ore");
        setBlockTextureName("minecraft:iron_ore");
        setStepSound(soundTypeStone);
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int getRenderColor(int metadata) {
        return 0xffb58a;
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
        return getRenderColor(0);
    }

    public static final class OreItem extends ItemBlock {

        public OreItem(Block block) {
            super(block);
            setMaxStackSize(4);
        }

        @Override
        @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
        public int getColorFromItemStack(ItemStack stack, int pass) {
            return field_150939_a.getRenderColor(0);
        }

        @Override
        public int getMetadata(int aux) {
            return OreYield.PLACED;
        }
    }

    @Override
    public int damageDropped(int meta) {
        return 0;
    }

    @Override
    public int getExpDrop(IBlockAccess world, int meta, int fortune) {
        return 0;
    }

    @Override
    public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
        ArrayList<ItemStack> drops = new ArrayList<>();
        drops.add(new ItemStack(this));
        if (OreYield.units(true, meta, fortune, world.rand) > 1) drops.add(new ItemStack(this));
        return drops;
    }

}
