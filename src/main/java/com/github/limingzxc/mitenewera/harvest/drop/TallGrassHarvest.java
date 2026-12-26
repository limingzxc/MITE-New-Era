package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.ArrayList;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

/** The Forge harvester remains visible during event callbacks, even for unrelated drop queries. */
public final class TallGrassHarvest {

    private static final ThreadLocal<TallGrassHarvest> PENDING = new ThreadLocal<>();

    private final World world;
    private final int x, y, z;

    private TallGrassHarvest(World world, int x, int y, int z) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static void harvest(World world, EntityPlayer player, int x, int y, int z, ItemStack tool,
        Runnable harvest) {
        if (world.isRemote || player.worldObj != world
            || player instanceof FakePlayer
            || player.capabilities.isCreativeMode
            || !player.isEntityAlive()
            || (tool != null && tool.getItem() instanceof ItemShears)) {
            harvest.run();
            return;
        }
        PENDING.set(new TallGrassHarvest(world, x, y, z));
        try {
            harvest.run();
        } finally {
            PENDING.remove();
        }
    }

    public static ArrayList<ItemStack> drops(World world, int x, int y, int z, int subtype) {
        TallGrassHarvest pending = PENDING.get();
        boolean eligible = pending != null && pending.world == world
            && pending.x == x
            && pending.y == y
            && pending.z == z;
        if (eligible) PENDING.remove();
        ArrayList<ItemStack> result = new ArrayList<>(1);
        if (TallGrassSeeds.drops(subtype, eligible, world.rand::nextInt)) {
            result.add(new ItemStack(Items.wheat_seeds));
        }
        return result;
    }
}
