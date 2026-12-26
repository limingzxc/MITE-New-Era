package com.github.limingzxc.mitenewera.production.kiln;

import java.util.Objects;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.R196ContentItems;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Standalone cobblestone furnace. Never publishes this recipe to the native smelting registry. */
public final class CopperKiln extends BlockContainer {

    private static final String NAME = "copper_kiln";
    private static final int[] FRONT = { 2, 5, 3, 4 };
    static final int LIT = 8;
    private static CopperKiln instance;
    final Item ore;

    @SideOnly(Side.CLIENT)
    private IIcon top, cold, hot;

    private CopperKiln(Item ore) {
        super(Material.rock);
        this.ore = Objects.requireNonNull(ore);
        setBlockName(MiteNewEra.MODID + "." + NAME);
        setCreativeTab(CreativeTabs.tabDecorations);
        setHardness(3.5F);
        setHarvestLevel("pickaxe", 0);
    }

    public static void register(Item copperOre) {
        if (instance != null) throw new IllegalStateException("Copper kiln already registered");
        if (new ItemStack(R196ContentItems.copperIngot()).getMaxStackSize() != KilnSmelting.OUTPUT_LIMIT) {
            throw new IllegalStateException("Unexpected copper ingot limit");
        }
        CopperKiln kiln = new CopperKiln(copperOre);
        GameRegistry.registerBlock(kiln, NAME);
        GameRegistry.registerTileEntity(CopperKilnTile.class, MiteNewEra.MODID + ":" + NAME);
        instance = kiln;
    }

    public static CopperKiln block() {
        if (instance == null) throw new IllegalStateException("Copper kiln not registered");
        return instance;
    }

    static ForgeDirection front(int meta) {
        int side = meta & 7;
        return side >= 2 && side <= 5 ? ForgeDirection.getOrientation(side) : ForgeDirection.SOUTH;
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        int quadrant = MathHelper.floor_double(placer.rotationYaw / 90.0D + 0.5D) & 3;
        world.setBlockMetadataWithNotify(x, y, z, FRONT[quadrant], 2);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new CopperKilnTile();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (world.isRemote) return true;
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof CopperKilnTile) {
            CopperKilnTile kiln = (CopperKilnTile) tile;
            if (player.isSneaking() && player.getHeldItem() == null
                || side == 1 && (player.getHeldItem() != null || kiln.outputReady())) {
                kiln.interact(player);
            } else {
                player.openGui(MiteNewEra.INSTANCE, KilnContainer.GUI_ID, world, x, y, z);
            }
        }
        return true;
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (!world.isRemote && tile instanceof CopperKilnTile) {
            for (ItemStack stack : ((CopperKilnTile) tile).drain()) {
                if (stack != null) dropBlockAsItem(world, x, y, z, stack);
            }
        }
        super.breakBlock(world, x, y, z, block, meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister icons) {
        String base = "furnace/cobblestone/";
        blockIcon = icons.registerIcon(base + "side");
        top = icons.registerIcon(base + "top");
        cold = icons.registerIcon(base + "front_off");
        hot = icons.registerIcon(base + "front_on");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        if (side < 2) return top;
        if (side != front(meta).ordinal()) return blockIcon;
        return (meta & LIT) == 0 ? cold : hot;
    }
}
