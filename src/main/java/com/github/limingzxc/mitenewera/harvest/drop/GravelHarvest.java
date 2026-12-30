package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.ArrayList;
import java.util.Random;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.content.GravelItemMetadata;
import com.github.limingzxc.mitenewera.content.GravelMaterials;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.Decision;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.SpecialDrop;

/** A single player harvest is eligible for one roll before Forge publishes the mutable drops event. */
public final class GravelHarvest {

    private static final ThreadLocal<GravelHarvest> PENDING = new ThreadLocal<>();

    private static final ThreadLocal<Random> SURVIVAL_ROLL = new ThreadLocal<>();

    public static void harvest(World world, int x, int y, int z, int metadata, int fortune, Random random) {
        SURVIVAL_ROLL.set(random);
        try {
            Blocks.gravel.dropBlockAsItem(world, x, y, z, metadata, fortune);
        } finally {
            // Forge can skip getDrops entirely when restoring snapshots.
            SURVIVAL_ROLL.remove();
        }
    }

    /** Null delegates standalone queries, non-player drops, explosions and village roads to Forge. */
    public static ArrayList<ItemStack> takeDrops(int metadata, int fortune) {
        Random random = SURVIVAL_ROLL.get();
        if (random == null) return null;
        SURVIVAL_ROLL.remove();
        Decision result = select(metadata, fortune, random::nextInt);
        if (result.getOrdinaryReason() == GravelDropRules.OrdinaryReason.VILLAGE_ROAD) return null;

        // A missed special roll is gravel. Calling getDrops again would add a second flint lottery.
        ArrayList<ItemStack> drops = new ArrayList<>(1);
        drops.add(
            result.delegatesOrdinaryDrop() ? new ItemStack(Blocks.gravel, 1, GravelItemMetadata.itemMetadata(metadata))
                : new ItemStack(resolve(result.getSpecialDrop()), 1, 0));
        return drops;
    }

    static Decision select(int metadata, int fortune, GravelDropRules.RandomSource random) {
        return GravelMetadata.harvest(metadata, fortune, random);
    }

    private final World world;
    private final int x;
    private final int y;
    private final int z;

    private GravelHarvest(World world, int x, int y, int z) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static void harvest(World world, int x, int y, int z, int metadata, int fortune, EntityPlayer player) {
        if (!world.isRemote && player != null
            && player.worldObj == world
            && !(player instanceof FakePlayer)
            && !player.capabilities.isCreativeMode
            && fortune >= 0
            && metadata >= 0
            && metadata <= 15) {
            PENDING.set(new GravelHarvest(world, x, y, z));
        }
        try {
            Blocks.gravel.dropBlockAsItem(world, x, y, z, metadata, fortune);
        } finally {
            PENDING.remove();
        }
    }

    /** Return null to leave the ordinary Forge query intact, including for explosions and machines. */
    public static ArrayList<ItemStack> consume(World world, int x, int y, int z, int metadata, int fortune) {
        GravelHarvest pending = PENDING.get();
        if (pending == null || pending.world != world || pending.x != x || pending.y != y || pending.z != z) {
            return null;
        }
        // Forge's harvester field is still set while it posts the event. Nested drops must not inherit this roll.
        PENDING.remove();
        Decision decision = GravelMetadata.harvest(metadata, fortune, world.rand::nextInt);
        if (decision.delegatesOrdinaryDrop()) return null;
        ArrayList<ItemStack> drops = new ArrayList<>(1);
        drops.add(new ItemStack(resolve(decision.getSpecialDrop())));
        return drops;
    }

    private static Item resolve(SpecialDrop drop) {
        switch (drop) {
            case FLINT:
                return Items.flint;
            case GOLD_NUGGET:
                return Items.gold_nugget;
            case COPPER_NUGGET:
                return R196ContentItems.requireItem("copper_nugget");
            default:
                return R196ContentItems.requireItem(
                    GravelMaterials.valueOf(drop.name())
                        .registryName());
        }
    }
}
