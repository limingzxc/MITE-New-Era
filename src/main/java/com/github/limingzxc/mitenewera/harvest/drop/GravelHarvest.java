package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.content.GravelItemMetadata;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.Decision;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.Facts;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.SpecialDrop;

/** Carry the server player's RNG only as far as the first candidate request, before Forge callbacks. */
public final class GravelHarvest {

    private static final ThreadLocal<Random> PENDING = new ThreadLocal<>();

    private GravelHarvest() {}

    public static void harvest(World world, int x, int y, int z, int metadata, int fortune, Random random) {
        PENDING.set(random);
        try {
            Blocks.gravel.dropBlockAsItem(world, x, y, z, metadata, fortune);
        } finally {
            // Forge can skip getDrops entirely when restoring snapshots.
            PENDING.remove();
        }
    }

    /** Null delegates standalone queries, non-player drops, explosions and village roads to Forge. */
    public static ArrayList<ItemStack> takeDrops(int metadata, int fortune) {
        Random random = PENDING.get();
        if (random == null) return null;
        PENDING.remove();
        Decision result = select(metadata, fortune, random::nextInt);
        if (result.getOrdinaryReason() == GravelDropRules.OrdinaryReason.VILLAGE_ROAD) return null;

        // A missed special roll is gravel. Calling getDrops again would add a second flint lottery.
        ArrayList<ItemStack> drops = new ArrayList<>(1);
        drops.add(
            result.delegatesOrdinaryDrop() ? new ItemStack(Blocks.gravel, 1, GravelItemMetadata.itemMetadata(metadata))
                : new ItemStack(material(result.getSpecialDrop()), 1, 0));
        return drops;
    }

    static Decision select(int metadata, int fortune, GravelDropRules.RandomSource random) {
        Facts facts = new Facts(metadata, true, false, GravelItemMetadata.itemMetadata(metadata) == 2, fortune);
        return GravelDropRules.evaluate(facts, random);
    }

    private static Item material(SpecialDrop drop) {
        if (drop == SpecialDrop.FLINT) return Items.flint;
        if (drop == SpecialDrop.GOLD_NUGGET) return Items.gold_nugget;
        return R196ContentItems.requireItem(
            drop.name()
                .toLowerCase(Locale.ROOT));
    }
}
