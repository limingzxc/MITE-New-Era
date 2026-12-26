package com.github.limingzxc.mitenewera.world.sleep;

import java.util.Collections;
import java.util.Random;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.world.sleep.SleepHostCheck.Probe;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** INT-08. One existing mob, a disposable walkway and a real two-block bed. No normal server hook. */
public final class SleepPathHostCheck implements HostRuleCheck {

    private static final int Y = 210, Z = 8, BED = 13, START = 2;

    @Override
    public String id() {
        return "F04-03-sleep-path";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            Boolean.getBoolean("mitenewera.runHostTests") && world.getWorldInfo()
                .getTerrainType() == WorldType.FLAT,
            "Disposable flat server only");
        for (int cx = (START - 24) >> 4; cx <= (START + 24) >> 4; cx++) {
            for (int cz = (Z - 24) >> 4; cz <= (Z + 24) >> 4; cz++) {
                world.getChunkFromChunkCoords(cx, cz);
            }
        }
        for (int x = START; x <= BED; x++) {
            for (int y = Y - 1; y <= Y + 2; y++) require(world.isAirBlock(x, y, Z), "Occupied walkway");
        }
        require(world.isAirBlock(BED, Y, Z - 1) && world.isAirBlock(BED, Y - 1, Z - 1), "Bed site occupied");
        EntityZombie mob = new EntityZombie(world);
        mob.setPosition(START + .5, Y, Z + .5);
        boolean added = false;
        try {
            for (int x = START; x <= BED; x++) {
                require(
                    world.setBlock(x, Y - 1, Z, x >= 4 && x <= 7 ? Blocks.stone_slab : Blocks.stone, 0, 2),
                    "Could not place walkway");
            }
            require(
                world.setBlock(BED, Y - 1, Z - 1, Blocks.stone, 0, 2) && world.setBlock(BED, Y, Z - 1, Blocks.bed, 0, 2)
                    && world.setBlock(BED, Y, Z, Blocks.bed, 8, 2),
                "Could not place bed");
            added = world.spawnEntityInWorld(mob);
            require(added && world.doChunksNearChunkExist(START, Y, Z, 24), "Loaded route required");
            require(
                !SleepingMobPath.approach(world, mob, BED, Y, Z - 1, 16)
                    && !SleepingMobPath.approach(world, mob, BED, Y, Z, 10),
                "Accepted foot or out-of-range mob");
            for (int y = Y; y <= Y + 2; y++) require(world.setBlock(8, y, Z, Blocks.stone, 0, 2), "Wall failed");
            PathEntity partial = world.getEntityPathToXYZ(mob, BED, Y, Z, 16, false, false, true, false);
            require(partial != null && partial.getFinalPathPoint().xCoord == 7, "Expected a real partial path");
            require(
                !SleepingMobPath.approach(world, mob, BED, Y, Z, 16) && mob.posX == START + .5,
                "A partial route through a wall woke a sleeper");
            for (int y = Y; y <= Y + 2; y++) require(world.setBlock(8, y, Z, Blocks.air, 0, 2), "Wall removal failed");
            verifyInterruption(world, mob);
        } finally {
            if (added) world.removePlayerEntityDangerously(mob);
            world.setBlock(BED, Y, Z, Blocks.air, 0, 2);
            world.setBlock(BED, Y, Z - 1, Blocks.air, 0, 2);
            world.setBlock(BED, Y - 1, Z - 1, Blocks.air, 0, 2);
            for (int y = Y; y <= Y + 2; y++) world.setBlock(8, y, Z, Blocks.air, 0, 2);
            for (int x = START; x <= BED; x++) world.setBlock(x, Y - 1, Z, Blocks.air, 0, 2);
        }
    }

    private static void verifyInterruption(WorldServer world, EntityZombie mob) {
        Probe sleeper = new Probe(world);
        sleeper.setPosition(BED + .5, Y + .5625, Z + .5);
        long[] age = { 15000 };
        Random rolls = new Random(0) {

            private int attempts;

            @Override
            public int nextInt(int bound) {
                require(bound == 1000, "Wrong raid roll");
                return ++attempts == 17 ? 0 : 1;
            }
        };
        SleepAdvance.Raid raid = new SleepAdvance.Raid() {

            @Override
            public boolean tryExisting() {
                return SleepingMobPath.approach(world, mob, BED, Y, Z, 16);
            }

            @Override
            public boolean trySpawn() {
                throw new AssertionError("Expected the existing mob to reach the bed");
            }
        };
        SleepAdvance.Result result = SleepAdvance.untilSunrise(
            new WorldClockSnapshot(age[0], 0, 0),
            false,
            true,
            Collections.singletonList(sleeper),
            rolls,
            raid,
            value -> age[0] = value);
        require(
            result.getStop() == SleepAdvance.Stop.RAID && result.getTicks() == 17 && age[0] == 15017,
            "Must commit through the reachable encounter only");
        require(
            sleeper.rest()
                .getPhase() == BedRest.Phase.WAKING_UP && sleeper.protein() == 159983,
            "Interrupted sleep must wake and stop the food pass");
        require(
            mob.posX >= 4.5 && mob.posX <= 7.5 && mob.posY == Y - .5 && mob.posZ == Z + .5,
            "Expected landing on the lower slab, got " + mob.posX + ", " + mob.posY + ", " + mob.posZ);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
