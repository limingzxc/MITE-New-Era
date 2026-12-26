package com.github.limingzxc.mitenewera.world.time;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** W-A05. Real writes in the disposable server only. No world tick or save hook. */
public final class DelayedBlockHostCheck implements HostRuleCheck {

    private static final int X = 9, Y = 196, Z = 9;

    @Override
    public String id() {
        return "F05-04-delayed-blocks";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            Boolean.getBoolean("mitenewera.runHostTests") && world.getWorldInfo()
                .getTerrainType() == WorldType.FLAT,
            "Disposable flat server only");
        require(world.getBlock(X, Y, Z) == Blocks.air, "Occupied test cell");
        DelayedBlockChanges<Block> pending = new DelayedBlockChanges<>(
            Blocks.water,
            Blocks.flowing_water,
            Blocks.lava,
            Blocks.flowing_lava);
        Cell cell = new Cell(world);
        try {
            require(world.setBlock(X, Y, Z, Blocks.stone, 0, 3), "Could not prepare stone");
            pending.schedule(X, Y, Z, Blocks.stone, Blocks.wool, 5, 1);
            pending.schedule(X, Y, Z, Blocks.wool, Blocks.glass, 0, 2);
            pending.step(cell, false);
            require(
                world.getBlock(X, Y, Z) == Blocks.wool && world.getBlockMetadata(X, Y, Z) == 5 && cell.writes == 1,
                "Wrong first tick");
            require(world.setBlock(X, Y, Z, Blocks.brick_block, 0, 3), "Could not substitute brick");
            pending.step(cell, false);
            require(
                world.getBlock(X, Y, Z) == Blocks.brick_block && cell.writes == 1
                    && !pending.isScheduledToBecome(X, Y, Z, Blocks.glass, -1),
                "Replaced a changed block");
            pending.schedule(X, Y, Z, Blocks.brick_block, Blocks.wool, 14, 8000);
            pending.schedule(X, Y, Z, Blocks.brick_block, Blocks.stone, 0, 9000);
            pending.step(cell, true);
            pending.step(cell, true);
            require(
                world.getBlock(X, Y, Z) == Blocks.wool && world.getBlockMetadata(X, Y, Z) == 14 && cell.writes == 2,
                "Flush did not recheck after the first write");
        } finally {
            world.setBlock(X, Y, Z, Blocks.air, 0, 3);
        }
        require(world.isAirBlock(X, Y, Z), "Test cell not restored");
    }

    private static final class Cell implements DelayedBlockChanges.Blocks<Block> {

        private final WorldServer world;
        private int writes;

        Cell(WorldServer world) {
            this.world = world;
        }

        @Override
        public Block read(int x, int y, int z) {
            require(x == X && y == Y && z == Z, "Read outside the fixture");
            return world.getBlock(x, y, z);
        }

        @Override
        public void write(int x, int y, int z, Block target, int metadata, int flags) {
            require(x == X && y == Y && z == Z && flags == 3, "Invalid block write");
            require(world.setBlock(x, y, z, target, metadata, flags), "World rejected a write");
            writes++;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
