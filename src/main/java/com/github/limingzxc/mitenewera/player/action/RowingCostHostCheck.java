package com.github.limingzxc.mitenewera.player.action;

import java.io.IOException;
import java.util.UUID;

import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C0CPacketInput;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import io.netty.buffer.Unpooled;

/** SURV-021. Run the real boat physics above build height without spawning any entities or changing blocks. */
public final class RowingCostHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B06-07-rowing-costs";
    }

    @Override
    public void verify(HostTestContext context) throws IOException {
        require(
            context.getWorld() instanceof WorldServer && FoodStatsBridge.isEnabled(),
            "Rowing needs B07 on a server");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            world.func_73046_m(),
            world,
            new GameProfile(UUID.randomUUID(), "MNERowing"),
            new ItemInWorldManager(world));
        NetHandlerPlayServer handler = new NetHandlerPlayServer(
            world.func_73046_m(),
            new NetworkManager(false),
            player) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        EntityBoat boat = new EntityBoat(world);
        boat.setPosition(8, 300, 8);
        player.setPosition(8, 300, 8);
        player.mountEntity(boat);
        require(player.ridingEntity == boat && boat.riddenByEntity == player, "Player failed to mount");
        player.onGround = true;
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(5, 4, 0, 1.25f, .25f, .125f);
        player.addExhaustion(.125f);
        NBTTagCompound food = food(player);

        // Several C0C packets update the controls before the first physics step.
        handler.processInput(input(-1));
        handler.processInput(input(.5f));
        handler.processInput(input(.5f));
        player.addMovementStat(1, 0, 0);
        require(player.moveForward == .5f && state.getHunger() == 0, "Input or mounted walking charged hunger");
        step(boat, state, .005f, "half forward");
        require(boat.motionZ > 0, "Forward input did not propel the boat");
        step(boat, state, .005f, "held input without another packet");
        player.setEntityActionState(0, -.5f, false, false);
        step(boat, state, .005f, "half reverse");
        player.setEntityActionState(0, -1, false, false);
        step(boat, state, .01f, "full reverse");
        player.setEntityActionState(1, 0, false, false);
        step(boat, state, 0, "steering without forward input");

        // Forge retains the last valid input, here zero. Never feed non-finite motion into physics.
        for (float value : new float[] { Float.NaN, Float.POSITIVE_INFINITY, -1.25f, 1.25f }) {
            handler.processInput(input(value));
            require(player.moveForward == 0, "Host accepted invalid input");
        }
        step(boat, state, 0, "invalid input after stop");
        player.moveForward = 1.25f;
        step(boat, state, 0, "out-of-range forward field");
        player.moveForward = -1.25f;
        step(boat, state, 0, "out-of-range reverse field");
        player.setEntityActionState(0, 1, false, false);
        step(boat, state, .01f, "full forward");

        player.capabilities.isCreativeMode = true;
        step(boat, state, 0, "creative");
        player.capabilities.isCreativeMode = false;
        player.capabilities.disableDamage = true;
        step(boat, state, 0, "invulnerable");
        player.capabilities.disableDamage = false;
        player.setHealth(0);
        step(boat, state, 0, "zero health");
        player.setHealth(player.getMaxHealth());
        int dimension = player.dimension;
        player.dimension = Integer.MAX_VALUE;
        step(boat, state, 0, "wrong dimension");
        player.dimension = dimension;
        String enabled = System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
        try {
            step(boat, state, 0, "bridge disabled");
        } finally {
            if (enabled == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, enabled);
        }
        step(boat, state, .01f, "bridge restored");

        player.mountEntity(null);
        require(boat.riddenByEntity == null && player.ridingEntity == null, "Failed to dismount");
        handler.processInput(input(-1));
        step(boat, state, 0, "empty boat");
        player.moveForward = 1;
        boat.riddenByEntity = player;
        step(boat, state, 0, "stale passenger without reverse link");
        EntityCow cow = new EntityCow(world);
        cow.mountEntity(boat);
        cow.moveForward = 1;
        step(boat, state, 0, "non-player passenger");
        cow.mountEntity(null);
        player.mountEntity(boat);
        player.setEntityActionState(0, 1, false, false);
        boat.setDead();
        step(boat, state, 0, "dead boat");
        require(food.equals(food(player)), "Rowing changed vanilla FoodStats");
    }

    private static C0CPacketInput input(float forward) throws IOException {
        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
        try {
            buffer.writeFloat(0);
            buffer.writeFloat(forward);
            buffer.writeBoolean(false);
            buffer.writeBoolean(false);
            C0CPacketInput packet = new C0CPacketInput();
            packet.readPacketData(buffer);
            return packet;
        } finally {
            buffer.release();
        }
    }

    private static void step(EntityBoat boat, PlayerState state, float delta, String label) {
        NBTTagCompound expected = state.toNBT();
        expected.setFloat("hunger", Math.min(40f, state.getHunger() + delta));
        boat.onUpdate();
        require(
            expected.equals(state.toNBT()),
            label + " expected hunger " + expected.getFloat("hunger") + ", got " + state.getHunger());
    }

    private static NBTTagCompound food(EntityPlayerMP player) {
        NBTTagCompound food = new NBTTagCompound();
        player.getFoodStats()
            .writeNBT(food);
        return food;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
