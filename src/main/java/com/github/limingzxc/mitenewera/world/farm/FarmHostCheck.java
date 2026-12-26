package com.github.limingzxc.mitenewera.world.farm;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.world.farm.CropTreatmentRules.Status;
import com.github.limingzxc.mitenewera.world.farm.CropUpdateRules.Action;

/** F02-08. A single synchronous update at a time, only on the disposable flat test server. */
public final class FarmHostCheck implements HostRuleCheck {

    private static final int X = 8, Y = 239, Z = 8;

    @Override
    public String id() {
        return "F02-08-farm-update";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        WorldServer world = (WorldServer) context.getWorld();
        require(Boolean.getBoolean("mitenewera.runHostTests"), "Disposable server required");
        for (int dx = -4; dx <= 5; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = 0; dy <= 2; dy++) {
                    require(world.getBlock(X + dx, Y + dy, Z + dz) == Blocks.air, "Farm fixture requires empty space");
                }
            }
        }
        int initialLight = world.getSavedLightValue(EnumSkyBlock.Block, X, Y + 2, Z);
        try {
            requireInvalidSoil(world);
            place(world, 0, 0, 0, Blocks.farmland, 9);
            FarmField field = new FarmField(world, X, Y, Z);
            require(field.temperature() == .8f && field.rainfall() == .4f, "Expected flat plains biome");
            checkSoil(world, field);
            checkGrowth(world, field);
            checkDisease(world, field);
            checkDrought(world, field);
        } finally {
            clear(world, 5, 1, 0);
            clear(world, 4, 1, -4);
            clear(world, 1, 0, -1);
            clear(world, 1, 1, 0);
            clear(world, 0, 1, 0);
            clear(world, 1, 0, 0);
            clear(world, 0, 0, 0);
            world.setLightValue(EnumSkyBlock.Block, X, Y + 2, Z, initialLight);
        }
    }

    private static void requireInvalidSoil(WorldServer world) {
        try {
            new FarmField(world, X, Y, Z);
            throw new AssertionError("Air accepted as soil");
        } catch (IllegalArgumentException expected) {
            require(world.getBlock(X, Y, Z) == Blocks.air, "Invalid soil replaced");
        }
    }

    private static void checkSoil(WorldServer world, FarmField field) {
        place(world, 5, 1, 0, Blocks.water, 0);
        require(!field.nearbyWater(), "Water beyond radius four");
        clear(world, 5, 1, 0);
        place(world, 4, 1, -4, Blocks.flowing_water, 0);
        field.updateSoil(new Script());
        require(field.farmlandMetadata(0, 0) == 15, "Water did not preserve fertilizer");
        clear(world, 4, 1, -4);
        require(!field.rainReachesAbove(), "Expected dry sky");
        field.updateSoil(new Script(.64f));
        require(field.farmlandMetadata(0, 0) == 14, "Drying consumed fertilizer");
        place(world, 1, 0, -1, Blocks.ice, 0);
        field.updateSoil(new Script());
        require(field.farmlandMetadata(0, 0) == 15, "Ice did not supply moisture");
        clear(world, 1, 0, -1);
    }

    private static void checkGrowth(WorldServer world, FarmField field) {
        step(field, true, new Script(), Action.PARENT_HANDLED);
        place(world, 0, 1, 0, Blocks.wheat, 5);
        world.setLightValue(EnumSkyBlock.Block, X, Y + 2, Z, 14);
        require(field.blockLightAbove() == 14, "Block light sample included skylight");
        step(field, false, new Script(.9f), Action.UNCHANGED);
        expect(field, 5, 15);
        world.setLightValue(EnumSkyBlock.Block, X, Y + 2, Z, 15);
        step(field, false, new Script(.9f, 34, 33), Action.UNCHANGED);
        expect(field, 5, 15);
        step(field, false, new Script(.9f, 34, 0, 256, 0), Action.GROW);
        expect(field, 6, 7);
    }

    private static void checkDisease(WorldServer world, FarmField field) throws Exception {
        soil(world, 15);
        step(field, false, new Script(0f), Action.INFECT_CENTER);
        expect(field, 14, 15);
        FarmChunkRoundTrip.verify(world, X, Y, Z);
        expect(field, 14, 15);
        place(world, 1, 0, 0, Blocks.farmland, 7);
        place(world, 1, 1, 0, Blocks.wheat, 2);
        step(field, false, new Script(null, 64, 1, 2, 1, 3, 2, 3, 1, 3, 1), Action.INFECT_NEIGHBOR);
        require(field.liveCropMetadata(1, 0, 0) == 10, "Neighbor infection lost growth");
        expect(field, 14, 15);
        require(field.treatWheat(false) == Status.UNSUPPORTED_TREATMENT, "Unqualified item treated wheat");
        expect(field, 14, 15);
        require(field.treatWheat(true) == Status.TREATED, "Qualified treatment rejected");
        require(field.treatWheat(true) == Status.NOT_DISEASED, "Treatment committed twice");
        expect(field, 6, 15);
        require(field.liveCropMetadata(1, 0, 0) == 10, "Treatment changed neighbor");
        clear(world, 1, 1, 0);
        clear(world, 1, 0, 0);
    }

    private static void checkDrought(WorldServer world, FarmField field) {
        soil(world, 8);
        step(field, false, new Script(.05f), Action.UNCHANGED);
        step(field, false, new Script(.049f), Action.DROUGHT_DEATH);
        expect(field, 6, 8);
        place(world, 4, 1, -4, Blocks.water, 0);
        step(field, false, new Script(0f), Action.INFECT_CENTER);
        expect(field, 14, 8);
        require(world.setBlockMetadataWithNotify(X, Y + 1, Z, 15, 2), "Mature disease setup");
        CropUpdateRules.Result death = step(field, false, new Script(null, 64, 0), Action.DISEASE_DEATH);
        require(death.cropMetadata == 6, "Dead mature wheat must lose one growth stage");
        expect(field, 15, 8);
        clear(world, 4, 1, -4);
        CropUpdateRules.Result harvest = step(field, false, new Script(.049f), Action.DROUGHT_HARVEST_AND_REMOVE);
        require(harvest.cropMetadata == 15, "Drought harvest lost disease bit");
        expect(field, 15, 8);
    }

    private static CropUpdateRules.Result step(FarmField field, boolean parent, Script script, Action expected) {
        CropUpdateRules.Result result = field.updateWheat(parent, script);
        require(result.action == expected, "Expected " + expected + ", received " + result.action);
        require(script.done(), "Update skipped a required draw for " + expected);
        return result;
    }

    private static void expect(FarmField field, int crop, int soil) {
        require(field.liveCropMetadata(0, 0, 0) == crop, "Unexpected wheat state, expected " + crop);
        require(field.farmlandMetadata(0, 0) == soil, "Unexpected soil state, expected " + soil);
    }

    private static void soil(WorldServer world, int metadata) {
        require(world.setBlockMetadataWithNotify(X, Y, Z, metadata, 2), "Soil setup failed");
    }

    private static void place(WorldServer world, int dx, int dy, int dz, Block block, int metadata) {
        require(world.setBlock(X + dx, Y + dy, Z + dz, block, metadata, 2), "Farm setup failed");
    }

    private static void clear(WorldServer world, int dx, int dy, int dz) {
        world.setBlock(X + dx, Y + dy, Z + dz, Blocks.air, 0, 2);
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    private static final class Script extends Random {

        private static final long serialVersionUID = 1L;
        private Float first;
        private final int[] draws;
        private int index;

        Script() {
            this(null);
        }

        Script(Float first, int... draws) {
            this.first = first;
            this.draws = draws;
        }

        @Override
        public float nextFloat() {
            require(first != null, "Unexpected float draw");
            float result = first;
            first = null;
            return result;
        }

        @Override
        public int nextInt(int bound) {
            require(first == null && index + 1 < draws.length && bound == draws[index], "Unexpected bound " + bound);
            index += 2;
            return draws[index - 1];
        }

        boolean done() {
            return first == null && index == draws.length;
        }
    }
}
