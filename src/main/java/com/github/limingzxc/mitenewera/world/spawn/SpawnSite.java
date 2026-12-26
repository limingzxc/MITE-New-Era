package com.github.limingzxc.mitenewera.world.spawn;

import java.util.function.IntPredicate;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

/** F03-04. Read-only, server-thread samples at an integer foot position in a loaded column. */
final class SpawnSite {

    private SpawnSite() {}

    /** WORLD-011. Ground eligibility only. Entity collision and further spawn checks remain separate. */
    static boolean groundAllows(WorldServer world, int x, int y, int z, boolean animal) {
        if (y < 1 || y >= world.getHeight() || !world.blockExists(x, y, z)) return false;
        Block feet = world.getBlock(x, y, z);
        if (feet.getMaterial() == Material.lava || feet.isNormalCube(world, x, y, z)) return false;

        Block ground = world.getBlock(x, y - 1, z);
        if (animal) return ground == Blocks.grass;
        // Neither mantle nor core has a registered counterpart in this host.
        if (ground == Blocks.bedrock || ground == Blocks.mycelium
            || ground == Blocks.red_mushroom_block
            || ground == Blocks.brown_mushroom_block) return false;
        return ground == Blocks.snow || ground == Blocks.snow_layer
            || ground == Blocks.waterlily
            || ground instanceof BlockSlab
            || ground instanceof BlockStairs
            || world.isSideSolid(x, y - 1, z, ForgeDirection.UP);
    }

    /**
     * WORLD-008. Compare integer foot and spawn coordinates without adding half a block. Eye Y is absolute.
     * Player selection, radius boundaries and the special 24-block query belong to the caller.
     */
    static boolean distanceAllows(WorldServer world, int x, int y, int z, int eyeY, boolean specialPlayerWithin24,
        boolean ghast, boolean blueMoonNight, IntPredicate playerWithin) {
        int height = world.getHeight();
        if (y < 1 || y >= height - 1 || eyeY < 0 || eyeY >= height || !world.blockExists(x, y, z)) return false;
        ChunkCoordinates spawn = world.getSpawnPoint();
        double dx = (double) x - spawn.posX;
        double dy = (double) y - spawn.posY;
        double dz = (double) z - spawn.posZ;
        if (!SpawnDistanceRules.passesWorldSpawnDistance(dx * dx + dy * dy + dz * dz)) return false;

        int dimension = world.provider.dimensionId;
        boolean reducedRangeDimension = dimension == 0 || dimension == -2;
        int foot = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z);
        int above = world.getSavedLightValue(EnumSkyBlock.Block, x, y + 1, z);
        int sky = world.getSavedLightValue(EnumSkyBlock.Sky, x, eyeY, z);
        if (!SpawnDistanceRules
            .passesPlayerDistance(reducedRangeDimension, specialPlayerWithin24, foot, above, ghast, playerWithin)) {
            return false;
        }
        return SpawnDistanceRules.passesBlueMoonLight(blueMoonNight, sky);
    }
}
