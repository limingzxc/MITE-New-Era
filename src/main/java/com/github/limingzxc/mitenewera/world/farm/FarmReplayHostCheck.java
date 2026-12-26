package com.github.limingzxc.mitenewera.world.farm;

import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpReplay;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.Forwarding;
import com.github.limingzxc.mitenewera.world.time.ChunkCatchUpRules.World;

/** W-A06 and W-A11. One loaded section in a disposable world. History and sample positions are test inputs. */
public final class FarmReplayHostCheck implements HostRuleCheck {

    private static final int X = 8, Y = 215, Z = 8;

    @Override
    public String id() {
        return "F05-07-farm-replay";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            Boolean.getBoolean("mitenewera.runHostTests") && world.provider.dimensionId == 0
                && world.getWorldInfo()
                    .getTerrainType() == WorldType.FLAT,
            "Test world only");
        require(
            world.getBlock(X, Y, Z) == Blocks.air && world.getBlock(X + 4, Y + 1, Z) == Blocks.air,
            "Occupied plot");
        Environment initial = new Environment(world);
        long day = world.getWorldTime();
        try {
            require(world.setBlock(X, Y, Z, Blocks.farmland, 9, 2), "Missing test soil");
            require(world.setBlock(X + 4, Y + 1, Z, Blocks.water, 0, 2), "Missing water at radius four");
            world.getWorldInfo()
                .incrementTotalWorldTime(10100);
            world.prevRainingStrength = .1f;
            world.rainingStrength = .2f;
            world.prevThunderingStrength = .3f;
            world.thunderingStrength = .4f;
            world.skylightSubtracted = 3;
            Environment baseline = new Environment(world);
            Plot sync = new Plot(world, false);
            run(sync, World.DEDICATED_OVERWORLD, 3);
            require(
                sync.commits == 1 && sync.lastAge == 10100
                    && !sync.save
                    && sync.draws == 0
                    && sync.slices == 0
                    && world.getBlockMetadata(X, Y, Z) == 9,
                "Dedicated overworld unexpectedly replayed");
            baseline.check();

            // Exercise the single-player plan explicitly. No server mode is switched.
            Plot selected = new Plot(world, false);
            run(selected, World.SINGLE_PLAYER_OVERWORLD, 3);
            require(
                selected.commits == 1 && selected.lastAge == 4100
                    && selected.save
                    && selected.slices == 1
                    && selected.draws == 12000
                    && selected.soilHits == 1
                    && selected.weatherHits == 250,
                "Incorrect replay budget");
            require(world.getBlockMetadata(X, Y, Z) == 15, "Fertilizer or moisture lost");
            baseline.check();

            Plot interrupted = new Plot(world, true);
            try {
                run(interrupted, World.SINGLE_PLAYER_OVERWORLD, 2);
                throw new AssertionError("Expected injected failure in second slice");
            } catch (InterruptedSample expected) {
                require(
                    !interrupted.forwarding && interrupted.commits == 0
                        && interrupted.draws == 12001
                        && interrupted.slices == 2,
                    "Failed replay advanced the marker or left forwarding enabled");
            }
            baseline.check();
            require(world.getWorldTime() == day, "Daylight changed");
        } finally {
            initial.close();
            world.setBlock(X + 4, Y + 1, Z, Blocks.air, 0, 2);
            world.setBlock(X, Y, Z, Blocks.air, 0, 2);
        }
        initial.check();
        require(world.isAirBlock(X, Y, Z) && world.isAirBlock(X + 4, Y + 1, Z), "Test blocks remain");
    }

    private static void run(Plot plot, World mode, int distanceSquared) {
        ChunkCatchUpReplay.run(
            ChunkCatchUpRules.plan(mode, Forwarding.ENABLED, 100, plot.world.getTotalWorldTime(), distanceSquared),
            new Random(0) {

                private static final long serialVersionUID = 1L;
                private int tick;

                @Override
                public int nextInt(int bound) {
                    require(bound == 16, "Unexpected weather roll");
                    return tick++ & 15;
                }
            },
            plot);
    }

    private static final class InterruptedSample extends RuntimeException {

        private static final long serialVersionUID = 1L;
    }

    private static final class Plot implements ChunkCatchUpReplay.Chunk {

        private final WorldServer world;
        private final boolean interrupt;
        private final ExtendedBlockStorage section;
        private boolean forwarding, save;
        private int draws, soilHits, weatherHits, slices, commits;
        private long lastAge;

        Plot(WorldServer world, boolean interrupt) {
            this.world = world;
            this.interrupt = interrupt;
            this.section = world.getChunkFromBlockCoords(X, Z)
                .getBlockStorageArray()[Y >> 4];
            require(section != null && section.getNeedsRandomTick(), "Missing random-tick section");
        }

        @Override
        public boolean isFastForwarding() {
            return forwarding;
        }

        @Override
        public void setFastForwarding(boolean active) {
            forwarding = active;
        }

        @Override
        public Environment saveEnvironment() {
            return new Environment(world);
        }

        @Override
        public void useHistory(long age) {
            require(forwarding && age == 100L + slices * 4000L, "Wrong slice age");
            slices++;
            world.getWorldInfo()
                .incrementTotalWorldTime(age);
            world.prevRainingStrength = .5f;
            world.rainingStrength = .6f;
            world.prevThunderingStrength = .7f;
            world.thunderingStrength = .8f;
            world.skylightSubtracted = 9;
        }

        @Override
        public void tryIceSnowOrRain() {
            weatherHits++;
        }

        @Override
        public int sectionCount() {
            return 1;
        }

        @Override
        public boolean needsRandomTicks(int index) {
            return index == 0 && section.getNeedsRandomTick();
        }

        @Override
        public void sampleBlock(int index) {
            require(
                index == 0 && forwarding && world.getTotalWorldTime() == (draws < 12000 ? 100L : 4100L),
                "Wrong sample context");
            draws++;
            if (interrupt && draws == 12001) throw new InterruptedSample();
            // The first draw hits the plot. Every other scripted draw lands on air.
            int x = draws == 1 ? X : X - 1;
            if (world.getBlock(x, Y, Z) == Blocks.air) return;
            require(x == X && world.getBlock(x, Y, Z) == Blocks.farmland, "Unexpected sample");
            new FarmField(world, x, Y, Z).updateSoil(new Random(0));
            soilHits++;
        }

        @Override
        public void commit(long age, boolean mark) {
            require(!forwarding && world.getTotalWorldTime() == 10100, "Commit before restoration");
            commits++;
            lastAge = age;
            save = mark;
        }
    }

    private static final class Environment implements ChunkCatchUpReplay.SavedEnvironment {

        private final WorldServer world;
        private final long age;
        private final int sky;
        private final float prevRain, rain, prevThunder, thunder;

        Environment(WorldServer world) {
            this.world = world;
            age = world.getTotalWorldTime();
            sky = world.skylightSubtracted;
            prevRain = world.prevRainingStrength;
            rain = world.rainingStrength;
            prevThunder = world.prevThunderingStrength;
            thunder = world.thunderingStrength;
        }

        @Override
        public void close() {
            world.getWorldInfo()
                .incrementTotalWorldTime(age);
            world.skylightSubtracted = sky;
            world.prevRainingStrength = prevRain;
            world.rainingStrength = rain;
            world.prevThunderingStrength = prevThunder;
            world.thunderingStrength = thunder;
        }

        void check() {
            require(
                world.getTotalWorldTime() == age && world.skylightSubtracted == sky
                    && world.prevRainingStrength == prevRain
                    && world.rainingStrength == rain
                    && world.prevThunderingStrength == prevThunder
                    && world.thunderingStrength == thunder,
                "Leaked historical state");
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
