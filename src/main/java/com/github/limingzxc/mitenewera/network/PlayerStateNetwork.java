package com.github.limingzxc.mitenewera.network;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.pair.PairSnapshots;
import com.github.limingzxc.mitenewera.testing.pair.QueuedSnapshotPair;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

/** Server-authoritative, server-to-client player state channel. */
public final class PlayerStateNetwork {

    // Server thread only. A connection outlives a respawn, while entity IDs can be reused.
    private static final Map<NetHandlerPlayServer, SnapshotPublisher> STREAMS = new WeakHashMap<>();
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

    public static void resetStreams() {
        STREAMS.clear();
    }

    public static void disconnect(EntityPlayerMP player) {
        STREAMS.remove(player.playerNetServerHandler);
    }

    private static SnapshotPublisher stream(NetHandlerPlayServer connection) {
        return STREAMS.computeIfAbsent(connection, ignored -> new SnapshotPublisher());
    }

    /** A handler can exist before it owns a channel, or already point at a respawned player. */
    public static boolean sendTo(EntityPlayerMP player, PlayerState state) {
        NetHandlerPlayServer connection = player.playerNetServerHandler;
        if (connection == null || connection.playerEntity != player || !connection.netManager.isChannelOpen()) {
            return false;
        }
        SnapshotPublisher stream = stream(connection);
        PlayerStateSyncMessage message = new PlayerStateSyncMessage(
            player.getEntityId(),
            player.dimension,
            stream.generation(),
            stream.nextSequence(),
            state.toNBT());
        channel().sendTo(message, player);
        PairSnapshots.sent(player, message);
        return true;
    }

    public static final class SnapshotRequestHandler implements IMessageHandler<SnapshotRequest, IMessage> {

        @Override
        public IMessage onMessage(SnapshotRequest message, MessageContext context) {
            final NetHandlerPlayServer connection = context.getServerHandler();
            final EntityPlayerMP player = connection.playerEntity;
            final Thread callback = Thread.currentThread();
            final long generation = message.generation();
            boolean queued = PlayerStateModule.enqueueServerTask(new Runnable() {

                @Override
                public void run() {
                    if (PairSnapshots.dropFirstRequest(player, generation)) return;
                    QueuedSnapshotPair probe = QueuedSnapshotPair.forConnection(connection);
                    if (probe != null && probe.hold(this, player, generation, STREAMS.containsKey(connection))) return;
                    boolean accepted = player != null && !player.isDead
                        && player.playerNetServerHandler == connection
                        && connection.playerEntity == player
                        && connection.netManager.isChannelOpen()
                        && stream(connection).request(generation, player.worldObj.getTotalWorldTime());
                    boolean sent = false;
                    if (accepted) {
                        PairSnapshots.requested(callback, player, generation);
                        PlayerState state = PlayerStateModule.getOrCreate(player);
                        sent = sendTo(player, state);
                    }
                    if (probe != null) probe.completed(this, accepted, sent, STREAMS.containsKey(connection));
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
