package com.github.limingzxc.mitenewera.player.action;

import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.stats.StatBase;
import net.minecraft.stats.StatList;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Synchronous B06-02 samples, without a world tick or a client-supplied hunger amount. */
public final class MovementCostHostCheck implements HostRuleCheck {

    private static final int X = 5;
    private static final int Y = 249;
    private static final int Z = 5;

    @Override
    public String id() {
        return "B06-02-movement-costs";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        require(context.getWorld() instanceof WorldServer, "Movement checks require a real server world");
        require(FoodStatsBridge.isEnabled(), "Enable the FoodStats bridge to run movement checks");
        WorldServer world = (WorldServer) context.getWorld();
        require(
            world.getBlock(X, Y, Z) == Blocks.air && world.getBlock(X, Y + 1, Z) == Blocks.air
                && world.getBlock(X, Y, Z - 1) == Blocks.air,
            "Movement fixture needs three empty cells");

        SamplePlayer player = new SamplePlayer(world);
        player.setPosition(X + 0.5, Y, Z + 0.5);
        player.setHealth(player.getMaxHealth());
        player.onGround = true;
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(5, 4, 0.0f, 1.25f, 0.25f, 0.125f);

        // An unrelated exhaustion event must retain vanilla behavior even with B07 enabled.
        player.addExhaustion(0.125f);
        require(
            player.food()
                .getFloat("foodExhaustionLevel") == 0.125f,
            "Unrelated exhaustion was swallowed");
        require(state.getHunger() == 0.0f, "Unrelated exhaustion leaked into movement");
        verifyGround(player);
        verifyGroundPackets(world);
        verifyWaterAndLadder(world, player);
        verifyAuthority(player, state);
        verifyExemptions(player, state);

        // Repeat the same host calls on the explicitly disabled path. Always restore the operator's original value.
        state.setFoodState(5, 4, 0.5f, 1.25f, 0.25f, 0.125f);
        String previous = System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
        try {
            require(!FoodStatsBridge.isEnabled(), "Disabled movement path must be vanilla");
            verifyGround(player);
            verifyGroundPackets(world);
            verifyWaterAndLadder(world, player);
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
        }
    }

    private static void verifyGround(SamplePlayer player) {
        boolean active = FoodStatsBridge.isEnabled();
        player.setSprinting(false);
        player.move("walk", 0.6, 0.5, 0.8, StatList.distanceWalkedStat, 100, active ? 0.01f : 0, active ? 0 : 0.01f);
        player.move("stationary", 0, 0, 0, null, 0, 0, 0);
        player.move("below half", 0.0049, 0, 0, null, 0, 0, 0);
        float step = 0.01f * 0.01f;
        player.move("tie", 0.005, 0, 0, StatList.distanceWalkedStat, 1, active ? step : 0, active ? 0 : step);
        player.setSprinting(true);
        float vanillaSprint = active ? 0 : 0.099999994f * 100 * 0.01f;
        float sprint = active ? 0.05f * 100 * 0.01f : 0;
        player.move("sprint", 0, 0, -1, StatList.distanceWalkedStat, 100, sprint, vanillaSprint);

        player.inBed(true);
        require(player.isPlayerSleeping() && !player.isPlayerFullyAsleep(), "Expected early bed occupancy");
        player.move("bed sprint", 1, 0, 0, StatList.distanceWalkedStat, 100, 0, vanillaSprint);
        player.setSprinting(false);
        player.move("bed walk", 1, 0, 0, StatList.distanceWalkedStat, 100, 0, active ? 0 : 0.01f);
        player.inBed(false);
        player.onGround = false;
        player.move("air", 1, 0.25, 0, StatList.distanceFlownStat, 100, 0, 0);
        player.onGround = true;
        player.ridingEntity = new EntityBoat(player.worldObj);
        player.move("mounted", 1, 0, 0, null, 0, 0, 0);
        player.ridingEntity = null;
    }

    /** A distance statistic alone is not proof of movement. The server can still send a correction. */
    private static void verifyGroundPackets(WorldServer world) throws Exception {
        require(
            world.isAirBlock(X, Y - 1, Z) && world.isAirBlock(X + 1, Y, Z),
            "Packet fixture needs space for floor and wall");
        try {
            require(world.setBlock(X, Y - 1, Z, Blocks.stone, 0, 2), "Cannot place floor");
            require(world.setBlock(X + 1, Y, Z, Blocks.stone, 0, 2), "Cannot place wall");
            SamplePlayer player = new SamplePlayer(world);
            player.setPosition(X + .5, Y, Z + .5);
            player.onGround = true;
            PlayerState state = PlayerStateModule.getOrCreate(player);
            state.setFoodState(5, 6, 0, 0, 0, 0);
            boolean active = FoodStatsBridge.isEnabled();
            NetHandlerPlayServer handler = new NetHandlerPlayServer(
                MinecraftServer.getServer(),
                new NetworkManager(false),
                player) {

                @Override
                public void sendPacket(Packet packet) {
                    if (packet instanceof S08PacketPlayerPosLook) player.corrections++;
                }
            };
            float walk = .01f * 13 * .01f;
            float sprint = .05f * 13 * .01f;
            handler.processPlayer(JumpCostHostCheck.positionPacket(X + .625, Y, Z + .5, true));
            require(player.posX == X + .625 && player.corrections == 0, "Walk was not accepted");
            require(player.calls == 1 && player.recordedDistance == 13, "Walk statistic must round once");
            require(state.getHunger() == (active ? walk : 0), "Walk must charge once");
            player.setSprinting(true);
            handler.processPlayer(JumpCostHostCheck.positionPacket(X + .5, Y, Z + .5, true));
            require(player.posX == X + .5 && player.corrections == 0, "Sprint was not accepted");
            require(player.calls == 2 && player.recordedDistance == 13, "Sprint statistic must round once");
            require(state.getHunger() == (active ? walk + sprint : 0), "Sprint must replace walk");
            require(
                player.food()
                    .getFloat("foodExhaustionLevel") == (active ? 0 : walk + .099999994f * 13 * .01f),
                "Packet exhaustion must follow the selected bridge");

            NBTTagCompound before = state.toNBT();
            handler.processPlayer(JumpCostHostCheck.positionPacket(X + 1.25, Y, Z + .5, true));
            require(player.posX == X + .5 && player.corrections == 1, "Expected a real collision correction");
            require(before.equals(state.toNBT()), "Rolled-back sprint cost hunger: " + state.getHunger());
            require(player.calls == (active ? 2 : 3), "Unexpected statistic after collision");
            handler.processPlayer(JumpCostHostCheck.positionPacket(X + .5, Y, Z + .5, true));
            require(before.equals(state.toNBT()), "Acknowledgement charged the rejected movement");
            player.setSprinting(false);
            handler.processPlayer(JumpCostHostCheck.positionPacket(X + .375, Y, Z + .5, true));
            require(player.posX == X + .375 && player.corrections == 1, "Movement after correction failed");
            require(state.getHunger() == (active ? walk + sprint + walk : 0), "Incorrect cost after correction");
            require(player.calls == (active ? 3 : 4), "Incorrect distance count after correction");
        } finally {
            world.setBlock(X + 1, Y, Z, Blocks.air, 0, 2);
            world.setBlock(X, Y - 1, Z, Blocks.air, 0, 2);
        }
    }

    private static void verifyWaterAndLadder(WorldServer world, SamplePlayer player) {
        boolean active = FoodStatsBridge.isEnabled();
        player.setSprinting(true);
        try {
            require(world.setBlock(X, Y, Z, Blocks.water, 0, 2), "Cannot place shallow water");
            require(player.handleWaterMovement() && !player.isInsideOfMaterial(Material.water), "Expected body water");
            float swim = 0.015f * 30 * 0.01f;
            player.move("swim", 0, 0.4, 0.3, StatList.distanceSwumStat, 30, active ? swim : 0, active ? 0 : swim);
            player.move("vertical surface motion", 0, 0.4, 0, null, 0, 0, 0);

            require(world.setBlock(X, Y + 1, Z, Blocks.water, 0, 2), "Cannot place deep water");
            require(player.handleWaterMovement() && player.isInsideOfMaterial(Material.water), "Expected head water");
            float dive = 0.015f * 50 * 0.01f;
            player.move("dive", 0, 0.4, 0.3, StatList.distanceDoveStat, 50, active ? dive : 0, active ? 0 : dive);

            require(world.setBlock(X, Y + 1, Z, Blocks.air, 0, 2), "Cannot remove head water");
            require(world.setBlock(X, Y, Z - 1, Blocks.stone, 0, 2), "Cannot place ladder support");
            require(world.setBlock(X, Y, Z, Blocks.ladder, 3, 2), "Cannot place ladder");
            require(!player.handleWaterMovement() && player.isOnLadder(), "Expected a dry ladder");
            player.move("up", 1, 0.125, 0, StatList.distanceClimbedStat, 13, active ? 0.0125f : 0, 0);
            player.move("tiny rise", 0, 0.001, 0, StatList.distanceClimbedStat, 0, active ? 0.001f / 10 : 0, 0);
            player.move("down", 1, -0.125, 0, null, 0, 0, 0);
            player.move("ladder sideways", 1, 0, 0, null, 0, 0, 0);
        } finally {
            world.setBlock(X, Y + 1, Z, Blocks.air, 0, 2);
            world.setBlock(X, Y, Z, Blocks.air, 0, 2);
            world.setBlock(X, Y, Z - 1, Blocks.air, 0, 2);
            player.setSprinting(false);
        }
    }

    private static void verifyAuthority(SamplePlayer player, PlayerState state) throws Exception {
        require(state.getOwner() == player, "Fixture must own its attached state");
        state.init(null, player.worldObj);
        try {
            player.move("detached owner", 1, 0, 0, StatList.distanceWalkedStat, 100, 0, 0);
        } finally {
            state.init(player, player.worldObj);
        }
        int dimension = player.dimension;
        try {
            player.dimension = Integer.MAX_VALUE;
            player.move("wrong world", 1, 0, 0, StatList.distanceWalkedStat, 100, 0, 0);
        } finally {
            player.dimension = dimension;
        }
        player.move("invalid rise", 1, Double.NaN, 0, StatList.distanceWalkedStat, 100, 0, 0);
        NBTTagCompound before = state.toNBT();
        // Do not ask vanilla to commit an overflowing stat or touch a live world from another thread.
        MovementCostBridge.charge(player, StatList.distanceWalkedStat, Double.MAX_VALUE, 0, 0);
        MovementCostBridge.charge(player, StatList.distanceWalkedStat, 2.0e7, 0, 2.0e7);
        MovementCostBridge.charge(player, StatList.distanceClimbedStat, 0, Double.POSITIVE_INFINITY, 0);
        require(before.equals(state.toNBT()), "Overflowing distances must not charge hunger");
        FutureTask<Void> task = new FutureTask<>(
            () -> MovementCostBridge.charge(player, StatList.distanceWalkedStat, 1, 0, 0),
            null);
        new Thread(task, "MNE movement authority fixture").start();
        task.get(5, TimeUnit.SECONDS);
        require(before.equals(state.toNBT()), "Off-thread movement charged hunger");
    }

    private static void verifyExemptions(SamplePlayer player, PlayerState state) {
        player.capabilities.isCreativeMode = true;
        player.move("creative", 1, 0, 0, StatList.distanceWalkedStat, 100, 0, 0);
        player.capabilities.isCreativeMode = false;
        player.capabilities.disableDamage = true;
        player.move("invulnerable", 1, 0, 0, StatList.distanceWalkedStat, 100, 0, 0);
        player.capabilities.disableDamage = false;
        player.isDead = true;
        player.move("dead", 1, 0, 0, StatList.distanceWalkedStat, 100, 0, 0);
        player.isDead = false;
        player.setHealth(0);
        player.move("zero health", 1, 0, 0, StatList.distanceWalkedStat, 100, 0, 0);
        player.setHealth(player.getMaxHealth());

        state.setFoodState(5, 4, 39.999f, 1.25f, 0.25f, 0.125f);
        player.move("cap", 1, 0, 0, StatList.distanceWalkedStat, 100, 0.01f, 0);
        require(state.getHunger() == 40.0f, "Hunger must cap at 40");
    }

    /** Observe real statistic calls, including a zero-centimetre climb. Only the protected bed flag is staged. */
    private static final class SamplePlayer extends EntityPlayerMP {

        private int calls;
        private int corrections;
        private StatBase recordedStat;
        private int recordedDistance;

        private SamplePlayer(WorldServer world) {
            super(
                MinecraftServer.getServer(),
                world,
                new GameProfile(UUID.randomUUID(), "MNEMovement"),
                new ItemInWorldManager(world));
        }

        private void inBed(boolean value) {
            sleeping = value;
        }

        // Isolate the real packet's distance and collision checks from the unrelated basal tick.
        @Override
        public void onUpdateEntity() {}

        @Override
        public void addStat(StatBase stat, int amount) {
            super.addStat(stat, amount);
            calls++;
            recordedStat = stat;
            recordedDistance = amount;
        }

        private NBTTagCompound food() {
            NBTTagCompound tag = new NBTTagCompound();
            getFoodStats().writeNBT(tag);
            return tag;
        }

        private void move(String label, double dx, double dy, double dz, StatBase expected, int distance, float hunger,
            float exhaustion) {
            PlayerState state = PlayerStateModule.getOrCreate(this);
            NBTTagCompound expectedState = state.toNBT();
            expectedState.setFloat("hunger", Math.min(40.0f, state.getHunger() + hunger));
            NBTTagCompound expectedFood = food();
            expectedFood.setFloat("foodExhaustionLevel", expectedFood.getFloat("foodExhaustionLevel") + exhaustion);
            calls = 0;
            addMovementStat(dx, dy, dz);
            require(calls == (expected == null ? 0 : 1), label + " unexpected statistic count " + calls);
            if (expected != null) {
                require(recordedStat == expected && recordedDistance == distance, label + " incorrect statistic");
            }
            require(
                expectedState.equals(state.toNBT()),
                label + " expected hunger " + expectedState.getFloat("hunger") + ", got " + state.getHunger());
            require(expectedFood.equals(food()), label + " unexpected vanilla FoodStats change");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
