package com.github.limingzxc.mitenewera.player.action;

import java.io.IOException;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C03PacketPlayer;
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

import io.netty.buffer.Unpooled;

/** Exercises the real 1.7.10 packet handler and player jump path on the owning server thread. */
public final class JumpCostHostCheck implements HostRuleCheck {

    private static final int X = 5;
    private static final int Y = 249;
    private static final int Z = 5;

    @Override
    public String id() {
        return "B06-03-server-jump-costs";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        require(context.getWorld() instanceof WorldServer, "Jump checks require a real server world");
        require(FoodStatsBridge.isEnabled(), "Enable the FoodStats bridge to run jump checks");
        WorldServer world = (WorldServer) context.getWorld();
        require(
            world.getBlock(X, Y, Z) == Blocks.air && world.getBlock(X, Y + 1, Z) == Blocks.air,
            "Jump fixture needs two empty cells");

        Block oldFloor = world.getBlock(X, Y - 1, Z);
        int oldFloorMetadata = world.getBlockMetadata(X, Y - 1, Z);
        boolean placedFloor = oldFloor == Blocks.air;
        if (placedFloor) require(world.setBlock(X, Y - 1, Z, Blocks.stone, 0, 2), "Cannot place jump fixture floor");
        else require(
            oldFloor.getMaterial()
                .blocksMovement(),
            "Jump fixture needs a solid floor");

        String previousProperty = System.getProperty(FoodStatsBridge.ENABLE_PROPERTY);
        SamplePlayer player = new SamplePlayer(world);
        try {
            player.setPosition(X + 0.5, Y, Z + 0.5);
            player.onGround = true;
            PlayerState state = PlayerStateModule.getOrCreate(player);
            state.setFoodState(5, 4, 0.0f, 1.25f, 0.25f, 0.125f);
            player.addExhaustion(0.125f);

            NetHandlerPlayServer handler = new NetHandlerPlayServer(
                MinecraftServer.getServer(),
                new NetworkManager(false),
                player);
            float exhaustion = player.food()
                .getFloat("foodExhaustionLevel");

            float hunger = state.getHunger();
            processRise(handler, player, 0.42, false);
            require(state.getHunger() == hunger + 0.2f, "Grounded ordinary jump must add 0.2 hunger");
            require(player.jumpCalls == 1, "Ordinary jump branch must call EntityPlayer.jump once");
            require(
                player.food()
                    .getFloat("foodExhaustionLevel") == exhaustion,
                "Packet jump must replace native exhaustion");

            hunger = state.getHunger();
            player.setSprinting(true);
            player.onGround = true;
            processRise(handler, player, 0.42, false);
            require(state.getHunger() == hunger + 0.8f, "Grounded sprint jump must add 0.8 hunger");
            require(player.jumpCalls == 2, "Sprint jump branch must call EntityPlayer.jump once");
            require(
                player.food()
                    .getFloat("foodExhaustionLevel") == exhaustion,
                "Sprint jump must replace native exhaustion");

            hunger = state.getHunger();
            player.setSprinting(false);
            player.onGround = false;
            processRise(handler, player, 0.1, false);
            require(state.getHunger() == hunger, "Airborne rise must not be treated as a new jump");
            require(player.jumpCalls == 2, "Airborne rise must not call EntityPlayer.jump");

            player.onGround = true;
            processRise(handler, player, 0.0, false);
            require(state.getHunger() == hunger, "Zero-rise packet must not charge a jump");
            require(player.jumpCalls == 2, "Zero-rise packet must not call EntityPlayer.jump");

            player.capabilities.isCreativeMode = true;
            player.onGround = true;
            processRise(handler, player, 0.42, false);
            require(state.getHunger() == hunger, "Creative jump must not add project hunger");
            require(
                player.food()
                    .getFloat("foodExhaustionLevel") == exhaustion,
                "Creative packet jump must not leak native exhaustion");
            require(player.jumpCalls == 3, "Creative packet must retain the native jump action");
            player.capabilities.isCreativeMode = false;

            player.capabilities.disableDamage = true;
            player.onGround = true;
            processRise(handler, player, 0.42, false);
            require(state.getHunger() == hunger && player.jumpCalls == 4, "Invulnerable packet jump must be free");
            player.capabilities.disableDamage = false;
            player.jump();
            require(state.getHunger() == hunger && player.jumpCalls == 5, "Non-packet jump must use vanilla");
            exhaustion += 0.2f;
            require(
                player.food()
                    .getFloat("foodExhaustionLevel") == exhaustion,
                "Jump replacement must end with its packet");

            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            player.onGround = true;
            processRise(handler, player, 0.42, false);
            require(state.getHunger() == hunger, "Disabled bridge must leave project hunger unchanged");
            require(player.jumpCalls == 6, "Disabled bridge must keep the native jump call");
            require(
                player.food()
                    .getFloat("foodExhaustionLevel") == exhaustion + 0.2f,
                "Disabled bridge must preserve native ordinary-jump exhaustion");
        } finally {
            if (previousProperty == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previousProperty);
            player.motionY = 0.0;
            player.onGround = true;
            if (placedFloor) world.setBlock(X, Y - 1, Z, Blocks.air, 0, 2);
            else world.setBlock(X, Y - 1, Z, oldFloor, oldFloorMetadata, 2);
        }
    }

    private static void processRise(NetHandlerPlayServer handler, SamplePlayer player, double rise, boolean onGround)
        throws IOException {
        C03PacketPlayer.C04PacketPlayerPosition packet = positionPacket(
            player.posX,
            player.posY + rise,
            player.posZ,
            onGround);
        handler.processPlayer(packet);
    }

    static C03PacketPlayer.C04PacketPlayerPosition positionPacket(double x, double y, double z, boolean onGround)
        throws IOException {
        PacketBuffer data = new PacketBuffer(Unpooled.buffer());
        try {
            data.writeDouble(x);
            data.writeDouble(y);
            data.writeDouble(y + 1.62);
            data.writeDouble(z);
            data.writeByte(onGround ? 1 : 0);
            C03PacketPlayer.C04PacketPlayerPosition packet = new C03PacketPlayer.C04PacketPlayerPosition();
            packet.readPacketData(data);
            return packet;
        } finally {
            data.release();
        }
    }

    private static final class SamplePlayer extends EntityPlayerMP {

        private int jumpCalls;

        private SamplePlayer(WorldServer world) {
            super(
                MinecraftServer.getServer(),
                world,
                new GameProfile(UUID.randomUUID(), "MNEJumpCost"),
                new ItemInWorldManager(world));
        }

        @Override
        public void addStat(StatBase stat, int amount) {
            super.addStat(stat, amount);
            if (stat == StatList.jumpStat) jumpCalls++;
        }

        @Override
        public void onUpdateEntity() {}

        private NBTTagCompound food() {
            NBTTagCompound tag = new NBTTagCompound();
            getFoodStats().writeNBT(tag);
            return tag;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
