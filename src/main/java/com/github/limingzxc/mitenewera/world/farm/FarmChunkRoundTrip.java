package com.github.limingzxc.mitenewera.world.farm;

import net.minecraft.init.Blocks;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import com.github.limingzxc.mitenewera.testing.HostChunkRoundTrip;

/** F02-08. Verify the high bits of the soil and wheat in the same region snapshot. */
final class FarmChunkRoundTrip {

    private FarmChunkRoundTrip() {}

    static void verify(WorldServer world, int x, int soilY, int z) {
        if (!world.blockExists(x, soilY, z) || world.getBlock(x, soilY, z) != Blocks.farmland
            || world.getBlock(x, soilY + 1, z) != Blocks.wheat) {
            throw new AssertionError("Expected loaded wheat on farmland");
        }
        int soil = world.getBlockMetadata(x, soilY, z);
        int crop = world.getBlockMetadata(x, soilY + 1, z);
        if (!FarmlandRules.fertilized(soil) || !CropGrowthRules.diseased(crop)) {
            throw new AssertionError("Farm save must exercise both high bits");
        }
        Chunk loaded = HostChunkRoundTrip.reload(world, x, z);
        int localX = x & 15, localZ = z & 15;
        if (loaded == null || loaded.getBlock(localX, soilY, localZ) != Blocks.farmland
            || loaded.getBlockMetadata(localX, soilY, localZ) != soil
            || loaded.getBlock(localX, soilY + 1, localZ) != Blocks.wheat
            || loaded.getBlockMetadata(localX, soilY + 1, localZ) != crop) {
            throw new AssertionError("Farm blocks or metadata changed in the Anvil round trip");
        }
    }
}
