package com.github.limingzxc.mitenewera.world.gen;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.Random;

import org.junit.Test;

public class VeinGeneratorTest {

    @Test
    public void world014BudgetsAreIndependentOfSizesAndDepthBonuses() {
        assertEquals(12, VeinType.values().length);
        check(VeinType.DIRT, 200, 32, 32, 128, false);
        check(VeinType.GRAVEL, 200, 32, 24, 128, false);
        check(VeinType.COAL, 50, 16, 16, 96, false);
        check(VeinType.COPPER, 40, 6, 0, 128, true);
        check(VeinType.SILVER, 10, 6, 0, 96, true);
        check(VeinType.GOLD, 20, 4, 0, 48, true);
        check(VeinType.IRON, 60, 6, 0, 64, true);
        check(VeinType.MITHRIL, 10, 3, 0, 32, true);
        check(VeinType.SILVERFISH, 5, 3, 0, 24, true);
        check(VeinType.REDSTONE, 10, 5, 0, 24, false);
        check(VeinType.DIAMOND, 5, 3, 0, 32, false);
        check(VeinType.LAPIS, 5, 3, 8, 40, false);
    }

    private static void check(VeinType type, int attempts, int baseSize, int low, int high, boolean depthBonus) {
        assertEquals(attempts, type.attempts);
        assertEquals(baseSize, type.baseSize);
        assertEquals(low, type.minY);
        assertEquals(high, type.maxY);
        assertEquals(depthBonus, type.depthBonus);
    }

    @Test
    public void world015RejectsTiesAndWrongTailAndIncludesBothEnds() {
        float upper = Math.nextDown(1F);
        for (VeinType type : new VeinType[] { VeinType.DIRT, VeinType.GRAVEL, VeinType.COAL }) {
            height(type, type.minY, new Draws(0.2F, 0.8F, 0.5F, 0.5F, 0.001F, 0F));
            height(type, type.maxY, new Draws(upper, 0F));
        }
        height(VeinType.GOLD, 9, new Draws(0.8F, 0.2F, 0.5F, 0.5F, 0.2F, 0.8F));
        height(VeinType.DIAMOND, 32, new Draws(0.99F, upper));
        height(VeinType.SILVERFISH, 0, new Draws(0F, upper));
    }

    @Test
    public void world015CopperMixesTwoBranchesAndLapisAveragesTwoDraws() {
        height(VeinType.COPPER, 51, new Draws(2, 0, 0F));
        height(VeinType.COPPER, 128, new Draws(2, 0, Math.nextDown(1F)));
        height(VeinType.COPPER, 0, new Draws(2, 1, 0.9F, 0.1F, 0F, 0.8F));
        height(VeinType.LAPIS, 8, new Draws(0F, 0F));
        height(VeinType.LAPIS, 24, new Draws(0.25F, 0.75F));
        height(VeinType.LAPIS, 40, new Draws(0.99F, 0.98F));
    }

    private static void height(VeinType type, int expected, Draws draws) {
        assertEquals(expected, type.originY(draws));
        draws.done();
    }

    @Test
    public void world017CapsScaleBeforeDepthAndBlocksAfterDepth() {
        size(VeinType.COPPER, 64, 6, new Draws(2, 1));
        size(VeinType.COPPER, 0, 9, new Draws(2, 1));
        size(VeinType.COPPER, 128, 3, new Draws(2, 1, 2, 1));
        size(VeinType.REDSTONE, 0, 5, new Draws(2, 1));
        size(VeinType.MITHRIL, 0, 18, largeScale());
        size(VeinType.IRON, 0, 32, largeScale());
    }

    private static Draws largeScale() {
        Draws draws = new Draws();
        for (int i = 0; i < 6; i++) draws.add(2, 0, 0.99F);
        draws.add(2, 1);
        return draws;
    }

    @Test
    public void world017SmallVeinsCanCancelDoubleOrRoundUpToThree() {
        size(VeinType.DIAMOND, 12, 0, new Draws(2, 1, 2, 0, 2, 1));
        size(VeinType.DIAMOND, 12, 6, new Draws(2, 1, 2, 0, 2, 0));
        size(VeinType.DIAMOND, 12, 3, new Draws(2, 1, 2, 1));
        for (int roll = 0; roll < 3; roll++) {
            size(VeinType.MITHRIL, 32, roll == 0 ? 3 : 0, new Draws(2, 1, 2, 1, 3, roll));
            size(VeinType.GOLD, 48, roll < 2 ? 3 : 0, new Draws(2, 1, 2, 1, 3, roll));
        }
        size(VeinType.MITHRIL, 32, 0, new Draws(2, 0, 0F, 2, 0, 0F, 2, 1, 2, 1));
    }

    private static void size(VeinType type, int y, int expected, Draws draws) {
        assertEquals(expected, type.targetSize(draws, y));
        draws.done();
    }

    @Test
    public void world014EveryMissSkipsCoordinatesAndMissingStoneSkipsAllSizeDraws() {
        Draws draws = new Draws();
        draws.misses(614);
        draws.add(10, 0, 16, 0, 16, 15, 0F, 0F);
        Field field = new Field();
        field.blocks.put("0,8,15", VeinType.COPPER);
        VeinGenerator.generate(draws, field);
        draws.done();
        assertEquals(1, field.queries);
        assertEquals(1, field.blocks.size());
        assertEquals(VeinType.COPPER, field.blocks.get("0,8,15"));
    }

    @Test
    public void world017IsolatedGravelOriginStopsAfterSixteenFailedNeighbours() {
        Draws draws = new Draws();
        draws.misses(200);
        draws.add(10, 0, 16, 15, 16, 0, 0.001F, 0F, 2, 1);
        for (int i = 0; i < 16; i++) draws.add(3, i % 3, 2, i % 2);
        draws.misses(414);
        Field field = new Field() {

            @Override
            public boolean isStone(int x, int y, int z) {
                return super.isStone(x, y, z) && x == 15 && y == 24 && z == 0;
            }
        };
        VeinGenerator.generate(draws, field);
        draws.done();
        assertEquals(17, field.queries);
        assertEquals(1, field.blocks.size());
        assertEquals(VeinType.GRAVEL, field.blocks.get("15,24,0"));
    }

    @Test
    public void world017SixConnectedBranchesShareBudgetAcrossChunkAndHeightEdges() {
        Draws draws = new Draws();
        draws.misses(614);
        draws.add(10, 0, 16, 15, 16, 0, 0F, 0F, 2, 1, 2, 1);
        draws.add(3, 0, 2, 1);
        for (int i = 0; i < 16; i++) draws.add(3, 0, 2, 0);
        draws.add(3, 1, 2, 0);
        Field field = new Field();
        VeinGenerator.generate(draws, field);
        draws.done();
        assertEquals(3, field.blocks.size());
        assertEquals(VeinType.LAPIS, field.blocks.get("15,8,0"));
        assertEquals(VeinType.LAPIS, field.blocks.get("16,8,0"));
        assertEquals(VeinType.LAPIS, field.blocks.get("15,7,0"));
    }

    @Test
    public void repeatedSourceSeedReproducesEveryWriteAndAllTwelveResourcesOccur() {
        EnumSet<VeinType> generated = EnumSet.noneOf(VeinType.class);
        for (long seed = 0; seed < 32; seed++) {
            Field first = new Field();
            Field second = new Field();
            VeinGenerator.generate(new Random(seed), first);
            VeinGenerator.generate(new Random(seed), second);
            assertEquals(first.blocks, second.blocks);
            generated.addAll(first.blocks.values());
        }
        assertEquals(12, generated.size());
    }

    private static class Field implements VeinGenerator.Field {

        final Map<String, VeinType> blocks = new HashMap<>();
        int queries;

        @Override
        public boolean isStone(int x, int y, int z) {
            queries++;
            assertTrue(y >= 0 && y < 256);
            return !blocks.containsKey(x + "," + y + "," + z);
        }

        @Override
        public void place(int x, int y, int z, VeinType type) {
            assertNull(blocks.put(x + "," + y + "," + z, type));
        }
    }

    private static final class Draws extends Random {

        private final Queue<Number> script = new ArrayDeque<>();

        Draws(Number... entries) {
            add(entries);
        }

        void add(Number... entries) {
            for (Number entry : entries) script.add(entry);
        }

        void misses(int count) {
            for (int i = 0; i < count; i++) add(10, i % 9 + 1);
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(bound, script.remove());
            return (Integer) script.remove();
        }

        @Override
        public float nextFloat() {
            return (Float) script.remove();
        }

        @Override
        protected int next(int bits) {
            throw new AssertionError("Unexpected draw");
        }

        void done() {
            assertTrue(script.isEmpty());
        }
    }
}
