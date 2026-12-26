package com.github.limingzxc.mitenewera.world.gen;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraftforge.common.BiomeManager;

/** W-075. Only touches the local 16 x 256 x 16 buffer before structures are generated. */
final class CavernGenerator {

    private static final int BASE = 8;
    private static final int CACHE_LIMIT = 8;
    private final Map<Long, CavernShape> shapes = new LinkedHashMap<>(CACHE_LIMIT, 0.75F, true);
    private long cachedSeed;

    void carve(World world, int chunkX, int chunkZ, Block[] blocks) {
        long seed = world.getSeed();
        CavernSites sites = new CavernSites(
            seed,
            (x, z) -> !BiomeManager.oceanBiomes.contains(
                world.getWorldChunkManager()
                    .getBiomeGenAt(x * 16 + 8, z * 16 + 8)));
        CavernSites.Site site = sites.covering(chunkX, chunkZ);
        if (site == null) return;
        if (cachedSeed != seed) {
            shapes.clear();
            cachedSeed = seed;
        }
        long key = (long) site.x << 32 | (site.z & 0xffffffffL);
        CavernShape shape = shapes.get(key);
        if (shape == null) {
            shape = CavernShape.create(site.seed, site.mycelium, site.legacy);
            if (shapes.size() >= CACHE_LIMIT) shapes.remove(
                shapes.keySet()
                    .iterator()
                    .next());
            shapes.put(key, shape);
        }
        apply(shape, chunkX - site.x, chunkZ - site.z, blocks);
    }

    static void apply(CavernShape shape, int sliceX, int sliceZ, Block[] blocks) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int cellX = sliceX * 16 + x;
                int cellZ = sliceZ * 16 + z;
                int bottom = (x * 16 + z) * 256 + BASE;
                int highest = -1;
                for (int y = shape.lowest; y < CavernShape.HEIGHT; y++) {
                    if (!shape.air(cellX, y, cellZ)) continue;
                    blocks[bottom + y] = null;
                    highest = y;
                }
                if (highest < 0) continue;
                stabilize(blocks, bottom + highest + 1);
                if (shape.mycelium) floor(shape, cellX, cellZ, blocks, bottom);
            }
        }
    }

    private static void stabilize(Block[] blocks, int roof) {
        if (!(blocks[roof] instanceof BlockFalling)) return;
        if (blocks[roof + 1] == Blocks.water) {
            blocks[roof] = Blocks.clay;
        } else {
            blocks[roof] = blocks[roof] == Blocks.sand ? Blocks.sandstone : Blocks.stone;
        }
    }

    private static void floor(CavernShape shape, int x, int z, Block[] blocks, int bottom) {
        int end = Math.min(shape.lowest + 6, CavernShape.HEIGHT - 1);
        for (int y = Math.max(shape.lowest, 1); y < end; y++) {
            if (!shape.air(x, y, z) || shape.air(x, y - 1, z)) continue;
            Block above = blocks[bottom + y + 1];
            blocks[bottom + y] = above == null || above == Blocks.air ? Blocks.mycelium : Blocks.stone;
            blocks[bottom + y - 1] = Blocks.stone;
        }
    }
}
