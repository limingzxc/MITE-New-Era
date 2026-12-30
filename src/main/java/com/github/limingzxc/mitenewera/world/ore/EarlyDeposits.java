package com.github.limingzxc.mitenewera.world.ore;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.world.ore.OreAttemptRules.Resource;
import com.github.limingzxc.mitenewera.world.ore.OverworldOreStart.Column;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Axis;
import com.github.limingzxc.mitenewera.world.ore.OverworldVeinExpansion.Directions;

import cpw.mods.fml.common.IWorldGenerator;

/** WORLD-014/015/017. Use the host's populated chunk. Never recursively generate neighbours. */
public final class EarlyDeposits implements IWorldGenerator {

    private static final Axis[] AXES = Axis.values();

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider generator,
        IChunkProvider provider) {
        place(Resource.COPPER, EarlyContent.COPPER_ORE, world, random, chunkX, chunkZ);
    }

    public static void place(Resource type, Block output, World world, Random random, int chunkX, int chunkZ) {
        if (world.isRemote || world.provider.dimensionId != 0) return;
        OverworldOreBatchPlacement.place(
            type,
            random,
            () -> new Column(chunkX * 16 + random.nextInt(16), chunkZ * 16 + random.nextInt(16)),
            random::nextFloat,
            start -> world.blockExists(start.x, start.y, start.z),
            start -> world.getBlock(start.x, start.y, start.z) == Blocks.stone,
            random,
            chances -> random.nextInt(3) < chances,
            (x, y, z) -> x >> 4 == chunkX && z >> 4 == chunkZ
                && y > 0
                && y < 256
                && world.getBlock(x, y, z) == Blocks.stone
                && world.setBlock(x, y, z, output, 0, 2),
            new Directions() {

                public Axis nextAxis() {
                    return AXES[random.nextInt(3)];
                }

                public boolean nextPositive() {
                    return random.nextInt(2) != 0;
                }
            });
    }
}
