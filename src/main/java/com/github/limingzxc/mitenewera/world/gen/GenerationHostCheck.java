package com.github.limingzxc.mitenewera.world.gen;

import java.util.EnumSet;
import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType;
import net.minecraftforge.event.terraingen.TerrainGen;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** G04. Keep the normal host fixture flat while testing the new world's registration and event boundaries. */
public final class GenerationHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "G04-generator-isolation";
    }

    @Override
    public void verify(HostTestContext context) {
        World world = context.getWorld();
        WorldInfo live = world.getWorldInfo();
        if (world.provider.dimensionId != 0 || live.getTerrainType() != WorldType.FLAT) {
            throw new AssertionError("Expected flat overworld fixture");
        }
        WorldInfo copy = new WorldInfo(live);
        copy.setTerrainType(MiteWorldType.INSTANCE);
        NBTTagCompound saved = copy.getNBTTagCompound();
        if (!"mitenewera".equals(saved.getString("generatorName"))
            || new WorldInfo(saved).getTerrainType() != MiteWorldType.INSTANCE) {
            throw new AssertionError("New world type did not survive WorldInfo serialization");
        }
        checkOreEvents(world);
        TunnelHostCheck.verify(world);
        CavernHostCheck.verify();
    }

    private static void checkOreEvents(World world) {
        EnumSet<EventType> replaced = EnumSet.of(
            EventType.DIRT,
            EventType.GRAVEL,
            EventType.COAL,
            EventType.IRON,
            EventType.GOLD,
            EventType.REDSTONE,
            EventType.DIAMOND,
            EventType.LAPIS);
        Random random = new Random(196L);
        WorldGenMinable generator = new WorldGenMinable(Blocks.gravel, 32);
        for (EventType ore : EventType.values()) {
            if (MiteWorldType.replaces(WorldType.DEFAULT, 0, ore) || MiteWorldType.replaces(WorldType.FLAT, 0, ore)
                || MiteWorldType.replaces(MiteWorldType.INSTANCE, -1, ore)
                || MiteWorldType.replaces(MiteWorldType.INSTANCE, 1, ore)
                || MiteWorldType.replaces(MiteWorldType.INSTANCE, 0, ore) != replaced.contains(ore)) {
                throw new AssertionError("Unexpected generation policy for " + ore);
            }
            if (!TerrainGen.generateOre(world, random, generator, 0, 0, ore)) {
                throw new AssertionError("Vanilla ore event blocked in flat world for " + ore);
            }
        }
        if (random.nextLong() != new Random(196L).nextLong()) {
            throw new AssertionError("Generation consumed random numbers in flat world");
        }
    }
}
