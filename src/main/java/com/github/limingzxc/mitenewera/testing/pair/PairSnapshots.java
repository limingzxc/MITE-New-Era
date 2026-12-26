package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.network.SnapshotRequest;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

/** A03-01. Observations are local to each dedicated test process, never exchanged through markers. */
public final class PairSnapshots {

    private static final boolean ENABLED = Boolean.getBoolean("mitenewera.enableHostTests")
        && System.getProperty("mitenewera.pairTest") != null
        && "default".equals(System.getProperty("mitenewera.pairScenario"));
    private static final long PROBE = Long.MAX_VALUE;
    private static Thread gameThread;
    private static String callbackName;
    private static boolean wrongThread;
    private static boolean wrongProbe;
    private static PlayerStateSyncMessage latest;
    private static PlayerStateSyncMessage saved;
    private static long generation;
    private static long previous;
    private static int probes;
    private static int duplicates;
    private static int requests;

    private static final boolean FIRST_ROUND = ENABLED && !java.nio.file.Files
        .isRegularFile(java.nio.file.Paths.get(System.getProperty("mitenewera.pairDir"), "round1.ok"));
    private static final boolean OBSERVE_RETRY = FIRST_ROUND && "A".equals(System.getProperty("mitenewera.pairTest"));
    private static final RetryObservation RETRY = new RetryObservation();
    private static long dropped;
    private static boolean retried;

    /** Simulate one lost request before publisher admission, only in the isolated first round. */
    public static boolean dropFirstRequest(EntityPlayerMP player, long echo) {
        if (!FIRST_ROUND || player == null || !"MNEA".equals(player.getCommandSenderName())) return false;
        if (dropped == 0) {
            dropped = echo;
            return true;
        }
        return false;
    }

    static boolean retryAccepted() {
        return retried;
    }

    private PairSnapshots() {}

    static long currentGeneration() {
        return generation;
    }

    public static void clientTick(EntityPlayer player, SnapshotRequest request) {
        if (OBSERVE_RETRY) RETRY.tick(player, request == null ? 0 : request.generation());
    }

    static String retryEvidence() {
        return RETRY.evidence();
    }

    private static void observeThread(Thread callback) {
        if (gameThread != null && gameThread != Thread.currentThread()) wrongThread = true;
        gameThread = Thread.currentThread();
        callbackName = callback.getName();
    }

    public static void requested(Thread callback, EntityPlayerMP player, long echo) {
        if (!ENABLED || !"MNEA".equals(player.getCommandSenderName())) return;
        observeThread(callback);
        if (requests == 0 && dropped > 0 && echo == dropped) retried = true;
        requests++;
        generation = echo;
    }

    public static void sent(EntityPlayerMP player, PlayerStateSyncMessage message) {
        if (ENABLED && "MNEA".equals(player.getCommandSenderName())) latest = message;
    }

    public static void received(Thread callback, EntityPlayer player, PlayerStateSyncMessage message, boolean applied) {
        if (!ENABLED) return;
        observeThread(callback);
        if (message.sequence() == PROBE) {
            if (applied || !message.targets(player.getEntityId(), player.dimension)
                || message.generation() >= generation
                || message.generation() == 0) {
                wrongProbe = true;
            }
            probes++;
        } else if (latest != null && message.sequence() == latest.sequence()
            && message.generation() == latest.generation()
            && message.targets(player.getEntityId(), player.dimension)) {
                if (applied) wrongProbe = true;
                duplicates++;
            }
        if (applied) {
            if (OBSERVE_RETRY) RETRY.applied(player, message.generation());
            generation = message.generation();
            latest = message;
        }
    }

    static String threadEvidence() {
        if (wrongThread || gameThread != Thread.currentThread() || generation <= 0 || wrongProbe)
            throw new AssertionError("Snapshot handling did not match the tick thread or accepted a stale packet");
        return "callback=" + callbackName + " tick=" + gameThread.getName() + " generation=" + generation;
    }

    static void remember(EntityPlayerMP player) {
        threadEvidence();
        if (latest == null || !latest.targets(player.getEntityId(), 0) || latest.generation() != generation)
            throw new AssertionError("Missing current overworld snapshot");
        saved = latest;
    }

    static String replay(EntityPlayerMP player) {
        if (saved == null || !saved.targets(player.getEntityId(), player.dimension)
            || !latest.targets(player.getEntityId(), player.dimension)
            || latest.generation() != generation
            || saved.generation() >= generation
            || requests < 4) throw new AssertionError("Expected a new generation with the same ID and dimension");
        // Reuse real old state with an otherwise winning sequence, then repeat the current packet exactly.
        PlayerStateNetwork.channel()
            .sendTo(
                new PlayerStateSyncMessage(
                    player.getEntityId(),
                    player.dimension,
                    saved.generation(),
                    PROBE,
                    saved.getState()),
                player);
        PlayerStateNetwork.channel()
            .sendTo(latest, player);
        return threadEvidence() + " old=" + saved.generation() + " currentSequence=" + latest.sequence();
    }

    static void checkRebind(EntityPlayerMP original, EntityPlayerMP replacement) {
        if (original == replacement || original.getEntityId() != replacement.getEntityId()
            || original.playerNetServerHandler != replacement.playerNetServerHandler
            || original.playerNetServerHandler.playerEntity != replacement
            || !replacement.playerNetServerHandler.netManager.isChannelOpen()
            || PlayerStateNetwork.sendTo(original, PlayerStateModule.get(original))) {
            throw new AssertionError("Expected an open connection rebound away from the old player");
        }
    }

    static String rejection(int expected, boolean a) {
        if (a && (probes < expected || duplicates < expected)) return null;
        if (probes != (a ? expected : 0) || duplicates != probes || (a && generation <= previous))
            throw new AssertionError("Replay counts or recipient changed");
        previous = generation;
        return threadEvidence() + " priorGenerationRejected=" + probes + " duplicateRejected=" + duplicates;
    }
}
