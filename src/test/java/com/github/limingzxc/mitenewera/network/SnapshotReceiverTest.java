package com.github.limingzxc.mitenewera.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

public class SnapshotReceiverTest {

    private final SnapshotReceiver receiver = new SnapshotReceiver();
    private final Object connection = new Object();
    private final Object player = new String("same id");
    private int commits;

    private static PlayerStateSyncMessage packet(long generation, long sequence) {
        return new PlayerStateSyncMessage(9, 0, generation, sequence, new NBTTagCompound());
    }

    private boolean apply(Object local, long generation, long sequence) {
        return receiver.apply(connection, local, 9, 0, packet(generation, sequence), () -> commits++);
    }

    @Test
    public void replacingAnEqualPlayerRejectsOldPacketsBeforeAndAfterEndTick() {
        assertFalse(apply(player, 0, 1));
        long first = receiver.tick(connection, player, 9, 0)
            .generation();
        assertFalse(apply(player, 0, 99));
        assertTrue(apply(player, first, 1));
        Object replacement = new String("same id");
        assertFalse(apply(replacement, first, 2));
        long next = receiver.tick(connection, replacement, 9, 0)
            .generation();
        assertTrue(next > first);
        assertFalse(apply(replacement, first, Long.MAX_VALUE));
        assertFalse(apply(player, next, 3));
        for (int i = 1; i < 20; i++) assertNull(receiver.tick(connection, replacement, 9, 0));
        assertEquals(
            next,
            receiver.tick(connection, replacement, 9, 0)
                .generation());
        assertTrue(apply(replacement, next, 4));
        for (int i = 0; i < 41; i++) assertNull(receiver.tick(connection, replacement, 9, 0));
        assertEquals(2, commits);
    }

    @Test
    public void wrongTargetsFutureEchoDuplicateAndReverseOrderNeverCommit() {
        long gen = receiver.tick(connection, player, 9, 0)
            .generation();
        assertFalse(apply(player, gen + 1, 5));
        assertFalse(receiver.apply(new Object(), player, 9, 0, packet(gen, 5), () -> fail()));
        assertFalse(receiver.apply(connection, player, 8, 0, packet(gen, 5), () -> fail()));
        assertFalse(receiver.apply(connection, player, 9, -1, packet(gen, 5), () -> fail()));
        assertFalse(
            receiver.apply(
                connection,
                player,
                9,
                0,
                new PlayerStateSyncMessage(8, 0, gen, 5, new NBTTagCompound()),
                () -> fail()));
        assertTrue(apply(player, gen, 3));
        assertFalse(apply(player, gen, 3));
        assertFalse(apply(player, gen, 2));
        assertTrue(apply(player, gen, 7));
        assertEquals(2, commits);
    }

    @Test
    public void transferRoundTripDisconnectAndChangedConnectionRequireFreshEchoes() {
        long gen = receiver.tick(connection, player, 9, 0)
            .generation();
        assertTrue(
            receiver.tick(connection, player, 9, -1)
                .generation() > gen);
        long back = receiver.tick(connection, player, 9, 0)
            .generation();
        assertFalse(apply(player, gen, 200));
        assertTrue(apply(player, back, 201));
        receiver.disconnect();
        assertFalse(apply(player, back, 202));
        long again = receiver.tick(connection, player, 9, 0)
            .generation();
        assertTrue(again > back);
        assertTrue(
            receiver.tick(new Object(), player, 9, 0)
                .generation() > again);
        assertFalse(apply(player, again, 203));
        assertEquals(1, commits);
    }

    @Test
    public void failedReadDoesNotAcknowledgeOrAdvanceTheSequence() {
        long gen = receiver.tick(connection, player, 9, 0)
            .generation();
        try {
            receiver.apply(connection, player, 9, 0, packet(gen, 42), () -> { throw new IllegalArgumentException(); });
            fail();
        } catch (IllegalArgumentException expected) {
            for (int i = 1; i < 20; i++) assertNull(receiver.tick(connection, player, 9, 0));
            assertEquals(
                gen,
                receiver.tick(connection, player, 9, 0)
                    .generation());
            assertTrue(apply(player, gen, 42));
        }
    }
}
