package com.github.limingzxc.mitenewera.world.gen;

import java.util.Arrays;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

/** Focused Forge checks on synthetic terrain buffers, without changing the test world's terrain. */
final class TunnelHostCheck {

    private TunnelHostCheck() {}

    static void verify(World world) {
        check(TunnelGenerator.frequency(BiomeGenBase.plains) == TunnelRules.LOWLAND, "Plains");
        check(TunnelGenerator.frequency(BiomeGenBase.swampland) == TunnelRules.LOWLAND, "Swampland");
        check(TunnelGenerator.frequency(BiomeGenBase.iceMountains) == TunnelRules.ICE_MOUNTAINS, "Ice mountains");
        check(TunnelGenerator.frequency(BiomeGenBase.extremeHills) == TunnelRules.EXTREME_HILLS, "Extreme hills");
        check(TunnelGenerator.frequency(BiomeGenBase.forest) == TunnelRules.NORMAL, "Forest");
        check(RavineGenerator.ocean(BiomeGenBase.ocean), "Ocean");
        check(RavineGenerator.ocean(BiomeGenBase.frozenOcean), "Frozen ocean");
        check(RavineGenerator.ocean(BiomeGenBase.deepOcean), "Deep ocean");
        check(!RavineGenerator.ocean(BiomeGenBase.river), "River");

        Block[] blocks = new Block[16 * 16 * 256];
        TunnelGenerator caves = new TunnelGenerator();
        RavineGenerator ravines = new RavineGenerator();
        // Initialize the generators with the host world before checking their surface callbacks.
        caves.func_151539_a(null, world, 0, 0, blocks);
        ravines.func_151539_a(null, world, 0, 0, blocks);
        Arrays.fill(blocks, Blocks.stone);
        checkCaves(caves, blocks);
        checkRavines(world, ravines, blocks);
        checkSeam(caves::carveTunnel, "Tunnel");
        checkSeam(ravines::carveRavine, "Ravine");
    }

    private interface Carver {

        void carve(Random random, int targetX, int targetZ, Block[] blocks, int x, int y, int z);
    }

    private static void checkSeam(Carver carver, String name) {
        Block[] west = new Block[16 * 16 * 256];
        Block[] east = new Block[west.length];
        Arrays.fill(west, Blocks.stone);
        Arrays.fill(east, Blocks.stone);
        // The fixed direction points east from X=14. Each buffer is carved independently.
        carver.carve(new Random(5137), 1, 0, east, 14, 28, 8);
        carver.carve(new Random(5137), 0, 0, west, 14, 28, 8);
        for (int z = 6; z <= 10; z++) {
            for (int y = 26; y <= 30; y++) {
                int cell = z * 256 + y;
                if (west[15 * 4096 + cell] == null && east[cell] == null) return;
            }
        }
        throw new AssertionError(name + " did not cross the chunk boundary");
    }

    private static void checkCaves(TunnelGenerator caves, Block[] blocks) {
        blocks[9] = Blocks.sand;
        blocks[10] = Blocks.sandstone;
        caves.digBlock(blocks, 9, 0, 8, 0, 0, 0, false);
        caves.digBlock(blocks, 10, 0, 9, 0, 0, 0, false);
        check(blocks[9] == Blocks.lava && blocks[10] == null, "Tunnel depth boundary");

        blocks[59] = Blocks.sand;
        blocks[60] = Blocks.sand;
        blocks[61] = Blocks.water;
        for (int i = 59; i >= 56; i--) caves.digBlock(blocks, i, 0, i - 1, 0, 0, 0, false);
        check(blocks[59] == Blocks.sand && blocks[58] == Blocks.stone && blocks[56] == Blocks.stone, "Wet roof");
        blocks[61] = null;
        blocks[56] = Blocks.web;
        blocks[57] = null;
        caves.digBlock(blocks, 59, 0, 58, 0, 0, 0, false);
        caves.digBlock(blocks, 58, 0, 57, 0, 0, 0, false);
        check(blocks[59] == Blocks.sand && blocks[58] == null, "Sand moved during carving");
        blocks[256 + 47] = Blocks.sand;
        caves.digBlock(blocks, 256 + 46, 0, 45, 1, 0, 0, false);
        caves.settleSand(blocks);
        check(blocks[56] == Blocks.sand && blocks[57] == Blocks.sand, "Sand did not settle through web");
        check(blocks[58] == null && blocks[59] == null && blocks[60] == null, "Duplicated sand");
        check(blocks[256 + 47] == Blocks.sand && blocks[256 + 46] == null, "Low sand moved");
    }

    private static void checkRavines(World world, RavineGenerator ravines, Block[] blocks) {
        blocks[9] = Blocks.sand;
        blocks[10] = Blocks.sandstone;
        ravines.digBlock(blocks, 9, 0, 8, 0, 0, 0, false);
        ravines.digBlock(blocks, 10, 0, 9, 0, 0, 0, false);
        check(blocks[9] == Blocks.flowing_lava && blocks[10] == null, "Ravine depth boundary");
        blocks[64] = Blocks.sandstone;
        blocks[65] = Blocks.sand;
        blocks[66] = Blocks.sand;
        blocks[67] = Blocks.sandstone;
        ravines.digBlock(blocks, 64, 0, 63, 0, 0, 0, false);
        check(blocks[64] == null && blocks[65] == null && blocks[66] == null, "Ravine did not clear sand");
        check(blocks[67] == Blocks.sandstone, "Ravine cleared sandstone above sand");
        blocks[69] = Blocks.dirt;
        blocks[70] = Blocks.grass;
        blocks[71] = Blocks.sand;
        ravines.digBlock(blocks, 70, 0, 69, 0, 0, 0, true);
        check(blocks[69] == world.getBiomeGenForCoords(0, 0).topBlock && blocks[71] == Blocks.sand, "Top recovery");
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
