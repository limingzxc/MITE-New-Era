package com.github.limingzxc.mitenewera.world.ore;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeDecorator;
import net.minecraftforge.common.DimensionManager;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;

/** F06-14. Negative chunk, one hit, positive X growth. The eastern neighbour must stay intact. */
public final class EarlyDepositsHostCheck extends BiomeDecorator implements HostRuleCheck {

    @Override
    public String id() {
        return "F06-14-early-deposits";
    }

    private static final class Rolls extends Random {

        int gates, coordinates, samples, axes;
        final boolean copper;

        Rolls(boolean copper) {
            this.copper = copper;
        }

        @Override
        public int nextInt(int bound) {
            if (bound == 10) return gates++ == 0 ? 0 : 9;
            if (bound == 16) return coordinates++ == 0 ? 14 : 8;
            if (bound == 2) return 1;
            if (bound == 3) {
                axes++;
                return 0;
            }
            throw new AssertionError("Unexpected vanilla generation draw " + bound);
        }

        @Override
        public float nextFloat() {
            require(samples < 2, "Unexpected height draw");
            return samples++ == 0 && !copper ? .5f : 0;
        }
    }

    @Override
    public void verify(HostTestContext context) {
        World world = context.getWorld();
        require(world.provider.dimensionId == 0, "Overworld fixture required");
        check(world, Resource.GRAVEL, Blocks.gravel, 76, 200);
        check(world, Resource.COAL, Blocks.coal_ore, 56, 50);
        check(world, Resource.COPPER, EarlyContent.COPPER_ORE, 51, 40);
        World nether = DimensionManager.getWorld(-1);
        require(nether != null, "No nether in host fixture");
        Rolls skipped = new Rolls(true);
        new EarlyDeposits().generate(skipped, -1, -1, nether, null, null);
        require(skipped.gates == 0, "Overworld budget used in nether");
    }

    private void check(World world, Resource type, Block output, int y, int budget) {
        int z = -8;
        for (int x = -2; x <= 0; x++)
            require(world.isAirBlock(x, y, z) && world.isAirBlock(x, y - 1, z), "Occupied seam fixture");
        try {
            for (int x = -2; x <= 0; x++) {
                world.setBlock(x, y - 1, z, Blocks.cobblestone, 0, 2);
                world.setBlock(x, y, z, Blocks.stone, 0, 2);
            }
            Rolls rolls = runGenerator(world, type);
            require(
                rolls.gates == budget && rolls.coordinates == 2 && rolls.samples == 2 && rolls.axes == 32,
                "Wrong attempt budget, start, or expansion " + type);
            for (int x = -2; x < 0; x++) require(
                world.getBlock(x, y, z) == output && world.getBlockMetadata(x, y, z) == 0,
                "Missing natural " + type);
            require(world.getBlock(0, y, z) == Blocks.stone, "Cross-chunk expansion " + type);
            world.setBlock(-2, y, z, Blocks.cobblestone, 0, 2);
            Rolls rejected = runGenerator(world, type);
            require(
                rejected.gates == budget && rejected.axes == 0 && world.getBlock(-2, y, z) == Blocks.cobblestone,
                "Non-stone replaced " + type);
        } finally {
            for (int x = -2; x <= 0; x++) for (int h = y; h >= y - 1; h--) world.setBlock(x, h, z, Blocks.air, 0, 2);
        }
    }

    private Rolls runGenerator(World world, Resource type) {
        Rolls rolls = new Rolls(type == Resource.COPPER);
        if (type == Resource.COPPER) new EarlyDeposits().generate(rolls, -1, -1, world, null, null);
        else {
            currentWorld = world;
            randomGenerator = rolls;
            chunk_X = chunk_Z = -16;
            try {
                if (type == Resource.GRAVEL) genStandardOre1(10, gravelGen, 0, 256);
                else genStandardOre1(20, coalGen, 0, 128);
            } finally {
                currentWorld = null;
                randomGenerator = null;
            }
        }
        return rolls;
    }
}
