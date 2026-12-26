package com.github.limingzxc.mitenewera.world.gen;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

/** G04-03 checks use isolated chunk buffers and the actual Forge block singletons. */
final class CavernHostCheck {

    private CavernHostCheck() {}

    static void verify() {
        CavernShape shape = CavernShape.create(2375913967323326907L, true, true);
        Block[] blocks = new Block[16 * 16 * 256];
        Arrays.fill(blocks, Blocks.dirt);
        CavernGenerator.apply(shape, 0, 1, blocks);
        int floor = (8 * 16 + 14) * 256 + 23;
        check(blocks[floor] == Blocks.mycelium && blocks[floor - 1] == Blocks.stone, "Mycelium floor");
        check(blocks[floor + 1] == null && blocks[floor + 2] == null, "Headroom");
        check(blocks[0] == Blocks.dirt && blocks[floor - 16] == Blocks.dirt, "Low terrain");
        verifyRoof(blocks, shape, Blocks.gravel, Blocks.water, Blocks.clay);
        verifyRoof(blocks, shape, Blocks.sand, Blocks.flowing_water, Blocks.sandstone);
        verifyRoof(blocks, shape, Blocks.gravel, Blocks.dirt, Blocks.stone);
        verifyRoof(blocks, shape, Blocks.dirt, Blocks.water, Blocks.dirt);

        CavernShape plain = CavernShape.create(1L, false, false);
        int openEdges = 0;
        for (int slice = 15; slice >= 0; slice--) {
            Arrays.fill(blocks, Blocks.stone);
            int sx = slice / 4;
            int sz = slice % 4;
            CavernGenerator.apply(plain, sx, sz, blocks);
            for (int column = 0; column < 256; column++) {
                int x = sx * 16 + column / 16;
                int z = sz * 16 + column % 16;
                for (int y = 0; y < 48; y++) {
                    boolean air = plain.air(x, y, z);
                    check(blocks[column * 256 + y + 8] == (air ? null : Blocks.stone), "Slice mapping");
                    if (air && x % 16 == 0 && x > 0 && plain.air(x - 1, y, z)) openEdges++;
                }
            }
        }
        check(openEdges > 0, "No open seam");
    }

    private static void verifyRoof(Block[] blocks, CavernShape shape, Block roof, Block over, Block expected) {
        int y = CavernShape.HEIGHT - 1;
        while (!shape.air(8, y, 30)) y--;
        int index = (8 * 16 + 14) * 256 + 8 + y + 1;
        Arrays.fill(blocks, Blocks.stone);
        blocks[index] = roof;
        blocks[index + 1] = over;
        CavernGenerator.apply(shape, 0, 1, blocks);
        check(blocks[index] == expected && blocks[index + 1] == over, "Ceiling stabilization");
    }

    private static void check(boolean valid, String reason) {
        if (!valid) throw new AssertionError(reason);
    }
}
