package com.github.limingzxc.mitenewera.world.gen;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.github.limingzxc.mitenewera.trial.CopperOre;

/** Forge populates a 16x16 square offset by eight, with a 2x2 neighborhood already present. */
final class OverworldField implements VeinGenerator.Field {

    private final World world;
    private final int centerX;
    private final int centerZ;

    OverworldField(World world, int baseX, int baseZ) {
        this.world = world;
        centerX = baseX + 8;
        centerZ = baseZ + 8;
    }

    @Override
    public boolean isStone(int x, int y, int z) {
        // Never pull in a further chunk on a long growth path, even if a player has it loaded.
        if (x < -8 || x >= 24 || z < -8 || z >= 24 || y < 0 || y >= 256) return false;
        int wx = centerX + x;
        int wz = centerZ + z;
        return world.blockExists(wx, y, wz) && world.getBlock(wx, y, wz) == Blocks.stone;
    }

    @Override
    public void place(int x, int y, int z, VeinType type) {
        int wx = centerX + x;
        int wz = centerZ + z;
        Block block = material(type);
        if (type == VeinType.DIRT && world.canBlockSeeTheSky(wx, y + 1, wz)) {
            BiomeGenBase biome = world.getBiomeGenForCoords(wx, wz);
            block = biome == BiomeGenBase.desert || biome == BiomeGenBase.desertHills ? Blocks.sand : Blocks.grass;
        }
        world.setBlock(wx, y, wz, block, 0, 2);
    }

    static Block material(VeinType type) {
        switch (type) {
            case DIRT:
                return Blocks.dirt;
            case GRAVEL:
                return Blocks.gravel;
            case COAL:
                return Blocks.coal_ore;
            case COPPER:
                return CopperOre.BLOCK;
            case SILVER:
                return MiteWorldType.SILVER;
            case GOLD:
                return Blocks.gold_ore;
            case IRON:
                return Blocks.iron_ore;
            case MITHRIL:
                return MiteWorldType.MITHRIL;
            case SILVERFISH:
                return Blocks.monster_egg;
            case REDSTONE:
                return Blocks.redstone_ore;
            case DIAMOND:
                return Blocks.diamond_ore;
            case LAPIS:
                return Blocks.lapis_ore;
            default:
                throw new AssertionError(type);
        }
    }
}
