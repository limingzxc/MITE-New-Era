package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.HostTestReportWriter;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.PlayerTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent;

/** B06-03, B07-03 and B05-03. All snapshots use the production network path. */
public final class JumpSyncPairServer extends PairSession {

    private static final int STOCK = 100000;
    private static final int FLOOR = 64;
    private final MinecraftServer server = MinecraftServer.getServer();
    private final ServerConfigurationManager players = server.getConfigurationManager();
    private EntityPlayerMP original;
    private EntityPlayerMP observer;
    private double segmentStart;
    private int ticks;
    private int airborne;
    private boolean seeded;
    private int updatesA;
    private int updatesB;
    private int tasting;
    private boolean resumed;
    private int miningTicks;
    private int retryTicks;
    private int readyTicks;
    private int stoppedTicks;
    private int afterMealTicks;
    private boolean repeatedUse;
    private final PoisonPair poison = new PoisonPair();
    private PlacementPair placement;
    private RowingPair boat;

    public JumpSyncPairServer() {
        if (round != 1 || !"server".equals(role)
            || !foodSession()
            || !server.isDedicatedServer()
            || !"pair-world".equals(server.getFolderName())
            || !"127.0.0.1".equals(server.getHostname())
            || server.getPort() != port) {
            throw new IllegalStateException("Expected a fresh loopback food sync test server");
        }
    }

    @SubscribeEvent
    public void tick(ServerTickEvent event) {
        if (finished || event.phase != Phase.END) return;
        try {
            advance(players.func_152612_a("MNEA"), players.func_152612_a("MNEB"));
        } catch (Exception | AssertionError | LinkageError failure) {
            fail(failure);
            server.initiateShutdown();
        }
    }

    private void advance(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        if (++ticks > 2400) throw new AssertionError("Timeout " + PairState.describe(a) + " " + PairState.describe(b));
        if (step == Step.EXIT) {
            if (both(step) && players.getCurrentPlayerCount() == 0) finish();
            return;
        }
        if (observer == null) {
            if (a == null || b == null) return;
            setup(a, b);
            original = a;
            observer = b;
            return;
        }
        if (b != observer) throw new AssertionError("B disconnected or changed identity");
        if (step != Step.RELOAD && step != Step.LOGOUT && a != original) {
            throw new AssertionError("A disconnected or changed identity outside the reconnect step");
        }
        if (!seeded) {
            if (!grounded(a) || !grounded(b)) return;
            seed(a, true);
            seed(b, false);
            if (placementSync()) {
                placement = new PlacementPair(a, b);
                MinecraftForge.EVENT_BUS.register(placement);
            }
            seeded = true;
            signal(Step.LOGIN, PairState.describe(a) + "\n" + PairState.describe(b));
            return;
        }
        if (energySync()) {
            observeEnergy(a, b);
            return;
        }
        if (rowingSync()) {
            observeRowing(a, b);
            return;
        }
        if (foodUse()) {
            observeFood(a, b);
            return;
        }
        if (miningSync()) {
            observeMining(a, b);
            return;
        }
        if (placementSync()) {
            observePlacement(a, b);
            return;
        }
        if (coldWater()) {
            observeWater(a, b);
            return;
        }
        if (poisonSync()) {
            observePoison(a, b);
            return;
        }
        requireCharge(b, false, false);
        if (step == Step.LOGOUT) {
            if (a != null) requireCharge(a, true, true);
            else if (both(step)) signal(Step.RELOAD, "A offline, B still connected");
            return;
        }
        if (step == Step.RELOAD) {
            if (a == null) return;
            if (a == original) throw new AssertionError("Expected a new A entity");
            requireCharge(a, true, true);
            if (both(step) && grounded(a)) signal(Step.EXIT, PairState.describe(a) + "\n" + PairState.describe(b));
            return;
        }
        if (step == Step.LOGIN) {
            requireCharge(a, true, false);
            if (ticks >= 40 && both(step) && grounded(a) && grounded(b)) signal(Step.JUMP, "A jump once, B wait");
            return;
        }
        if (!a.onGround && a.boundingBox.minY > FLOOR) airborne++;
        requireCharge(a, true, airborne > 0);
        if (both(step) && grounded(a)) {
            if (airborne < 2) throw new AssertionError("Insufficient airborne samples " + airborne);
            signal(
                Step.LOGOUT,
                "A airborne samples=" + airborne + "\n" + PairState.describe(a) + "\n" + PairState.describe(b));
        }
    }

    // Multiple movement packets can advance a player twice between consecutive server END events.
    @SubscribeEvent
    public void effectTick(PlayerTickEvent event) {
        if (finished || !poisonSync()
            || event.phase != Phase.END
            || !seeded
            || step == Step.LOGIN
            || step == Step.EXIT
            || !(event.player instanceof EntityPlayerMP)) return;
        try {
            if ("MNEA".equals(event.player.getCommandSenderName())) poison.check(event.player, true);
            else if (event.player == observer) PoisonPair.requireClear(observer);
        } catch (Exception | AssertionError | LinkageError failure) {
            fail(failure);
            server.initiateShutdown();
        }
    }

    private void observeEnergy(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        if (step == Step.LOGOUT) {
            if (!EnergyPair.matches(b, false, step)) throw new AssertionError(EnergyPair.describe(b));
            if (a != null && !EnergyPair.matches(a, true, step)) return;
            if (a == null && both(step)) signal(Step.RELOAD, "A logged out with empty food state");
            return;
        }
        if (step == Step.RELOAD) {
            if (a == null) return;
            if (a == original) throw new AssertionError("A did not create a new player on reconnect");
            if (!grounded(a) || !EnergyPair.matches(a, true, step) || !EnergyPair.matches(b, false, step)) return;
            if (!both(step)) return;
            // The next phase must keep the verified replacement, not the player that logged out.
            original = a;
            segmentStart = a.posZ;
            PlayerStateModule.get(a)
                .setFoodState(1, 0, 0, 0, 0, 0);
            signal(Step.RESTORED, "Empty state survived logout; server restored energy after login");
            return;
        }
        if (step == Step.REPLAY_RETURN) {
            if (a.isSprinting())
                throw new AssertionError("Server accepted a direct START_SPRINTING request with no energy");
            if (ticks > 120 || a.posZ >= 44) throw new AssertionError(EnergyPair.describe(a));
            if (!both(step) || !grounded(a)
                || !EnergyPair.matches(a, true, step)
                || !EnergyPair.matches(b, false, step)
                || ticks < 10) return;
            signal(Step.LOGOUT, "Direct sprint request remained rejected for 10 server ticks");
            return;
        }

        if (step != Step.LOGIN) {
            if (!EnergyPair.matches(b, false, step)) throw new AssertionError(EnergyPair.describe(b));
            if (ticks > 160 || a.posZ >= 44) throw new AssertionError(EnergyPair.describe(a));
            if (a.posZ - segmentStart < 1) return;
        }
        if (!both(step) || !grounded(a) || !EnergyPair.matches(a, true, step) || !EnergyPair.matches(b, false, step))
            return;

        String detail = step + " " + EnergyPair.describe(a) + "\n" + EnergyPair.describe(b);
        segmentStart = a.posZ;
        // Only the server changes food. Reconnect with the empty store before restoring it.
        if (step == Step.SPRINT) PlayerStateModule.get(a)
            .setFoodState(0, 0, 0, 0, 0, 0);
        signal(EnergyPair.next(step), detail);
    }

    private void observePoison(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        PoisonPair.requireClear(b);
        if (step == Step.LOGIN) {
            PoisonPair.requireClear(a);
            // Let both players leave login protection before starting the damage clock.
            if (ticks >= 100 && both(step) && grounded(a) && grounded(b)) {
                poison.start(a);
                signal(Step.POISON, PoisonPair.describe(a) + " " + PoisonPair.describe(b));
            }
            return;
        }
        if (a != null) poison.check(a, false);
        if (step == Step.POISON && both(step) && poison.firstHit()) {
            signal(Step.LOGOUT, "300/6 -> 299/5 " + PoisonPair.describe(a) + " " + PoisonPair.describe(b));
        } else if (step == Step.LOGOUT && a == null && both(step)) {
            signal(Step.RELOAD, "A offline, B stayed online " + PoisonPair.describe(b));
        } else if (step == Step.RELOAD && a != null && both(step)) {
            if (a == original || !poison.firstHit()) throw new AssertionError("Expected A to rejoin after one hit");
            original = a;
            signal(Step.HIGH, "Rejoined " + PoisonPair.describe(a) + " " + PoisonPair.describe(b));
        } else if (step == Step.HIGH && poison.secondHit() && both(step)) {
            signal(Step.EXIT, "200/5 -> 199/4 " + PoisonPair.describe(a) + " " + PoisonPair.describe(b));
        }
    }

    private void observeFood(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        FoodUsePair.require(b, false, false);
        if (a == null) {
            if (step == Step.LOGOUT && both(step)) signal(Step.RELOAD, "A offline " + FoodUsePair.describe(b));
            return;
        }
        if (seedUse()) {
            if (step == Step.LOGIN) {
                if (!FoodUsePair.readyToPlant(a, true)) throw new AssertionError(FoodUsePair.describe(a));
                if (both(step)) signal(Step.PLANT, "A plants one seed on hydrated farmland");
                return;
            }
            if (step == Step.PLANT) {
                if (FoodUsePair.readyToPlant(a, true)) return;
                FoodUsePair.require(a, true, false);
                if (!FoodUsePair.crop(a.worldObj) || a.isUsingItem()) throw new AssertionError(FoodUsePair.describe(a));
                if (both(step)) signal(Step.TASTE, FoodUsePair.describe(a));
                return;
            }
            if (!FoodUsePair.crop(a.worldObj)) throw new AssertionError("Missing wheat");
            if (step == Step.MEAL_END) {
                // Holding use may begin the next seed before A sees the first completion.
                if (!FoodUsePair.matches(a, true, true)) throw new AssertionError(FoodUsePair.describe(a));
                if (a.isUsingItem()) {
                    if (afterMealTicks > 0) throw new AssertionError("Use resumed after release");
                    repeatedUse = true;
                } else if (both(step) && ++afterMealTicks == 35) {
                    signal(
                        Step.LOGOUT,
                        "Released for 35 ticks, repeatedUse=" + repeatedUse + " " + FoodUsePair.describe(a));
                }
                return;
            }
        }
        boolean eaten = step == Step.LOGOUT || step == Step.RELOAD
            || step == Step.EAT && FoodUsePair.matches(a, true, true);
        FoodUsePair.require(a, true, eaten);
        switch (step) {
            case LOGIN:
                if (both(step)) signal(Step.TASTE, "Start holding use");
                break;
            case TASTE:
                if (a.isUsingItem()) tasting++;
                if (tasting >= 5 && both(step)) signal(Step.RELEASE, "Observed use for " + tasting + " server ticks");
                break;
            case RELEASE:
                if (!a.isUsingItem() && both(step) && ++stoppedTicks == 35)
                    signal(Step.EAT, "Cancelled for 35 ticks " + FoodUsePair.describe(a));
                break;
            case EAT:
                if (a.isUsingItem()) resumed = true;
                if (eaten && both(step)) {
                    if (!resumed) throw new AssertionError("No second use observed");
                    signal(seedUse() ? Step.MEAL_END : Step.LOGOUT, FoodUsePair.describe(a));
                }
                break;
            case RELOAD:
                if (a == original) throw new AssertionError("Expected a new player");
                if (both(step) && grounded(a))
                    signal(Step.EXIT, FoodUsePair.describe(a) + "\n" + FoodUsePair.describe(b));
                break;
            case LOGOUT:
                break;
            default:
                throw new AssertionError(step);
        }
    }

    private void observeRowing(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        if (step == Step.LOGIN) {
            RowingPair.requireCost(a, true, 0);
            RowingPair.requireCost(b, false, 0);
            if (!both(step)) return;
            boat = new RowingPair(a);
            if (!a.worldObj.spawnEntityInWorld(boat)) throw new AssertionError("Boat spawn failed");
            signal(Step.BOARD, "A boards a boat on dry stone, B waits");
            return;
        }
        boat.check(a, b);
        String detail = boat.detail() + "\n" + PairState.describe(a) + "\n" + PairState.describe(b);
        if (step == Step.LOGOUT) {
            if (a == null && both(step)) signal(Step.RELOAD, "A offline " + boat.detail());
            return;
        }
        if (step == Step.RELOAD) {
            if (a == null) return;
            if (a == original || a.isRiding()) throw new AssertionError("Expected new dismounted A");
            if (both(step) && grounded(a)) {
                boat.setDead();
                signal(Step.EXIT, detail);
            }
            return;
        }
        boolean mounted = a.ridingEntity == boat && boat.riddenByEntity == a;
        if (step == Step.BOARD) {
            if (mounted && both(step) && boat.idle >= 10) signal(Step.ROW_FORWARD, detail);
            return;
        }
        if (step == Step.DISEMBARK) {
            if (!a.isRiding() && boat.riddenByEntity == null && grounded(a) && both(step)) {
                if (++boat.groundedTicks >= 20) signal(Step.LOGOUT, detail);
            } else boat.groundedTicks = 0;
            return;
        }
        if (!mounted) throw new AssertionError("Unexpected dismount " + detail);
        if (boat.reverse > 0 && (step == Step.ROW_FORWARD || step == Step.COAST))
            throw new AssertionError("Reverse before request");
        if (!both(step)) return;
        switch (step) {
            case ROW_FORWARD:
                if (boat.forward >= 20) signal(Step.COAST, detail);
                break;
            case COAST:
                if (boat.idle >= 25) signal(Step.ROW_BACK, detail);
                break;
            case ROW_BACK:
                if (boat.reverse >= 20) signal(Step.REST, detail);
                break;
            case REST:
                if (boat.idle >= 25) signal(Step.DISEMBARK, detail);
                break;
            default:
                throw new AssertionError(step);
        }
    }

    private void observePlacement(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        if (step == Step.LOGIN) {
            if (!PlacementPair.ready(a, true) || !PlacementPair.ready(b, false))
                throw new AssertionError("Bad initial stone state");
            if (both(step)) signal(Step.PLACE, "Both clients place one stone above their own support");
            return;
        }
        if (step == Step.PLACE && (!placement.received() || !both(step))) return;
        if (!PlacementPair.settled(b, false)) throw new AssertionError(PlacementPair.describe(b, false));
        if (a == null) {
            if (step == Step.LOGOUT && both(step)) signal(Step.RELOAD, "A offline " + PlacementPair.describe(b, false));
            return;
        }
        if (!PlacementPair.settled(a, true)) throw new AssertionError(PlacementPair.describe(a, true));
        String detail = PlacementPair.describe(a, true) + "\n" + PlacementPair.describe(b, false);
        if (step == Step.PLACE) {
            signal(Step.SETTLE, "Received one right click each, A placed and B refused\n" + detail);
        } else if (step == Step.SETTLE && both(step)) {
            signal(Step.LOGOUT, detail);
        } else if (step == Step.RELOAD && both(step) && grounded(a)) {
            if (a == original) throw new AssertionError("A did not reconnect");
            MinecraftForge.EVENT_BUS.unregister(placement);
            signal(Step.EXIT, detail);
        }
    }

    private void observeMining(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        boolean mined = copperSync() && (step == Step.LOGOUT || step == Step.RELOAD
            || step == Step.COPPER_FINISH && a.worldObj.isAirBlock(MiningPair.X, MiningPair.Y, MiningPair.Z));
        if (MiningPair.charges(b, false) != 0 || !MiningPair.matches(b, false, mined))
            throw new AssertionError("Observer or mining target changed");
        if (a != null && !MiningPair.matches(a, true, mined))
            throw new AssertionError("Wrong mining target or tool " + a.getHeldItem());
        if (a == null) {
            if (step == Step.LOGOUT && both(step)) signal(Step.RELOAD, "A left after " + miningTicks + " charges");
            return;
        }
        int actual = MiningPair.charges(a, true);
        if (step == Step.DIG || step == Step.HALT) {
            if (actual == miningTicks + 1) {
                if (stoppedTicks > 0) throw new AssertionError("Resumed after cancel");
                miningTicks++;
            } else if (actual == miningTicks && step == Step.HALT && both(step)) {
                stoppedTicks++;
            } else if (actual != miningTicks || miningTicks != 0) {
                throw new AssertionError("Unexpected progression " + miningTicks + " to " + actual);
            }
            if (step == Step.DIG && miningTicks >= 40 && both(step)) {
                signal(Step.HALT, "Cancel after " + miningTicks + " charged world ticks");
            } else if (stoppedTicks == 45) {
                if (miningTicks > 100) throw new AssertionError("Late cancellation");
                signal(
                    copperSync() ? Step.COPPER_RETRY : Step.LOGOUT,
                    "Stopped for 45 ticks, charges=" + miningTicks + " " + PairState.describe(a));
            }
            return;
        }
        if (step == Step.COPPER_RETRY) {
            if (retryTicks == MiningPair.COPPER_UPDATES) {
                if (actual != miningTicks) throw new AssertionError("Charged while awaiting finish " + actual);
                if (++readyTicks >= 20 && both(step))
                    signal(Step.COPPER_FINISH, "Full progress for 20 ticks, charges=" + actual + " damage=0");
            } else if (actual == miningTicks + 1) {
                miningTicks++;
                retryTicks++;
            } else if (actual != miningTicks || retryTicks != 0) {
                throw new AssertionError("Copper progress " + retryTicks + " changed " + miningTicks + " to " + actual);
            }
            return;
        }
        if (actual != miningTicks) throw new AssertionError("Charge changed outside active mining");
        if (step == Step.COPPER_FINISH && mined && both(step))
            signal(Step.LOGOUT, "Removed copper ore, charges=" + actual + " damage=250 " + PairState.describe(a));
        if (step == Step.LOGIN && ticks >= 40 && both(step))
            signal(Step.DIG, copperSync() ? "A mines copper, B watches" : "A mines gravel, B watches");
        if (step == Step.RELOAD && both(step) && grounded(a)) {
            if (a == original) throw new AssertionError("Expected new A");
            signal(Step.EXIT, "Reloaded " + actual + " charges " + PairState.describe(a));
        }
    }

    private void observeWater(EntityPlayerMP a, EntityPlayerMP b) throws IOException {
        int currentB = ColdWaterPair.check(b, false);
        if (currentB < updatesB) throw new AssertionError("B lost metabolism progress");
        updatesB = currentB;
        if (a != null) {
            int currentA = ColdWaterPair.check(a, true);
            if (currentA < updatesA) throw new AssertionError("A lost metabolism progress");
            updatesA = currentA;
        }
        if (step == Step.LOGIN && both(step)) {
            signal(Step.WATER, "Both clients received wet player snapshots");
        } else if (step == Step.WATER && both(step)) {
            if (updatesA < 40 || updatesB < 40) throw new AssertionError("Missing server updates");
            signal(Step.LOGOUT, PairState.describe(a) + "\n" + PairState.describe(b));
        } else if (step == Step.LOGOUT && a == null && both(step)) {
            signal(Step.RELOAD, "A offline, B updates=" + updatesB);
        } else if (step == Step.RELOAD && a != null && both(step)) {
            if (a == original) throw new AssertionError("Expected a new A entity");
            signal(Step.EXIT, PairState.describe(a) + "\n" + PairState.describe(b));
        }
    }

    private static boolean grounded(EntityPlayer player) {
        return player.onGround && Math.abs(player.boundingBox.minY - FLOOR) < .001;
    }

    private static void setup(EntityPlayerMP a, EntityPlayerMP b) {
        World world = a.worldObj;
        if (world.isRemote || a.dimension != 0 || world != b.worldObj) throw new AssertionError("Expected overworld");
        int lastZ = energySync() ? 47 : rowingSync() ? 13 : 9;
        for (int x = 6; x <= 10; x++) {
            for (int z = 7; z <= lastZ; z++) {
                for (int y = FLOOR - 1; y <= FLOOR + 4; y++) {
                    if (!world.isAirBlock(x, y, z)) throw new AssertionError("Occupied jump test area");
                }
            }
        }
        for (int x = 6; x <= 10; x++) {
            for (int z = 7; z <= lastZ; z++) {
                if (!world.setBlock(x, FLOOR - 1, z, Blocks.stone) || !world.setBlock(x, FLOOR + 4, z, Blocks.stone)) {
                    throw new AssertionError("Could not build dry jump test platform");
                }
            }
        }
        if (miningSync() && !world.setBlock(MiningPair.X, MiningPair.Y, MiningPair.Z, MiningPair.target())) {
            throw new AssertionError("Missing mining target");
        }
        if (copperSync()) world.getGameRules()
            .setOrCreateGameRule("doTileDrops", "false");
        if (seedUse()) FoodUsePair.prepareSoil(world);
        if (coldWater()) ColdWaterPair.fill(world, FLOOR);
        if (poisonSync()) world.getGameRules()
            .setOrCreateGameRule("naturalRegeneration", "false");
        a.playerNetServerHandler.setPlayerLocation(7.5, FLOOR, copperSync() ? 7.5 : 8.5, 0, 0);
        b.playerNetServerHandler.setPlayerLocation(9.5, FLOOR, 8.5, 0, 0);
    }

    private static void seed(EntityPlayerMP player, boolean a) {
        if (player.capabilities.isCreativeMode || player.capabilities.disableDamage || !player.isEntityAlive()) {
            throw new AssertionError("Expected a survival player");
        }
        player.setHealth(player.getMaxHealth());
        PlayerState state = PlayerStateModule.get(player);
        if (placementSync()) {
            PlacementPair.seed(player, a);
            return;
        }
        if (foodUse()) {
            FoodUsePair.seed(player, a);
            return;
        }
        if (coldWater()) {
            ColdWaterPair.seed(state, a);
            return;
        }
        state.setLongTermNutrition(STOCK, STOCK, STOCK);
        if (energySync() && a) {
            state.setFoodState(0, 1, 0, 0, 0, 0);
            return;
        }
        if (copperSync() && a) MiningPair.equip(player);
        float hunger = miningSync() ? MiningPair.baseline(a) : a ? .5f : 1.5f;
        state.setFoodState(a ? 5 : 4, a ? 4 : 5, hunger, 0, 0, 0);
    }

    static boolean seeded(EntityPlayer player, boolean a) {
        PlayerState state = PlayerStateModule.get(player);
        return state != null && state.getOwner() == player
            && (a ? "MNEA" : "MNEB").equals(player.getCommandSenderName())
            && player.dimension == 0
            && player.isEntityAlive()
            && state.getSatiation() == (a ? 5 : 4)
            && state.getNutrition() == (a ? 4 : 5)
            && state.getProtein() > 0
            && state.getProtein() <= STOCK;
    }

    static void requireCharge(EntityPlayer player, boolean a, boolean jumped) {
        if (charged(player, a) != jumped)
            throw new AssertionError("Unexpected jump state " + PairState.describe(player));
    }

    static boolean charged(EntityPlayer player, boolean a) {
        if (!seeded(player, a)) throw new AssertionError("Lost food baseline " + PairState.describe(player));
        PlayerState state = PlayerStateModule.get(player);
        // SURV-012/018. Each positive protein decrement in this same snapshot counts one dry metabolism update.
        float extra = state.getHunger() - (a ? .5f : 1.5f) - (STOCK - state.getProtein()) * .002f;
        if (Math.abs(extra) < .001f) return false;
        if (a && Math.abs(extra - .2f) < .001f) return true;
        throw new AssertionError("Unexpected jump charge " + extra + " " + PairState.describe(player));
    }

    private boolean both(Step action) {
        return observed("A", action) && observed("B", action);
    }

    private void signal(Step next, String detail) throws IOException {
        step = next;
        ticks = 0;
        record(detail);
    }

    private void finish() throws IOException {
        HostRuleCheck check = new HostRuleCheck() {

            @Override
            public String id() {
                if (energySync()) return "B06-09-pair-energy-sync";
                if (stewUse()) return "B04-08-pair-stew-use";
                if (seedUse()) return "B04-06-pair-seed-use";
                if (foodUse()) return "B04-04-pair-food-use";
                if (copperSync()) return "C03-06-pair-copper-sync";
                if (miningSync()) return "C03-04-pair-mining-sync";
                if (rowingSync()) return "B06-08-pair-rowing-sync";
                if (placementSync()) return "B06-06-pair-placement-sync";
                if (poisonSync()) return "B05-03-pair-poison-sync";
                return coldWater() ? "B07-03-pair-cold-water" : "B06-03-pair-jump-sync";
            }

            @Override
            public void verify(HostTestContext context) {
                if (energySync()) {
                    for (Step action : new Step[] { Step.LOGIN, Step.SPRINT, Step.DEPLETED, Step.REPLAY_RETURN,
                        Step.LOGOUT, Step.RELOAD, Step.RESTORED, Step.EXIT }) {
                        if (!both(action) || !observed(role, action)) throw new AssertionError(action);
                    }
                    return;
                }
                if (rowingSync()) {
                    for (Step action : new Step[] { Step.ROW_FORWARD, Step.COAST, Step.ROW_BACK, Step.REST,
                        Step.DISEMBARK }) {
                        if (!both(action) || !observed(role, action)) throw new AssertionError(action);
                    }
                    if (boat.forward < 20 || boat.reverse < 20 || boat.idle < 25)
                        throw new AssertionError(boat.detail());
                }
                if (placementSync() && (!placement.received() || !both(Step.SETTLE) || !observed(role, Step.SETTLE)))
                    throw new AssertionError("Missing placement interactions or rollback");
                if (seedUse() && (!both(Step.PLANT) || !observed(role, Step.PLANT)
                    || !both(Step.MEAL_END)
                    || !observed(role, Step.MEAL_END)
                    || afterMealTicks != 35)) throw new AssertionError("Incomplete planting or seed release");
                if (foodUse() && (!both(Step.TASTE) || !observed(role, Step.TASTE)
                    || !both(Step.RELEASE)
                    || !observed(role, Step.RELEASE)
                    || tasting < 5
                    || stoppedTicks != 35
                    || !resumed)) throw new AssertionError("Incomplete food interruption");
                if (miningSync()
                    && (!both(Step.HALT) || !observed(role, Step.HALT) || miningTicks < 40 || stoppedTicks != 45))
                    throw new AssertionError("Incomplete cancellation");
                if (copperSync() && (!both(Step.COPPER_RETRY) || !observed(role, Step.COPPER_RETRY)
                    || !both(Step.COPPER_FINISH)
                    || !observed(role, Step.COPPER_FINISH)
                    || retryTicks != MiningPair.COPPER_UPDATES
                    || readyTicks < 20)) throw new AssertionError("Incomplete copper mining");
                if (poisonSync() && (!both(Step.HIGH) || !observed(role, Step.HIGH)))
                    throw new AssertionError(Step.HIGH);
                for (Step action : new Step[] { Step.LOGIN,
                    rowingSync() ? Step.BOARD
                        : placementSync() ? Step.PLACE
                            : foodUse() ? Step.EAT
                                : miningSync() ? Step.DIG
                                    : poisonSync() ? Step.POISON : coldWater() ? Step.WATER : Step.JUMP,
                    Step.LOGOUT, Step.RELOAD, Step.EXIT }) {
                    if (!both(action) || !observed(role, action)) throw new AssertionError(action);
                }
            }
        };
        HostRuleTestRunner.Report report = HostRuleTestRunner.runChecks(Collections.singletonList(check), null);
        HostTestReportWriter.write(directory.resolve("pair1.xml"), report);
        if (report.getPassed() != 1) throw new AssertionError("Incomplete food sync test");
        Files.createFile(directory.resolve("round1.ok"));
        finished = true;
        server.initiateShutdown();
    }
}
