package com.github.limingzxc.mitenewera.testing.pair;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** A03-01. Suspend one real request at its first server queue drain, then resume on the same queue. */
public final class QueuedSnapshotPair implements HostRuleCheck {

    static final String HELD = "1-server-REQUEST_HELD.txt";
    private static final String CHECKED = "1-server-REQUEST_REJECTED.txt";
    private static QueuedSnapshotPair active;

    private final Path directory;
    private final Thread owner = Thread.currentThread();
    private final EntityPlayerMP original;
    private final NetHandlerPlayServer connection;
    private final long generation;
    private Runnable task;
    private boolean marked;
    private boolean released;
    private int executions;
    private boolean rejected;

    private QueuedSnapshotPair(Path directory, EntityPlayerMP original) {
        this.directory = directory;
        this.original = original;
        connection = original.playerNetServerHandler;
        generation = PairSnapshots.currentGeneration();
    }

    static QueuedSnapshotPair arm(Path directory, EntityPlayerMP original) {
        if (active != null || !"MNEA".equals(original.getCommandSenderName())
            || !Boolean.getBoolean("mitenewera.enableHostTests")
            || !"server".equals(System.getProperty("mitenewera.pairTest"))
            || !"default".equals(System.getProperty("mitenewera.pairScenario"))
            || Files.exists(directory.resolve("round1.ok"))) {
            throw new AssertionError("Expected default first-round server and A");
        }
        active = new QueuedSnapshotPair(directory, original);
        return active;
    }

    public static QueuedSnapshotPair forConnection(NetHandlerPlayServer candidate) {
        return active != null && active.connection == candidate ? active : null;
    }

    /** Called only on the server thread, before any connection checks or stream creation. */
    public boolean hold(Runnable request, EntityPlayerMP player, long echo, boolean streamPresent) {
        if (Thread.currentThread() != owner || player != original || echo != generation || generation <= 0) {
            throw new AssertionError("Unexpected queued snapshot identity or thread");
        }
        if (task == null) {
            if (!streamPresent || !connection.netManager.isChannelOpen()
                || connection.playerEntity != original
                || original.isDead) throw new AssertionError("A was already offline before the first drain");
            task = request;
            return true;
        }
        if (!released || task != request || connection.netManager.isChannelOpen() || streamPresent) {
            throw new AssertionError("Expected original task on closed connection with its stream removed");
        }
        return false;
    }

    void confirmHeld() throws IOException {
        if (marked || task == null) return;
        write(HELD, "A generation=" + generation + " open=true stream=true thread=" + owner.getName());
        marked = true;
    }

    boolean afterReconnect(EntityPlayerMP current) throws IOException {
        if (!marked || current == original
            || current.playerNetServerHandler == connection
            || connection.netManager.isChannelOpen()
            || !current.playerNetServerHandler.netManager.isChannelOpen()
            || PairSnapshots.currentGeneration() <= generation) {
            throw new AssertionError("Expected a new connection and generation before resuming the old request");
        }
        if (!released) {
            released = true;
            if (!PlayerStateModule.enqueueServerTask(task)) throw new AssertionError("Could not resume old task");
            return false;
        }
        if (!rejected) return false;
        write(
            CHECKED,
            "oldGeneration=" + generation
                + " newGeneration="
                + PairSnapshots.currentGeneration()
                + " oldOpen=false executions="
                + executions
                + " accepted=false sent=false stream=false thread="
                + owner.getName());
        return true;
    }

    public void completed(Runnable request, boolean accepted, boolean sent, boolean streamPresent) {
        if (request != task || ++executions != 1 || accepted || sent || streamPresent) {
            throw new AssertionError(
                "Unexpected old request result: accepted=" + accepted
                    + " sent="
                    + sent
                    + " stream="
                    + streamPresent
                    + " executions="
                    + executions);
        }
        rejected = true;
    }

    private void write(String name, String text) throws IOException {
        Files.write(directory.resolve(name), text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
    }

    @Override
    public String id() {
        return "A03-01-queued-disconnect";
    }

    @Override
    public void verify(HostTestContext context) {
        if (!rejected || executions != 1
            || !Files.isRegularFile(directory.resolve(HELD))
            || !Files.isRegularFile(directory.resolve(CHECKED)))
            throw new AssertionError("Missing old request evidence");
        active = null;
    }
}
