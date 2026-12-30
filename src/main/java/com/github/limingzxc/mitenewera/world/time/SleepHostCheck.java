package com.github.limingzxc.mitenewera.world.time;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import java.util.Collections;
import java.util.Random;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

public final class SleepHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "F01-02-rest-and-sleep";
    }

    @Override
    public void verify(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            int x = f.x + 1, y = f.y, z = f.z;
            WorldServer world = f.world;
            long original = world.getWorldTime();
            Random quiet = new Random(501) {

                @Override
                public int nextInt(int bound) {
                    require(bound == 1000, "Unexpected night draw");
                    return 1;
                }
            };
            for (int a = -3; a <= 3; a++)
                for (int b = -3; b <= 3; b++) require(world.isAirBlock(x + a, y + 3, z + b), "Occupied test roof");
            try {
                world.getWorldInfo()
                    .incrementTotalWorldTime(1000);
                world.getWorldInfo()
                    .setWorldTime(1000);
                world.setBlock(x, y, z, Blocks.bed, 9, 2);
                world.setBlock(x + 1, y, z, Blocks.bed, 1, 2);
                require(
                    f.player.sleepInBedAt(x, y, z) == EntityPlayer.EnumStatus.OTHER_PROBLEM
                        && !f.player.isPlayerSleeping(),
                    "Exposed bed accepted");
                for (int a = -3; a <= 3; a++)
                    for (int b = -3; b <= 3; b++) world.setBlock(x + a, y + 3, z + b, Blocks.planks, 0, 2);
                f.state.setFoodState(6, 0, 0, 0, 0, 0);
                require(
                    f.player.sleepInBedAt(x, y, z) == EntityPlayer.EnumStatus.OTHER_PROBLEM
                        && !f.player.isPlayerSleeping(),
                    "Satiation replaced nutrition");
                f.state.setFoodState(0, 1, 0, 0, 0, 0);
                f.player.addPotionEffect(new PotionEffect(Potion.poison.id, 120));
                require(f.player.sleepInBedAt(x, y, z) == EntityPlayer.EnumStatus.OTHER_PROBLEM, "Poisoned bed");
                f.player.clearActivePotions();
                require(
                    f.player.sleepInBedAt(x, y, z) == EntityPlayer.EnumStatus.OK && f.player.isPlayerSleeping()
                        && f.player.getBedLocation(0) != null
                        && !f.player.isPlayerFullyAsleep(),
                    "Daytime rest or spawn");
                for (int requested : new int[] { 999, 1000 }) {
                    f.state.setFoodState(6, 6, 0, 0, 0, 0);
                    f.player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 5000));
                    int protein = f.state.getProtein();
                    long age = world.getTotalWorldTime(), daylight = world.getWorldTime();
                    int actual = SleepBridge.advance(world, Collections.singletonList(f.player), requested, quiet);
                    require(
                        actual == requested && f.state.getProtein() == protein - actual
                            && world.getTotalWorldTime() == age + actual
                            && world.getWorldTime() == daylight + actual,
                        "PC-019 missing elapsed metabolism");
                    require(f.player.isPotionActive(Potion.moveSpeed) == (actual < 1000), "PC-019 potion boundary");
                }
                f.state.setFoodState(0, 1, 3.999f, 0, 0, 0);
                require(
                    SleepBridge.advance(world, Collections.singletonList(f.player), 1500, quiet) == 1
                        && !f.player.isPlayerSleeping()
                        && !f.state.hasFoodEnergy(),
                    "Energy interruption");
            } finally {
                if (f.player.isPlayerSleeping()) f.player.wakeUpPlayer(true, true, false);
                for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) world.setBlockToAir(x + a, y + 3, z + b);
                world.getWorldInfo()
                    .setWorldTime(original);
            }
        }
    }
}
