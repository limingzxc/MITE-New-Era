package com.github.limingzxc.mitenewera.crafting;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.MiteNewEra;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class ToolBench extends BlockWorkbench {

    public static final int GUI = 1;

    public ToolBench() {
        setBlockName("mitenewera.tool_bench");
        setBlockTextureName("minecraft:crafting_table");
        setStepSound(soundTypeWood);
        setHardness(1.6f);
    }

    @Override
    public int damageDropped(int meta) {
        return meta;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int face, int meta) {
        if (face == 0 || face == 3 || face == 5)
            return meta == 4 ? Blocks.stained_hardened_clay.getIcon(face, 1) : Blocks.planks.getIcon(face, meta & 3);
        return super.getIcon(face, meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List<ItemStack> out) {
        for (int i = 0; i <= 4; i++) out.add(new ItemStack(item, 1, i));
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hx, float hy,
        float hz) {
        if (!world.isRemote && world.getBlockMetadata(x, y, z) <= 4)
            player.openGui(MiteNewEra.instance, GUI, world, x, y, z);
        return true;
    }

    public static final class BenchItem extends ItemBlock {

        public BenchItem(Block block) {
            super(block);
            setHasSubtypes(true);
            setMaxStackSize(4);
        }

        @Override
        public int getMetadata(int meta) {
            return meta;
        }

        @Override
        public String getUnlocalizedName(ItemStack stack) {
            return super.getUnlocalizedName() + "." + stack.getItemDamage();
        }
    }

    public static final class Menu extends ContainerWorkbench {

        private final World world;
        private final int x, y, z;
        public final int material;

        public Menu(InventoryPlayer inventory, World world, int x, int y, int z) {
            super(inventory, world, x, y, z);
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            material = world.getBlockMetadata(x, y, z);
        }

        @Override
        public boolean canInteractWith(EntityPlayer player) {
            return player.worldObj == world && material <= 4
                && world.getBlock(x, y, z) instanceof ToolBench
                && world.getBlockMetadata(x, y, z) == material
                && player.getDistanceSq(x + .5, y + .5, z + .5) <= 64;
        }
    }
}
