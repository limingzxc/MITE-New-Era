package com.github.limingzxc.mitenewera.player.action;

import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.network.handshake.NetworkDispatcher;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

/** Exercises the real transformed EntityLivingBase movement and sprint methods on a dedicated server. */
public final class PlayerEnergyMovementHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B06-09-empty-food-movement";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        if (!(context.getWorld() instanceof WorldServer)) {
            throw new AssertionError("A real dedicated-server world is required");
        }
        WorldServer world = (WorldServer) context.getWorld();
        verifySnapshots(createPlayer(world));
        EntityPlayerMP player = createPlayer(world);
        PlayerState state = PlayerStateModule.getOrCreate(player);

        state.setFoodState(0, 1, 0, 0, 0, 0);
        player.setPosition(16, 120, 16);
        player.noClip = true;
        player.onLivingUpdate();
        float baseWalkSpeed = player.capabilities.getWalkSpeed();
        require(close(player.getAIMoveSpeed(), baseWalkSpeed), "Nutrition alone must preserve walk speed");
        require(baseWalkSpeed > 0.0f, "The fixture player must have positive ground movement speed");
        state.setFoodState(1, 0, 0, 0, 0, 0);
        player.onLivingUpdate();
        require(close(player.getAIMoveSpeed(), baseWalkSpeed), "Positive satiation must preserve ground speed");
        state.setFoodState(0, 0, 0, 0, 0, 0);
        player.onLivingUpdate();
        player.onLivingUpdate();
        require(close(player.jumpMovementFactor, .015f), "Repeated ticks must apply the air penalty only once");
        require(close(player.capabilities.getWalkSpeed(), baseWalkSpeed), "Never mutate the persisted walk speed");
        require(
            close(
                (float) player.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                    .getBaseValue(),
                baseWalkSpeed * 0.75f),
            "Satiation and nutrition both empty must scale ground speed by 0.75");

        float normalAir = airMovement(world, false);
        float emptyAir = airMovement(world, true);
        require(normalAir > 0.0f, "The airborne movement fixture must move");
        require(
            close(emptyAir, normalAir * 0.75f),
            "Empty food energy must scale airborne control by 0.75 without changing the stored field");

        state.setFoodState(0, 1, 0, 0, 0, 0);
        player.setSprinting(true);
        require(player.isSprinting(), "Positive nutrition must allow sprinting with zero satiation");
        state.setFoodState(0, 0, 0, 0, 0, 0);
        require(!player.isSprinting(), "Energy loss must stop active sprinting");
        player.setSprinting(true);
        require(!player.isSprinting(), "The server must reject sprinting when both energy stores are empty");
        player.capabilities.allowFlying = true;
        player.setSprinting(true);
        require(player.isSprinting(), "Flight permission must bypass the empty-energy sprint gate");
    }

    // Capture the actual SimpleNetworkWrapper output at the FML dispatcher without opening a socket.
    private static void verifySnapshots(EntityPlayerMP player) throws Exception {
        NetworkManager manager = new NetworkManager(false);
        EmbeddedChannel channel = new EmbeddedChannel(manager);
        MinecraftServer server = MinecraftServer.getServer();
        NetHandlerPlayServer handler = new NetHandlerPlayServer(server, manager, player);
        PlayerState client = PlayerState.createNewPlayer();
        int[] sent = { 0 };
        channel.attr(NetworkDispatcher.FML_DISPATCHER)
            .set(new NetworkDispatcher(manager, server.getConfigurationManager()) {

                @Override
                public void sendProxy(FMLProxyPacket packet) {
                    ByteBuf payload = packet.payload();
                    try {
                        require(payload.readByte() == 0, "Expected A03 state snapshot");
                        PlayerStateSyncMessage message = new PlayerStateSyncMessage();
                        message.fromBytes(payload);
                        require(message.targets(player.getEntityId(), player.dimension), "Wrong snapshot recipient");
                        client.applySnapshot(message.getState());
                        sent[0]++;
                    } finally {
                        payload.release();
                    }
                }
            });
        PacketBuffer data = new PacketBuffer(Unpooled.buffer());
        try {
            PlayerState state = PlayerStateModule.get(player);
            state.setFoodState(0, 1, 3.999f, 0, 0, 0);
            require(sent[0] == 0, "No snapshot while energy remains available");
            data.writeInt(player.getEntityId())
                .writeByte(4)
                .writeInt(0);
            C0BPacketEntityAction sprint = new C0BPacketEntityAction();
            sprint.readPacketData(data);
            handler.processEntityAction(sprint);
            require(player.isSprinting(), "Nutrition alone allows the sprint request");
            player.getFoodStats()
                .onUpdate(player);
            require(
                sent[0] == 1 && client.usesServerFoodEnergy() && !client.hasFoodEnergy(),
                "The final metabolism exchange must publish one empty snapshot");
            handler.processEntityAction(sprint);
            require(!player.isSprinting(), "Cannot restart by repeating C0B while empty");
            player.getFoodStats()
                .onUpdate(player);
            require(sent[0] == 1, "An empty tick must not publish another snapshot");
            state.setFoodState(1, 0, 0, 0, 0, 0);
            require(sent[0] == 2 && client.hasFoodEnergy(), "Restoring food must publish exactly once");
        } finally {
            data.release();
            channel.finish();
        }
    }

    private static float airMovement(WorldServer world, boolean empty) {
        EntityPlayerMP player = createPlayer(world);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.setFoodState(empty ? 0 : 1, empty ? 0 : 1, 0, 0, 0, 0);
        player.setPosition(16.0, 120.0, 16.0);
        player.noClip = true;
        player.onGround = false;
        player.rotationYaw = 0.0f;
        player.onLivingUpdate();
        float factor = player.jumpMovementFactor;
        player.motionX = player.motionZ = 0;
        player.onGround = false;
        player.moveEntityWithHeading(0.0f, 1.0f);
        require(player.jumpMovementFactor == factor, "Air movement must not mutate the shared movement factor");
        return (float) Math.sqrt(player.motionX * player.motionX + player.motionZ * player.motionZ);
    }

    private static EntityPlayerMP createPlayer(WorldServer world) {
        return new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEFoodMove"),
            new ItemInWorldManager(world));
    }

    private static boolean close(float actual, float expected) {
        return Math.abs(actual - expected) < 0.00001f;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
