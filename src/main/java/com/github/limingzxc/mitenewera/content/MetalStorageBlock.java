package com.github.limingzxc.mitenewera.content;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.world.IBlockAccess;

import com.github.limingzxc.mitenewera.MiteNewEra;

final class MetalStorageBlock extends Block {

    private final Metal metal;

    MetalStorageBlock(Metal metal) {
        super(Material.iron);
        this.metal = metal;
        String name = metal.key + "_block";
        setBlockName(MiteNewEra.MODID + "." + name);
        setBlockTextureName(name);
        setCreativeTab(CreativeTabs.tabBlock);
        setStepSound(soundTypeMetal);
        // Provisional Forge settings until per-block strength and tool requirements are specified.
        setHardness(5.0F);
        setResistance(10.0F);
        setHarvestLevel("pickaxe", 2);
    }

    @Override
    public boolean isBeaconBase(IBlockAccess world, int x, int y, int z, int beaconX, int beaconY, int beaconZ) {
        // DIFF-P-058 leaves ancient metal out of the beacon pyramid.
        return metal == Metal.COPPER || metal == Metal.SILVER || metal == Metal.MITHRIL || metal == Metal.ADAMANTIUM;
    }
}
