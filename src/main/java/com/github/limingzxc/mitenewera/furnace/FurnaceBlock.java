package com.github.limingzxc.mitenewera.furnace;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.limingzxc.mitenewera.MiteNewEra;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class FurnaceBlock extends BlockContainer {

    public static final int GUI = 2;
    private final boolean clay;

    public FurnaceBlock(boolean clay) {
        super(clay ? Material.clay : Material.rock);
        this.clay = clay;
        setBlockName(clay ? "mitenewera.clay_furnace" : "mitenewera.stone_furnace");
        setHardness(clay ? .5f : 2f);
        setStepSound(clay ? soundTypeGravel : soundTypeStone);
        setCreativeTab(CreativeTabs.tabDecorations);
        setBlockTextureName(clay ? "minecraft:clay" : "minecraft:cobblestone");
        if (!clay) setHarvestLevel("pickaxe", 2);
    }

    public static final class FurnaceItem extends ItemBlock {

        public FurnaceItem(Block block) {
            super(block);
            setMaxStackSize(1);
        }
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return clay ? new SurvivalFurnace.Clay() : new SurvivalFurnace.Stone();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float a, float b,
        float c) {
        if (!world.isRemote) player.openGui(MiteNewEra.INSTANCE, GUI, world, x, y, z);
        return true;
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase entity, ItemStack stack) {
        int meta = new int[] { 2, 5, 3, 4 }[MathHelper.floor_double(entity.rotationYaw * 4d / 360d + .5) & 3];
        world.setBlockMetadataWithNotify(x, y, z, meta, 2);
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof SurvivalFurnace) ((SurvivalFurnace) tile).orient(ForgeDirection.getOrientation(meta));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        int facing = meta & 7;
        int front = facing < 2 ? 3 : facing;
        return side == front ? ((meta & 8) != 0 ? Blocks.lit_furnace : Blocks.furnace).getIcon(side, front) : blockIcon;
    }

    @Override
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        return (world.getBlockMetadata(x, y, z) & 8) == 0 ? 0 : Blocks.lit_furnace.getLightValue();
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block old, int meta) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (!world.isRemote && tile instanceof SurvivalFurnace) {
            SurvivalFurnace furnace = (SurvivalFurnace) tile;
            for (int i = 0; i < 3; i++) {
                ItemStack contents = furnace.getStackInSlotOnClosing(i);
                if (contents != null) dropBlockAsItem(world, x, y, z, contents);
            }
        }
        super.breakBlock(world, x, y, z, old, meta);
    }
}
