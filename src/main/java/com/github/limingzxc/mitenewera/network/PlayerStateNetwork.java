package com.github.limingzxc.mitenewera.network;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

/** Server-authoritative, server-to-client player state channel. */
public final class PlayerStateNetwork {

    private static final int SYNC_SNAPSHOT = 0;
    private static final int REQUEST_SNAPSHOT = 1;
    private static SimpleNetworkWrapper channel;
    private static boolean serverRegistered;
    private static boolean clientRegistered;

    private PlayerStateNetwork() {}

    public static synchronized SimpleNetworkWrapper createChannel() {
        if (channel == null) channel = NetworkRegistry.INSTANCE.newSimpleChannel("mitenewera_state");
        return channel;
    }

    public static synchronized void registerServerHandlers() {
        if (serverRegistered) return;
        SimpleNetworkWrapper wrapper = createChannel();
        // Each physical side has its own receiving pipeline, but the indexed codec
        // still needs both message classes registered so outbound type-to-id lookup
        // never relies on an unknown class falling back to discriminator zero.
        wrapper.registerMessage(
            RejectClientStateWriteHandler.class,
            PlayerStateSyncMessage.class,
            SYNC_SNAPSHOT,
            Side.SERVER);
        wrapper.registerMessage(SnapshotRequestHandler.class, SnapshotRequest.class, REQUEST_SNAPSHOT, Side.SERVER);
        serverRegistered = true;
    }

    /** Called from ClientProxy; reflection keeps client classes out of common code. */
    @SuppressWarnings("unchecked")
    public static synchronized void registerClientHandler() {
        if (clientRegistered) return;
        try {
            Class<?> handler = Class.forName(
                "com.github.limingzxc.mitenewera.network.client.PlayerStateSyncHandler",
                true,
                PlayerStateNetwork.class.getClassLoader());
            SimpleNetworkWrapper wrapper = createChannel();
            wrapper.registerMessage((Class) handler, PlayerStateSyncMessage.class, SYNC_SNAPSHOT, Side.CLIENT);
            wrapper.registerMessage(
                RejectServerSnapshotRequestHandler.class,
                SnapshotRequest.class,
                REQUEST_SNAPSHOT,
                Side.CLIENT);
            clientRegistered = true;
        } catch (ClassNotFoundException failure) {
            throw new IllegalStateException("Client player-state handler could not be loaded", failure);
        }
    }

    public static SimpleNetworkWrapper channel() {
        if (channel == null) throw new IllegalStateException("Player-state network has not been initialized");
        return channel;
    }

    public static void sendTo(EntityPlayerMP player, PlayerState state) {
        channel().sendTo(new PlayerStateSyncMessage(player.getEntityId(), player.dimension, state.toNBT()), player);
    }

    public static final class SnapshotRequestHandler implements IMessageHandler<SnapshotRequest, IMessage> {

        @Override
        public IMessage onMessage(SnapshotRequest message, MessageContext context) {
            final NetHandlerPlayServer connection = context.getServerHandler();
            final EntityPlayerMP player = connection.playerEntity;
            boolean queued = PlayerStateModule.enqueueServerTask(new Runnable() {

                @Override
                public void run() {
                    if (player != null && !player.isDead
                        && player.playerNetServerHandler == connection
                        && connection.playerEntity == player
                        && connection.netManager.isChannelOpen()
                        && PlayerStateModule.allowSnapshotRequest(player)) {
                        PlayerState state = PlayerStateModule.getOrCreate(player);
                        sendTo(player, state);
                    }
                }
            });
            if (!queued) {
                // A full queue rejects this read-only request. A later client tick
                // retries; no player/world access is performed in this callback.
                return null;
            }
            return null;
        }
    }

    /** Registers the outbound snapshot class on the dedicated server without allowing client writes. */
    public static final class RejectClientStateWriteHandler
        implements IMessageHandler<PlayerStateSyncMessage, IMessage> {

        @Override
        public IMessage onMessage(PlayerStateSyncMessage message, MessageContext context) {
            throw new IllegalArgumentException("Player-state snapshots are server-authoritative");
        }
    }

    /** Registers the outbound request class on the client; requests are only meaningful server-side. */
    public static final class RejectServerSnapshotRequestHandler implements IMessageHandler<SnapshotRequest, IMessage> {

        @Override
        public IMessage onMessage(SnapshotRequest message, MessageContext context) {
            throw new IllegalArgumentException("Snapshot requests are client-to-server messages");
        }
    }
}
