package com.github.limingzxc.mitenewera.world.farm;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockStem;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.world.time.WorldClock;
import com.github.limingzxc.mitenewera.world.weather.BiomeClimate;
import com.github.limingzxc.mitenewera.world.weather.WorldClimate;

/**
 * F02-08. One loaded plot on the dedicated server thread, anchored at the soil.
 * Invoked explicitly by the isolated fixture. No vanilla random tick is intercepted.
 */
final class FarmField implements FarmlandRules.Field, CropUpdateRules.Environment {

    private final WorldServer world;
    private final int x, y, z;
    private final BiomeClimate climate;

    FarmField(WorldServer world, int x, int y, int z) {
        if (world.isRemote || !MinecraftServer.getServer()
            .isDedicatedServer()) {
            throw new IllegalArgumentException("Dedicated server plot required");
        }
        if (y < 0 || y + 2 >= world.getHeight()
            || !world.checkChunksExist(x - 4, y, z - 4, x + 4, y + 2, z + 4)
            || world.getBlock(x, y, z) != Blocks.farmland) {
            throw new IllegalArgumentException("Expected loaded farmland with space for crop and light sampling");
        }
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        climate = WorldClimate.read(world, x, z);
    }

    FarmlandRules.Update updateSoil(Random random) {
        int before = farmlandMetadata(0, 0);
        FarmlandRules.Update result = FarmlandRules.update(before, this, temperature(), rainfall(), random);
        if (before != result.soilMetadata()) write(x, y, z, result.soilMetadata());
        return result;
    }

    /** Death and harvest require other content. Return their plans without making a partial world change. */
    CropUpdateRules.Result updateWheat(boolean parentHandled, Random random) {
        if (parentHandled) return CropUpdateRules.update(true, -1, this, random);
        int before = liveCropMetadata(0, 0, 0);
        int soil = farmlandMetadata(0, 0);
        CropUpdateRules.Result result = CropUpdateRules.update(false, before, this, random);
        switch (result.action) {
            case GROW:
                write(x, y + 1, z, result.cropMetadata);
                if (soil != result.soilMetadata) write(x, y, z, result.soilMetadata);
                break;
            case INFECT_CENTER:
            case INFECT_NEIGHBOR:
                write(x + result.dx, y + 1 + result.dy, z + result.dz, result.cropMetadata);
                break;
            default:
                break;
        }
        return result;
    }

    CropTreatmentRules.Status treatWheat(boolean eligibleDyePowder) {
        CropTreatmentRules.Result result = CropTreatmentRules.treat(liveCropMetadata(0, 0, 0), eligibleDyePowder);
        if (result.status == CropTreatmentRules.Status.TREATED) write(x, y + 1, z, result.cropMetadata);
        return result.status;
    }

    private void write(int targetX, int targetY, int targetZ, int metadata) {
        if (!world.setBlockMetadataWithNotify(targetX, targetY, targetZ, metadata, 2)) {
            throw new IllegalStateException("Farm metadata write failed");
        }
    }

    @Override
    public FarmlandRules.Block block(int dx, int dy, int dz) {
        Block block = world.getBlock(x + dx, y + dy, z + dz);
        if (block.getMaterial() == Material.water) return FarmlandRules.Block.WATER;
        if (block == Blocks.snow_layer) return FarmlandRules.Block.SNOW;
        if (block == Blocks.snow) return FarmlandRules.Block.SNOW_BLOCK;
        if (block == Blocks.ice) return FarmlandRules.Block.ICE;
        if (block == Blocks.air) return FarmlandRules.Block.AIR;
        if (block instanceof BlockCrops) return FarmlandRules.Block.CROP;
        if (block instanceof BlockStem) return FarmlandRules.Block.STEM;
        return FarmlandRules.Block.OTHER;
    }

    @Override
    public boolean rainReachesAbove() {
        return world.canLightningStrikeAt(x, y + 1, z);
    }

    @Override
    public int farmlandMetadata(int dx, int dz) {
        if (world.getBlock(x + dx, y, z + dz) != Blocks.farmland) return -1;
        return world.getBlockMetadata(x + dx, y, z + dz);
    }

    @Override
    public boolean sameCrop(int dx, int dz) {
        return world.getBlock(x + dx, y + 1, z + dz) == Blocks.wheat;
    }

    @Override
    public float temperature() {
        return climate.temperature;
    }

    @Override
    public float rainfall() {
        return climate.rainfall;
    }

    @Override
    public int blockLightAbove() {
        return world.getSavedLightValue(EnumSkyBlock.Block, x, y + 2, z);
    }

    @Override
    public boolean nearbyWater() {
        return FarmlandRules.nearbyWater(this);
    }

    @Override
    public boolean dedicatedServer() {
        return MinecraftServer.getServer()
            .isDedicatedServer();
    }

    @Override
    public boolean bloodMoonNight() {
        return WorldClock.read(world)
            .isBloodMoon(true);
    }

    @Override
    public boolean standardOpaqueAbove() {
        return world.getBlock(x, y + 2, z)
            .isOpaqueCube();
    }

    @Override
    public boolean outdoors() {
        throw new UnsupportedOperationException("Dedicated farm updates must skip the blood moon exposure branch");
    }

    @Override
    public int liveCropMetadata(int dx, int dy, int dz) {
        int cropY = y + 1 + dy;
        if (world.getBlock(x + dx, cropY, z + dz) != Blocks.wheat) return -1;
        return world.getBlockMetadata(x + dx, cropY, z + dz);
    }
}
