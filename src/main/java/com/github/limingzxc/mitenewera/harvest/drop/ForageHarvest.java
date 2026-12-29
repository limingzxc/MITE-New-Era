package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.ArrayList;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.harvest.drop.ForageRules.Drop;

public final class ForageHarvest {

    private static final ThreadLocal<Random> PLAYER = new ThreadLocal<>();

    private ForageHarvest() {}

    public static void harvest(Block block, World world, int x, int y, int z, int meta, int fortune, Random rng) {
        PLAYER.set(rng);
        try {
            block.dropBlockAsItem(world, x, y, z, meta, fortune);
        } finally {
            PLAYER.remove();
        }
    }

    public static ArrayList<ItemStack> drops(Block block, World world, int x, int z, int meta) {
        if (block != Blocks.leaves && block != Blocks.tallgrass || world.isRemote) return null;
        Random rng = PLAYER.get();
        PLAYER.remove();
        ArrayList<ItemStack> result = new ArrayList<>(1);
        Drop drop;
        if (block == Blocks.tallgrass) drop = ForageRules.grass(meta, rng != null, rng);
        else {
            BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
            int id = biome.biomeID;
            if (id >= 128) id -= 128;
            drop = ForageRules.leaves(
                meta,
                id == BiomeGenBase.swampland.biomeID,
                id == BiomeGenBase.jungle.biomeID || id == BiomeGenBase.jungleHills.biomeID
                    || id == BiomeGenBase.jungleEdge.biomeID,
                rng == null ? world.rand : rng);
        }
        switch (drop) {
            case SAPLING:
                result.add(new ItemStack(Blocks.sapling, 1, meta & 3));
                break;
            case STICK:
                result.add(new ItemStack(Items.stick));
                break;
            case SEEDS:
                result.add(new ItemStack(Items.wheat_seeds));
                break;
            case APPLE:
                result.add(new ItemStack(Items.apple));
                break;
            case ORANGE:
                result.add(new ItemStack(EarlyContent.ORANGE));
                break;
            case BANANA:
                result.add(new ItemStack(EarlyContent.BANANA));
                break;
            default:
                break;
        }
        return result;
    }
}
