package com.github.limingzxc.mitenewera.world.time;

import net.minecraft.world.World;

/** Narrow Forge 1.7.10 clock adapter; invoke on the world's owning thread for a consistent sample. */
public final class WorldClock {

    private WorldClock() {}

    public static WorldClockSnapshot read(World world) {
        if (world == null || world.provider == null) {
            throw new IllegalArgumentException("A world with an initialized provider is required");
        }
        return new WorldClockSnapshot(world.getTotalWorldTime(), world.getWorldTime(), world.provider.dimensionId);
    }
}
