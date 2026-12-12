package com.github.limingzxc.mitenewera.world.time;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** Reads a real world on its command thread without changing either clock, weather or game rules. */
public final class WorldClockHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "F01-world-clock-host";
    }

    @Override
    public void verify(HostTestContext context) {
        World world = context.getWorld();
        require(world instanceof WorldServer, "A live server world is required");
        long rawAge = world.getTotalWorldTime();
        long daylight = world.getWorldTime();
        int dimension = world.provider.dimensionId;
        boolean daylightCycle = world.getGameRules()
            .getGameRuleBooleanValue("doDaylightCycle");
        boolean raining = world.isRaining();
        boolean thundering = world.isThundering();
        WorldClockSnapshot clock = WorldClock.read(world);
        require(clock.getRawAge() == rawAge, "Adapter did not read the host total world time");
        require(clock.getVanillaDaylightTime() == daylight, "Adapter lost the separate vanilla daylight clock");
        require(clock.getDimensionId() == dimension, "Adapter lost the host dimension identity");
        require(clock.getRawTimeOfDay() == rawAge % 24000L, "Raw day remainder changed in the live adapter");
        require(clock.getDayOfWorld() == (int) ((rawAge + 6000L) / 24000L) + 1, "Displayed day changed");
        require(clock.getMoonEventDay() == rawAge / 24000L + 1L, "Moon event day changed");
        require(clock.getMoonPhase() == (int) (rawAge / 24000L + 1L) % 8, "Moon phase changed");
        require(
            WorldClock.read(world)
                .getRawAge() == rawAge,
            "Repeated read changed world age");
        require(world.getWorldTime() == daylight, "Clock read changed vanilla daylight time");
        require(
            world.getGameRules()
                .getGameRuleBooleanValue("doDaylightCycle") == daylightCycle,
            "Clock read changed the daylight-cycle game rule");
        require(
            world.isRaining() == raining && world.isThundering() == thundering,
            "Clock read changed the host weather");

        WorldClockSnapshot displayBoundary = new WorldClockSnapshot(18000L, 9000L, dimension);
        require(
            displayBoundary.getAdjustedTimeOfDay() == 0 && displayBoundary.getDayOfWorld() == 2
                && displayBoundary.getMoonEventDay() == 1L,
            "W-A01 date concepts were conflated");
        WorldClockSnapshot bloodOutsideOverworld = new WorldClockSnapshot(31L * 24000L + 18000L, 0L, -1);
        require(WorldClockRules.isBloodMoon(bloodOutsideOverworld.getRawAge(), true), "W-A03 date fixture invalid");
        require(!bloodOutsideOverworld.isBloodMoon(true), "Non-overworld instance enabled blood moon");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
