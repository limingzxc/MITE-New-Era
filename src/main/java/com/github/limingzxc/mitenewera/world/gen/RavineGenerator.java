package com.github.limingzxc.mitenewera.world.gen;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.MapGenRavine;
import net.minecraftforge.common.BiomeManager;

final class RavineGenerator extends MapGenRavine {

    @Override
    public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
        // An ocean source is rejected before MapGenBase initializes its world field.
        // Keep the field valid for the isolated digBlock checks and later calls.
        this.worldObj = world;
        if (ocean(TunnelGenerator.center(world, chunkX, chunkZ))) return;
        super.func_151539_a(provider, world, chunkX, chunkZ, blocks);
    }

    @Override
    protected void func_151538_a(World world, int sourceX, int sourceZ, int targetX, int targetZ, Block[] blocks) {
        if (!TunnelRules.ravineStarts(rand, world.getSeed(), sourceX, sourceZ)) return;
        if (ocean(TunnelGenerator.center(world, sourceX, sourceZ))) return;
        int x = sourceX * 16 + rand.nextInt(16);
        int y = rand.nextInt(rand.nextInt(40) + 8) + 20;
        int z = sourceZ * 16 + rand.nextInt(16);
        carveRavine(rand, targetX, targetZ, blocks, x, y, z);
    }

    void carveRavine(Random random, int targetX, int targetZ, Block[] blocks, int x, int y, int z) {
        float yaw = random.nextFloat() * (float) Math.PI * 2;
        float pitch = (random.nextFloat() - 0.5F) / 4;
        float width = (random.nextFloat() * 2 + random.nextFloat()) * 2;
        func_151540_a(random.nextLong(), targetX, targetZ, blocks, x, y, z, width, yaw, pitch, 0, 0, 3.0);
    }

    static boolean ocean(BiomeGenBase biome) {
        return BiomeManager.oceanBiomes.contains(biome);
    }

    @Override
    protected void digBlock(Block[] blocks, int index, int x, int y, int z, int chunkX, int chunkZ, boolean foundTop) {
        if (!TunnelGenerator.carveable(blocks[index])) return;
        int height = index & 255;
        if (height < 10) {
            blocks[index] = Blocks.flowing_lava;
            return;
        }
        blocks[index] = null;
        if (foundTop && blocks[index - 1] == Blocks.dirt) {
            blocks[index - 1] = worldObj.getBiomeGenForCoords(chunkX * 16 + x, chunkZ * 16 + z).topBlock;
        } else {
            for (int i = index + 1; i < index - height + 256 && blocks[i] == Blocks.sand; i++) {
                blocks[i] = null;
            }
        }
    }
}
