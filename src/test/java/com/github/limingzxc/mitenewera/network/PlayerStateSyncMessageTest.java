package com.github.limingzxc.mitenewera.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.PlayerState;

import cpw.mods.fml.common.network.ByteBufUtils;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class PlayerStateSyncMessageTest {

    @Test
    public void wireRoundTripKeepsStateAndRejectsAnotherEntityOrDimension() {
        NBTTagCompound state = PlayerState.createNewPlayer()
            .toNBT();
        PlayerStateSyncMessage outgoing = new PlayerStateSyncMessage(42, -1, 4294967297L, Long.MAX_VALUE, state);
        ByteBuf buffer = Unpooled.buffer();
        try {
            outgoing.toBytes(buffer);
            assertEquals(42, buffer.getInt(0));
            assertEquals(-1, buffer.getInt(4));
            assertEquals(4294967297L, buffer.getLong(8));
            assertEquals(Long.MAX_VALUE, buffer.getLong(16));
            PlayerStateSyncMessage incoming = new PlayerStateSyncMessage();
            incoming.fromBytes(buffer);
            assertEquals(4294967297L, incoming.generation());
            assertEquals(Long.MAX_VALUE, incoming.sequence());
            assertEquals(state, incoming.getState());
            assertTrue(incoming.targets(42, -1));
            assertFalse(incoming.targets(43, -1));
            assertFalse(incoming.targets(42, 0));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void snapshotsOwnBothTheirInputAndReturnedTags() {
        NBTTagCompound state = PlayerState.createNewPlayer()
            .toNBT();
        PlayerStateSyncMessage message = new PlayerStateSyncMessage(42, 0, state);
        state.setInteger("nutrition", 0);
        message.getState()
            .setInteger("nutrition", 1);
        assertEquals(
            6,
            message.getState()
                .getInteger("nutrition"));
    }

    @Test(expected = IllegalStateException.class)
    public void emptyMessageCannotBeWrittenAsAValidSnapshot() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            new PlayerStateSyncMessage().toBytes(buffer);
        } finally {
            buffer.release();
        }
    }

    @Test
    public void initialPushHasNoClientGenerationAndStartsAtOne() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            new PlayerStateSyncMessage(42, 0, new NBTTagCompound()).toBytes(buffer);
            PlayerStateSyncMessage incoming = new PlayerStateSyncMessage();
            incoming.fromBytes(buffer);
            assertEquals(0, incoming.generation());
            assertEquals(1, incoming.sequence());
        } finally {
            buffer.release();
        }
    }

    @Test
    public void invalidOrderCannotBeConstructedOrReplaceAnExistingSnapshot() {
        NBTTagCompound state = new NBTTagCompound();
        state.setInteger("nutrition", 6);
        PlayerStateSyncMessage snapshot = new PlayerStateSyncMessage(42, 0, 7L, 11L, state);
        for (long[] invalid : new long[][] { { -1, 3 }, { 1, 0 }, { 2, -1 } }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> new PlayerStateSyncMessage(99, -1, invalid[0], invalid[1], state));
            ByteBuf buffer = Unpooled.buffer();
            try {
                buffer.writeInt(99);
                buffer.writeInt(-1);
                buffer.writeLong(invalid[0]);
                buffer.writeLong(invalid[1]);
                ByteBufUtils.writeTag(buffer, new NBTTagCompound());
                assertThrows(IllegalArgumentException.class, () -> snapshot.fromBytes(buffer));
                assertTrue(snapshot.targets(42, 0));
                assertEquals(7L, snapshot.generation());
                assertEquals(11L, snapshot.sequence());
                assertEquals(state, snapshot.getState());
            } finally {
                buffer.release();
            }
        }
    }

    @Test
    public void malformedSnapshotEnvelopeCannotReplaceAnExistingSnapshot() {
        NBTTagCompound state = PlayerState.createNewPlayer()
            .toNBT();
        PlayerStateSyncMessage snapshot = new PlayerStateSyncMessage(42, 0, 7L, 11L, state);
        for (int malformedCase = 0; malformedCase < 3; malformedCase++) {
            ByteBuf buffer = Unpooled.buffer();
            try {
                buffer.writeInt(99);
                buffer.writeInt(-1);
                buffer.writeLong(8L);
                if (malformedCase != 0) {
                    buffer.writeLong(12L);
                    ByteBufUtils.writeTag(buffer, malformedCase == 1 ? null : new NBTTagCompound());
                    if (malformedCase == 2) buffer.writeByte(1);
                }
                try {
                    snapshot.fromBytes(buffer);
                    fail("Truncated, absent-state and trailing-payload snapshots must fail");
                } catch (IndexOutOfBoundsException | IllegalArgumentException expected) {
                    assertTrue(snapshot.targets(42, 0));
                    assertEquals(7L, snapshot.generation());
                    assertEquals(11L, snapshot.sequence());
                    assertEquals(state, snapshot.getState());
                }
            } finally {
                buffer.release();
            }
        }
    }
}
