package com.github.limingzxc.mitenewera.world.spawn;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.world.spawn.SpawnBudgetRules.Layer;
import com.github.limingzxc.mitenewera.world.spawn.SpawnDepthRules.Candidate;
import com.github.limingzxc.mitenewera.world.weather.WorldClimate;
import com.mojang.authlib.GameProfile;

/** Disposable flat test world only. The sampling code never drives the vanilla spawner. */
public final class SpawnHostCheck implements HostRuleCheck {

    private static final int X = 8, Y = 220, Z = 8;

    @Override
    public String id() {
        return "F03-04-spawn-sampling";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            Boolean.getBoolean("mitenewera.runHostTests") && world.getWorldInfo()
                .getTerrainType() == WorldType.FLAT,
            "Disposable host world required");
        checkSite(world);
        checkPopulation(world);
    }

    private static void checkPopulation(WorldServer world) {
        FakePlayer player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "MNEObserver"));
        player.setPosition(X, 160, Z);
        List<EntityZombie> added = new ArrayList<>();
        SpawnPopulation before = new SpawnPopulation(world);
        require(before.count(Layer.DEEP) == 0 && before.count(Layer.SHALLOW) == 0, "Expected no hostiles");
        require(!before.include(player, true, false, 0) && before.eligibleChunks() == 0, "Ghost contributed chunks");
        try {
            populate(world, added, 59.99, 111);
            populate(world, added, 60, 55);
            SpawnPopulation below = sample(world, player);
            require(below.count(Layer.DEEP) == 111 && below.count(Layer.SHALLOW) == 55, "Bad layer boundary");
            require(below.hasRoom(Layer.DEEP) && below.hasRoom(Layer.SHALLOW), "Early capacity cutoff");
            populate(world, added, 60, 1);
            SpawnPopulation shallowFull = sample(world, player);
            require(shallowFull.hasRoom(Layer.DEEP) && !shallowFull.hasRoom(Layer.SHALLOW), "Shared cap");
            populate(world, added, 59, 1);
            SpawnPopulation full = sample(world, player);
            require(!full.hasRoom(Layer.DEEP) && !full.hasRoom(Layer.SHALLOW), "Capacity equality accepted");
            populate(world, added, 160, 8);
            sample(world, player);
            populate(world, added, 160, 1);
            SpawnPopulation crowded = new SpawnPopulation(world);
            require(!crowded.include(player, false, false, 0) && crowded.eligibleChunks() == 0, "Local density");
        } finally {
            for (EntityZombie mob : added) world.removePlayerEntityDangerously(mob);
        }
        SpawnPopulation after = new SpawnPopulation(world);
        require(after.count(Layer.DEEP) == 0 && after.count(Layer.SHALLOW) == 0, "Fixture left live mobs");
    }

    private static void populate(WorldServer world, List<EntityZombie> added, double y, int count) {
        for (int i = 0; i < count; i++) {
            EntityZombie mob = new EntityZombie(world);
            mob.setPosition(X, y, Z);
            require(world.spawnEntityInWorld(mob), "Failed to add test mob");
            added.add(mob);
        }
    }

    private static SpawnPopulation sample(WorldServer world, FakePlayer player) {
        SpawnPopulation result = new SpawnPopulation(world);
        require(result.include(player, false, false, 0), "Player unexpectedly excluded");
        require(result.eligibleChunks() == 289 && result.candidates() == 225, "Window size");
        return result;
    }

    private static void checkSite(WorldServer world) {
        for (int y = Y - 1; y <= Y + 1; y++) require(world.getBlock(X, y, Z) == Blocks.air, "Site occupied");
        int previous = world.getSavedLightValue(EnumSkyBlock.Block, X, Y + 1, Z);
        try {
            ground(world, Blocks.stone, true, false);
            require(distance(world, false), "Dark site 12 blocks from player rejected");
            require(!distance(world, true), "Blue moon with sky light at eye accepted");
            world.setLightValue(EnumSkyBlock.Block, X, Y + 1, Z, 1);
            require(!distance(world, false), "Lit site used 8-block exclusion");
            ground(world, Blocks.mycelium, false, false);
            ground(world, Blocks.bedrock, false, false);
            ground(world, Blocks.red_mushroom_block, false, false);
            ground(world, Blocks.brown_mushroom_block, false, false);
            ground(world, Blocks.stone_slab, true, false);
            ground(world, Blocks.stone_stairs, true, false);
            ground(world, Blocks.snow_layer, true, false);
            ground(world, Blocks.dirt, true, false);
            ground(world, Blocks.grass, true, true);
            require(world.setBlock(X, Y, Z, Blocks.stone, 0, 2), "Failed to obstruct feet");
            require(!SpawnSite.groundAllows(world, X, Y, Z, false), "Solid feet accepted");
            require(!SpawnSite.groundAllows(world, X, 0, Z, false), "Bottom of world accepted");
            require(!SpawnSite.groundAllows(world, 160000, Y, 160000, false), "Unloaded ground accepted");
            require(
                !SpawnDepthRules.allowsOverworld(Candidate.WIGHT, 49, true, WorldClimate.read(world, X, Z)),
                "Warm biome escaped Wight ceiling");
        } finally {
            world.setBlock(X, Y, Z, Blocks.air, 0, 2);
            world.setBlock(X, Y - 1, Z, Blocks.air, 0, 2);
            world.setLightValue(EnumSkyBlock.Block, X, Y + 1, Z, previous);
        }
    }

    private static boolean distance(WorldServer world, boolean blueMoonNight) {
        return SpawnSite.distanceAllows(world, X, Y, Z, Y + 1, true, false, blueMoonNight, radius -> 12 < radius);
    }

    private static void ground(WorldServer world, Block block, boolean hostile, boolean animal) {
        require(world.setBlock(X, Y - 1, Z, block, 0, 2), "Could not set ground");
        require(SpawnSite.groundAllows(world, X, Y, Z, false) == hostile, "Hostile ground " + block);
        require(SpawnSite.groundAllows(world, X, Y, Z, true) == animal, "Animal ground " + block);
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
