package com.github.limingzxc.mitenewera.world.gen;

import java.util.Arrays;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.MapGenCaves;

/** Uses the Forge 1.7.10 walk, branch geometry and ocean checks for a single target chunk. */
final class TunnelGenerator extends MapGenCaves {

    private final int[] pendingSand = new int[256];
    private int protectedIndex;

    @Override
    public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
        Arrays.fill(pendingSand, 0);
        protectedIndex = -1;
        super.func_151539_a(provider, world, chunkX, chunkZ, blocks);
        settleSand(blocks);
    }

    @Override
    protected void func_151538_a(World world, int sourceX, int sourceZ, int targetX, int targetZ, Block[] blocks) {
        int count = frequency(center(world, sourceX, sourceZ)).nodes(rand);
        for (int i = 0; i < count; i++) {
            int x = sourceX * 16 + rand.nextInt(16);
            int y = rand.nextInt(rand.nextInt(120) + 8);
            int z = sourceZ * 16 + rand.nextInt(16);
            int tunnels = 1;
            if (rand.nextInt(4) == 0) {
                func_151542_a(rand.nextLong(), targetX, targetZ, blocks, x, y, z);
                tunnels += rand.nextInt(4);
            }
            for (int n = 0; n < tunnels; n++) {
                carveTunnel(rand, targetX, targetZ, blocks, x, y, z);
            }
        }
    }

    void carveTunnel(Random random, int targetX, int targetZ, Block[] blocks, int x, int y, int z) {
        float yaw = random.nextFloat() * (float) Math.PI * 2;
        float pitch = (random.nextFloat() - 0.5F) / 4;
        float width = TunnelRules.width(random, y, random.nextFloat() * 2 + random.nextFloat());
        func_151541_a(random.nextLong(), targetX, targetZ, blocks, x, y, z, width, yaw, pitch, 0, 0, 1.0);
    }

    static BiomeGenBase center(World world, int chunkX, int chunkZ) {
        return world.getWorldChunkManager()
            .getBiomeGenAt(chunkX * 16 + 8, chunkZ * 16 + 8);
    }

    static TunnelRules frequency(BiomeGenBase biome) {
        if (biome == BiomeGenBase.plains || biome == BiomeGenBase.swampland) return TunnelRules.LOWLAND;
        if (biome == BiomeGenBase.iceMountains) return TunnelRules.ICE_MOUNTAINS;
        if (biome == BiomeGenBase.extremeHills) return TunnelRules.EXTREME_HILLS;
        return TunnelRules.NORMAL;
    }

    static boolean carveable(Block block) {
        return block == Blocks.stone || block == Blocks.grass
            || block == Blocks.dirt
            || block == Blocks.sand
            || block == Blocks.sandstone;
    }

    @Override
    protected void digBlock(Block[] blocks, int index, int x, int y, int z, int chunkX, int chunkZ, boolean foundTop) {
        // Forge passes the ellipsoid sample Y one below the actual buffer cell.
        int height = index & 255;
        if (index == protectedIndex) {
            protectedIndex--;
            return;
        }
        protectedIndex = -1;
        if (!carveable(blocks[index])) return;
        if (height < 10) {
            blocks[index] = Blocks.lava;
            return;
        }
        int end = index - height + 256;
        int top = index + 1;
        while (top < end && blocks[top] == Blocks.sand) top++;
        boolean sandAbove = top > index + 1;
        if ((sandAbove || blocks[index] == Blocks.sand) && top < end && blocks[top] == Blocks.water) {
            // Forge calls digBlock downwards through consecutive cells of this ellipsoid column.
            protectedIndex = index - 1;
            return;
        }
        if (blocks[index] == Blocks.sand) return;
        blocks[index] = null;
        if (foundTop && blocks[index - 1] == Blocks.dirt) {
            blocks[index - 1] = worldObj.getBiomeGenForCoords(chunkX * 16 + x, chunkZ * 16 + z).topBlock;
        } else if (sandAbove && pendingSand[index >>> 8] == 0) {
            pendingSand[index >>> 8] = index + 1;
        }
    }

    void settleSand(Block[] blocks) {
        for (int start : pendingSand) {
            if (start == 0) continue;
            int floor = start & ~255;
            for (int bottom = start; bottom >= floor + 48; bottom--) {
                if (blocks[bottom] != Blocks.sand || !open(blocks[bottom - 1])) continue;
                int destination = bottom;
                while (destination > floor && open(blocks[destination - 1])) destination--;
                for (int i = bottom; i < floor + 256 && blocks[i] == Blocks.sand; i++) {
                    blocks[destination++] = Blocks.sand;
                    blocks[i] = null;
                }
                break;
            }
        }
    }

    private static boolean open(Block block) {
        return block == null || block == Blocks.air || block == Blocks.web;
    }
}
