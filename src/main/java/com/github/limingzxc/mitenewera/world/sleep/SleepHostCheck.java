package com.github.limingzxc.mitenewera.world.sleep;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Random;
import java.util.UUID;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;
import com.mojang.authlib.GameProfile;

/** PC-019 with detached server players. Only the bed and absence of reachable mobs are supplied by the fixture. */
public final class SleepHostCheck implements HostRuleCheck {

    private static final SleepAdvance.Raid NO_RAID = new SleepAdvance.Raid() {

        @Override
        public boolean tryExisting() {
            return false;
        }

        @Override
        public boolean trySpawn() {
            return false;
        }
    };

    @Override
    public String id() {
        return "F04-02-sleep-metabolism";
    }

    @Override
    public void verify(HostTestContext context) {
        require(FoodStatsBridge.isEnabled(), "Sleep checks require the FoodStats bridge");
        require(context.getWorld() instanceof WorldServer, "Expected a server world");
        WorldServer world = (WorldServer) context.getWorld();
        require(
            world.getGameRules()
                .getGameRuleBooleanValue("naturalRegeneration"),
            "Natural recovery required");
        long age = world.getTotalWorldTime();
        verifyRest(world, 999);
        verifyRest(world, 1000);
        Probe player = new Probe(world);
        player.state.setFoodState(0, 1, 3.999f, 0, 0, 0);
        Probe other = new Probe(world);
        WorldInfo copy = new WorldInfo(world.getWorldInfo());
        copy.incrementTotalWorldTime(15000);
        copy.setWorldTime(1234);
        copy.setRaining(true);
        copy.setThundering(true);
        SleepAdvance.Result result = SleepAdvance.untilSunrise(
            new WorldClockSnapshot(copy.getWorldTotalTime(), copy.getWorldTime(), 0),
            false,
            true,
            Arrays.asList(player, other),
            new Random(42),
            NO_RAID,
            copy::incrementTotalWorldTime);
        WorldInfo saved = new WorldInfo(copy.getNBTTagCompound());
        require(
            saved.getWorldTotalTime() == 15001 && saved.getWorldTime() == 1234,
            "Incorrect clock after NBT round trip");
        require(saved.isRaining() && saved.isThundering(), "Sleep must not forcibly clear weather");
        require(
            other.state.getProtein() == 159999 && other.rest()
                .isInBed(),
            "Other sleeper lost the last tick");
        require(result.getTicks() == 1 && result.getStop() == SleepAdvance.Stop.EXHAUSTED, "Missed exhaustion");
        require(player.satiation() == 0 && player.nutrition() == 0 && !player.isPlayerSleeping(), "Must leave bed");
        require(player.state.getProtein() == 159999 && player.clears == 0, "Food advanced beyond interruption");
        require(world.getTotalWorldTime() == age, "The isolated check must leave the world clock untouched");
    }

    private static void verifyRest(WorldServer world, int ticks) {
        Probe player = new Probe(world);
        player.addPotionEffect(new PotionEffect(Potion.field_76444_x.id, 2000, 1));
        player.addPotionEffect(new PotionEffect(Potion.confusion.id, 2000, 0));
        require(player.getAbsorptionAmount() == 8 && player.isPotionActive(Potion.confusion), "Missing effects");
        SleepAdvance.Result result = player.advance(ticks);
        require(result.getStop() == SleepAdvance.Stop.COMPLETED && result.getTicks() == ticks, "Incomplete sleep");
        PlayerState state = player.state;
        require(
            state.getProtein() == 160000 - ticks && state.getEssentialFat() == 160000 - ticks
                && state.getPhytonutrients() == 160000 - ticks
                && state.getInsulinResistance() == 1000 - ticks,
            "Expected exactly one nutrient and resistance decay per tick");
        boolean cleared = ticks == 1000;
        require(player.getHealth() == 5 && player.nutrition() == 6, "Expected two points of bed recovery");
        require(player.satiation() == (cleared ? 5 : 6), "Healing fees must trigger one exchange on tick 1000");
        require(
            player.clears == (cleared ? 1 : 0) && player.isPotionActive(Potion.field_76444_x) == !cleared
                && player.isPotionActive(Potion.confusion) == !cleared
                && player.getAbsorptionAmount() == (cleared ? 0 : 8),
            "Expected both effects and the absorption callback to follow the 1000-tick boundary");
    }

    static final class Probe extends EntityPlayerMP implements SleepAdvance.Sleeper {

        private final BedRest bed = new BedRest();
        private final PlayerState state = PlayerStateModule.getOrCreate(this);
        private int clears;

        Probe(WorldServer world) {
            super(
                world.func_73046_m(),
                world,
                new GameProfile(UUID.randomUUID(), "MNESleep"),
                new ItemInWorldManager(world));
            // Potion callbacks send packets. This player never joins the world or connects to a client.
            playerNetServerHandler = new NetHandlerPlayServer(mcServer, new NetworkManager(false), this) {

                @Override
                public void sendPacket(Packet packet) {}
            };
            // Use a dry sample below the surface without placing blocks or changing the weather.
            setPosition(2.5, 1, 2.5);
            for (int y = 1; y <= 2; y++) {
                require(
                    world.getBlock(2, y, 2)
                        .getMaterial() != Material.water && !world.canLightningStrikeAt(2, y, 2),
                    "Dry coordinates required");
            }
            setHealth(3);
            state.setLongTermNutrition(160000, 160000, 160000);
            state.setInsulinResistance(1000, 0);
            state.setFoodState(6, 6, 0, 0, 0, 0);
            bed.enter(true, true, nutrition(), EnumSet.noneOf(BedRest.Hazard.class));
            bed.requestSleep();
            for (int i = 0; i < 100; i++) bed.updateTransition(false);
        }

        int protein() {
            return state.getProtein();
        }

        private SleepAdvance.Result advance(int ticks) {
            return SleepAdvance.run(ticks, Collections.singletonList(this), new Random(0xF0402L), NO_RAID);
        }

        @Override
        public boolean isPlayerSleeping() {
            return bed != null && bed.isInBed();
        }

        @Override
        public BedRest rest() {
            return bed;
        }

        @Override
        public boolean isAlive() {
            return isEntityAlive();
        }

        @Override
        public boolean isGhost() {
            return false;
        }

        @Override
        public boolean isExempt() {
            return false;
        }

        @Override
        public void updateFood() {
            getFoodStats().onUpdate(this);
        }

        @Override
        public int satiation() {
            return state.getSatiation();
        }

        @Override
        public int nutrition() {
            return state.getNutrition();
        }

        @Override
        public void clearEffects() {
            clears++;
            clearActivePotions();
        }

        @Override
        public void grantWellRested() {
            throw new AssertionError("Short sleep cannot grant wellRested");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
