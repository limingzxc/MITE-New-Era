package com.github.limingzxc.mitenewera.harvest;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

/** World-aware hardness overrides. Untargeted variants retain their registered Forge value. */
public final class LayeredHardness {

    // C04-03: shared project value for ordinary grass and both halves of double grass.
    static final float GRASS_HARDNESS = .03f;

    private LayeredHardness() {}

    public static boolean appliesTo(Block block) {
        return block == Blocks.snow_layer || block == Blocks.vine
            || block == Blocks.tallgrass
            || block == Blocks.double_plant;
    }

    // The upper half carries orientation, not the plant variant. Never infer grass from an unrelated support.
    private static int variant(Block block, World world, int x, int y, int z) {
        int metadata = world.getBlockMetadata(x, y, z);
        if (block != Blocks.double_plant || (metadata & 8) == 0) return metadata;
        return y > 0 && world.getBlock(x, y - 1, z) == block ? world.getBlockMetadata(x, y - 1, z) : -1;
    }

    private static boolean grass(Block block, int metadata) {
        return block == Blocks.tallgrass && metadata == 1 || block == Blocks.double_plant && metadata == 2;
    }

    public static boolean isGrassAt(World world, int x, int y, int z) {
        return world.blockExists(x, y, z) && isGrass(world.getBlock(x, y, z), world, x, y, z);
    }

    private static boolean isGrass(Block block, World world, int x, int y, int z) {
        return (block == Blocks.tallgrass || block == Blocks.double_plant)
            && grass(block, variant(block, world, x, y, z));
    }

    static boolean handlesHarvest(Block block, World world, int x, int y, int z) {
        if (block == Blocks.snow_layer || block == Blocks.vine) return true;
        return isGrass(block, world, x, y, z) && world.getBlock(x, y, z) == block;
    }

    public static float atPosition(Block block, World world, int x, int y, int z, float base) {
        return forMetadata(block, variant(block, world, x, y, z), base);
    }

    static float snow(float base, int metadata) {
        return base * ((metadata & 7) + 1);
    }

    static float vine(float base, int metadata) {
        return base * Math.max(1, Integer.bitCount(metadata & 15));
    }

    /** DIFF-W-115 uses snow depth; DIFF-W-116 counts vine support-side bits, with zero sides treated as one. */
    public static float forMetadata(Block block, int metadata, float registeredHardness) {
        if (block == Blocks.snow_layer) return snow(registeredHardness, metadata);
        if (block == Blocks.vine) return vine(registeredHardness, metadata);
        if (grass(block, metadata)) return GRASS_HARDNESS;
        return registeredHardness;
    }

    /** SURV-021 placement costs always use metadata zero, including when snow is being layered in place. */
    public static float atPlacementMetadataZero(Block block, World world, int x, int y, int z) {
        if (!appliesTo(block)) return block.getBlockHardness(world, x, y, z);
        // These vanilla blocks inherit Block.getBlockHardness, whose null-world query returns the registered base.
        float registeredHardness = block.getBlockHardness(null, 0, 0, 0);
        return forMetadata(block, 0, registeredHardness);
    }
}
