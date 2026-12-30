package com.github.limingzxc.mitenewera.player.metabolism;

import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.storage.WorldInfo;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Real FoodStats entry-point fixture; it only passes when the server mixin is registered and enabled. */
public final class FoodStatsBridgeHostCheck
    implements com.github.limingzxc.mitenewera.testing.HostRuleTestRunner.AlternateRules {

    @Override
    public String id() {
        return "B07-foodstats-metabolism-bridge";
    }

    @Override
    public void verify(HostTestContext context) {
        require(FoodStatsBridge.isEnabled(), "The FoodStats fixture requires the bridge to be enabled");
        require(context.getWorld() instanceof WorldServer, "A real server world is required");
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            (WorldServer) context.getWorld(),
            new GameProfile(UUID.randomUUID(), "MNEFoodFixture"),
            new ItemInWorldManager((WorldServer) context.getWorld()));
        PlayerState state = PlayerStateModule.getOrCreate(player);
        require(
            player.getFoodStats() instanceof FoodStatsBridge.Access,
            "The registered FoodStats adapter must be applied to the real server object");
        verifyRainExposure((WorldServer) context.getWorld(), player, state);

        int x = (int) Math.floor(player.posX);
        int y = (int) Math.floor(player.boundingBox.minY);
        int z = (int) Math.floor(player.posZ);
        Block feetBlock = context.getWorld()
            .getBlock(x, y, z);
        int feetMeta = context.getWorld()
            .getBlockMetadata(x, y, z);
        Block aboveBlock = context.getWorld()
            .getBlock(x, y + 1, z);
        int aboveMeta = context.getWorld()
            .getBlockMetadata(x, y + 1, z);
        try {
            require(
                context.getWorld()
                    .setBlock(x, y, z, Blocks.water, 0, 3),
                "Could not place foot-water fixture");
            require(
                FoodStatsBridge.readWaterLevel(player) == FoodMetabolismRules.Water.FEET,
                "Water at the player's feet must use the feet-only wetness branch");
            require(
                context.getWorld()
                    .setBlock(x, y + 1, z, Blocks.flowing_water, 0, 3),
                "Could not place above-feet water fixture");
            require(
                FoodStatsBridge.readWaterLevel(player) == FoodMetabolismRules.Water.ABOVE_FEET,
                "Water above the player's feet must use the submerged wetness branch");
        } finally {
            context.getWorld()
                .setBlock(x, y, z, feetBlock, feetMeta, 3);
            context.getWorld()
                .setBlock(x, y + 1, z, aboveBlock, aboveMeta, 3);
        }

        // Death and zero health return before nutrient decay, state progress, recovery, or FoodStats projection.
        state.setLongTermNutrition(91, 82, 73);
        state.setFoodState(6, 5, 7.5f, 1.25f, 0.4f, 0.6f);
        FoodStatsBridge.Access fields = (FoodStatsBridge.Access) player.getFoodStats();
        fields.mitenewera$setFoodLevel(13);
        fields.mitenewera$setSaturationLevel(2.5f);
        fields.mitenewera$setFoodTimer(17);
        NBTTagCompound liveStateBefore = state.toNBT();
        NBTTagCompound foodFieldsBefore = foodStatsSnapshot(player);

        player.setHealth(0.0f);
        player.getFoodStats()
            .onUpdate(player);
        require(
            liveStateBefore.equals(state.toNBT()),
            "Health zero must leave metabolism and nutrient state unchanged");
        require(
            foodFieldsBefore.equals(foodStatsSnapshot(player)),
            "Health zero must not project values back into vanilla FoodStats");

        player.setHealth(5.0f);
        player.isDead = true;
        player.getFoodStats()
            .onUpdate(player);
        require(
            liveStateBefore.equals(state.toNBT()),
            "The dead flag must leave metabolism and nutrient state unchanged");
        require(
            foodFieldsBefore.equals(foodStatsSnapshot(player)),
            "The dead flag must not project values back into vanilla FoodStats");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    /** Fixed sky column and biome facts; no world tick or random weather generation is used. */
    private static void verifyRainExposure(WorldServer world, EntityPlayerMP player, PlayerState state) {
        int x = 2;
        int z = 2;
        int footY = 250;
        int roofY = footY + 3;
        Chunk chunk = world.getChunkFromBlockCoords(x, z);
        byte[] savedBiomes = chunk.getBiomeArray()
            .clone();
        Block[] savedBlocks = new Block[256 - footY];
        int[] savedMetadata = new int[savedBlocks.length];
        for (int i = 0; i < savedBlocks.length; i++) {
            savedBlocks[i] = world.getBlock(x, footY + i, z);
            savedMetadata[i] = world.getBlockMetadata(x, footY + i, z);
        }
        WorldInfo info = world.getWorldInfo();
        boolean savedRaining = info.isRaining();
        boolean savedThundering = info.isThundering();
        int savedRainTime = info.getRainTime();
        int savedThunderTime = info.getThunderTime();
        float savedRainStrength = world.rainingStrength;
        float savedPrevRainStrength = world.prevRainingStrength;
        float savedThunderStrength = world.thunderingStrength;
        float savedPrevThunderStrength = world.prevThunderingStrength;
        double savedX = player.posX;
        double savedY = player.posY;
        double savedZ = player.posZ;
        try {
            player.getRNG()
                .setSeed(0xB0701L);
            player.setPosition(x + 0.5, footY, z + 0.5);
            for (int y = footY; y < 256; y++) world.setBlock(x, y, z, Blocks.air, 0, 2);
            chunk.getBiomeArray()[((z & 15) << 4) | (x & 15)] = (byte) BiomeGenBase.plains.biomeID;
            require(world.getBiomeGenForCoords(x, z) == BiomeGenBase.plains, "Rain fixture must use plains");
            setFixtureWeather(world, false, false);
            assertWeatherHunger(player, state, 0.002f, "Clear outdoor air must remain dry");

            setFixtureWeather(world, true, false);
            require(world.canLightningStrikeAt(x, footY, z), "Open plains must expose the player to ordinary rain");
            assertWeatherHunger(player, state, 0.002f * 1.25f, "Exposed ordinary rain must apply the rain multiplier");
            world.setBlock(x, roofY, z, Blocks.stone, 0, 2);
            require(!world.canLightningStrikeAt(x, footY, z), "A solid roof must shelter the player from rain");
            assertWeatherHunger(player, state, 0.002f, "A roof must exclude global ordinary rain from hunger");

            setFixtureWeather(world, true, true);
            assertWeatherHunger(player, state, 0.002f, "A roof must also exclude global thunderstorm rain");
            world.setBlock(x, roofY, z, Blocks.air, 0, 2);
            require(world.canLightningStrikeAt(x, footY, z), "Removing the roof must expose the player again");
            assertWeatherHunger(
                player,
                state,
                0.002f * 1.5f,
                "Exposed thunderstorm rain must use the thunder multiplier");

            chunk.getBiomeArray()[((z & 15) << 4) | (x & 15)] = (byte) BiomeGenBase.desert.biomeID;
            require(world.getBiomeGenForCoords(x, z) == BiomeGenBase.desert, "Dry fixture must use desert");
            require(!world.canLightningStrikeAt(x, footY, z), "A dry biome must reject local rain exposure");
            assertWeatherHunger(player, state, 0.002f, "Global rain over a dry biome must not count as local rain");

            chunk.getBiomeArray()[((z & 15) << 4) | (x & 15)] = (byte) BiomeGenBase.plains.biomeID;
            setFixtureWeather(world, false, false);
            world.setBlock(x, footY, z, Blocks.water, 0, 2);
            assertWeatherHunger(
                player,
                state,
                0.002f * 1.25f,
                "Foot water must remain a separate wetness fact in clear weather");
            int index = ((z & 15) << 4) | (x & 15);
            chunk.getBiomeArray()[index] = (byte) BiomeGenBase.taiga.biomeID;
            require(world.getBiomeGenForCoords(x, z) == BiomeGenBase.taiga, "Expected a taiga column");
            assertWeatherHunger(player, state, .003f, "Taiga must double the foot-water surcharge");
            state.setFoodState(6, 6, 3.99725f, 0, 0, 0);
            player.getFoodStats()
                .onUpdate(player);
            require(
                state.getSatiation() == 5 && state.getNutrition() == 6
                    && Math.abs(state.getHunger() - .00025f) < .000001f
                    && state.getNutritionOnlyHunger() == .0005f,
                "Cold exchange must keep both remainders");
            world.setBlock(x, footY + 1, z, Blocks.water, 0, 2);
            assertWeatherHunger(player, state, .004f, "Deep water in taiga");
            state.setLongTermNutrition(1, 100, 100);
            state.setFoodState(6, 6, 0, 0, 0, 0);
            player.getFoodStats()
                .onUpdate(player);
            require(
                state.getProtein() == 0 && Math.abs(state.getHunger() - .005f) < .0000001f,
                "Same-tick protein depletion must add a separate .5 after doubling wetness");
            world.setBlock(x, footY + 1, z, Blocks.air, 0, 2);
            chunk.getBiomeArray()[index] = (byte) BiomeGenBase.desertHills.biomeID;
            assertWeatherHunger(player, state, .0025f, "Unknown variant must not retain the previous climate");
            chunk.getBiomeArray()[index] = (byte) BiomeGenBase.plains.biomeID;
            setFixtureWeather(world, true, false);
            assertWeatherHunger(player, state, .00275f, "Ordinary rain plus foot water");
            setFixtureWeather(world, true, true);
            assertWeatherHunger(player, state, .003f, "Thunder takes precedence over foot water");
            setFixtureWeather(world, false, false);
            world.setBlock(x, footY, z, Blocks.air, 0, 2);
            verifyExchangeAndHealing(world, player, state);
            verifyPeacefulHealing(world, player, state);
        } finally {
            for (int i = 0; i < savedBlocks.length; i++) {
                world.setBlock(x, footY + i, z, savedBlocks[i], savedMetadata[i], 2);
            }
            chunk.setBiomeArray(savedBiomes);
            info.setRaining(savedRaining);
            info.setThundering(savedThundering);
            info.setRainTime(savedRainTime);
            info.setThunderTime(savedThunderTime);
            world.rainingStrength = savedRainStrength;
            world.prevRainingStrength = savedPrevRainStrength;
            world.thunderingStrength = savedThunderStrength;
            world.prevThunderingStrength = savedPrevThunderStrength;
            player.setPosition(savedX, savedY, savedZ);
        }
    }

    private static void setFixtureWeather(WorldServer world, boolean rain, boolean thunder) {
        world.getWorldInfo()
            .setRaining(rain);
        world.getWorldInfo()
            .setThundering(thunder);
        world.getWorldInfo()
            .setRainTime(12000);
        world.getWorldInfo()
            .setThunderTime(12000);
        world.rainingStrength = world.prevRainingStrength = rain ? 1.0f : 0.0f;
        world.thunderingStrength = world.prevThunderingStrength = thunder ? 1.0f : 0.0f;
    }

    private static void assertWeatherHunger(EntityPlayerMP player, PlayerState state, float expected, String message) {
        state.setLongTermNutrition(100, 100, 100);
        state.setFoodState(6, 6, 0.0f, 0.0f, 0.0f, 0.0f);
        player.setHealth(player.getMaxHealth());
        player.getFoodStats()
            .onUpdate(player);
        require(
            Math.abs(state.getHunger() - expected) < 0.0000001f,
            message + ": expected=" + expected + ", actual=" + state.getHunger());
    }

    private static void verifyExchangeAndHealing(WorldServer world, EntityPlayerMP player, PlayerState state) {
        boolean savedNaturalRegeneration = world.getGameRules()
            .getGameRuleBooleanValue("naturalRegeneration");
        try {
            world.getGameRules()
                .setOrCreateGameRule("naturalRegeneration", "true");
            state.setLongTermNutrition(100, 100, 100);
            state.setFoodState(1, 1, 3.999f, 0.0f, 0.9999f, 0.0f);
            player.setHealth(player.getMaxHealth() - 1.0f);
            float healthBefore = player.getHealth();
            float expectedHunger = (3.999f + 0.002f) - 4.0f;
            expectedHunger += 1.0f;
            float expectedHealingProgress = (0.9999f + (0.0004f + 0.00002f)) - 1.0f;
            player.getFoodStats()
                .onUpdate(player);
            require(
                state.getSatiation() == 0 && state.getNutrition() == 1,
                "A real FoodStats update must perform exactly one satiation exchange");
            require(
                Math.abs(state.getHunger() - expectedHunger) < 0.0000001f,
                "The completed exchange must retain its remainder and charge exactly one healing fee");
            require(
                Math.abs(state.getHealProgress() - expectedHealingProgress) < 0.0000001f,
                "Natural recovery must add one increment and subtract one completed healing unit");
            require(
                player.getHealth() == Math.min(player.getMaxHealth(), healthBefore + 1.0f),
                "A charged natural-regeneration request must heal exactly one point");
            require(
                player.getFoodStats()
                    .getFoodLevel() == Math.max(0, state.getSatiation()),
                "Vanilla FoodStats must expose the bounded PlayerState projection");
        } finally {
            world.getGameRules()
                .setOrCreateGameRule("naturalRegeneration", Boolean.toString(savedNaturalRegeneration));
        }
    }

    /** SURV-017. Exercise the existing Forge entry separately from the FoodStats mixin. */
    private static void verifyPeacefulHealing(WorldServer world, EntityPlayerMP player, PlayerState state) {
        EnumDifficulty difficulty = world.difficultySetting;
        boolean regeneration = world.getGameRules()
            .getGameRuleBooleanValue("naturalRegeneration");
        int time = player.ticksExisted;
        try {
            world.difficultySetting = EnumDifficulty.PEACEFUL;
            world.getGameRules()
                .setOrCreateGameRule("naturalRegeneration", "true");
            state.setLongTermNutrition(100, 100, 100);
            state.setFoodState(0, 0, .75f, .25f, 0, 0);
            for (int tick : new int[] { 12, 19, 20, 21, 24, 39, 40 }) {
                checkLivingUpdate(player, state, tick, 2, tick == 20 || tick == 40 ? 3 : 2);
            }
            checkLivingUpdate(player, state, 20, player.getMaxHealth(), player.getMaxHealth());
            world.getGameRules()
                .setOrCreateGameRule("naturalRegeneration", "false");
            checkLivingUpdate(player, state, 20, 2, 2);
            world.getGameRules()
                .setOrCreateGameRule("naturalRegeneration", "true");
            world.difficultySetting = EnumDifficulty.HARD;
            checkLivingUpdate(player, state, 20, 2, 2);

            world.difficultySetting = EnumDifficulty.PEACEFUL;
            checkLivingUpdate(player, state, 40, 2, 3);
            player.getFoodStats()
                .onUpdate(player);
            require(
                player.getHealth() == 3 && state.getProtein() == 99
                    && state.getHunger() == .75f + .002f
                    && state.getStarveProgress() == .002f,
                "Empty nutrition must still advance starvation without billing peaceful healing");

            state.setFoodState(1, 6, .75f, .25f, .9999f, 0);
            checkLivingUpdate(player, state, 20, 2, 3);
            player.getFoodStats()
                .onUpdate(player);
            require(
                player.getHealth() == 4 && state.getProtein() == 98 && state.getHunger() == .75f + .002f + 1,
                "Only the second, food-funded heal should cost one hunger");
            state.setFoodState(1, 6, .75f, .25f, .9999f, 0);
            checkLivingUpdate(player, state, 20, player.getMaxHealth() - 1, player.getMaxHealth());
            player.getFoodStats()
                .onUpdate(player);
            require(
                state.getHealProgress() == 0 && state.getHunger() == .75f + .002f,
                "Reaching maximum health in the peaceful entry must cancel paid recovery");
        } finally {
            world.difficultySetting = difficulty;
            world.getGameRules()
                .setOrCreateGameRule("naturalRegeneration", Boolean.toString(regeneration));
            player.ticksExisted = time;
        }
    }

    private static void checkLivingUpdate(EntityPlayerMP player, PlayerState state, int tick, float health,
        float expected) {
        player.setPosition(2.5, 250, 2.5);
        player.motionX = player.motionY = player.motionZ = 0;
        player.ticksExisted = tick;
        player.setHealth(health);
        NBTTagCompound before = state.toNBT();
        NBTTagCompound projection = foodStatsSnapshot(player);
        player.onLivingUpdate();
        require(
            player.getHealth() == expected && before.equals(state.toNBT())
                && projection.equals(foodStatsSnapshot(player)),
            "Unexpected independent recovery at tick " + tick);
    }

    private static NBTTagCompound foodStatsSnapshot(EntityPlayerMP player) {
        NBTTagCompound snapshot = new NBTTagCompound();
        player.getFoodStats()
            .writeNBT(snapshot);
        return snapshot;
    }
}
