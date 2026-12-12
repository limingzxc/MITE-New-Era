package com.github.limingzxc.mitenewera.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
        PlayerStateSyncMessage outgoing = new PlayerStateSyncMessage(42, -1, state);
        ByteBuf buffer = Unpooled.buffer();
        try {
            outgoing.toBytes(buffer);
            PlayerStateSyncMessage incoming = new PlayerStateSyncMessage();
            incoming.fromBytes(buffer);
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

    @Test(expected = IllegalArgumentException.class)
    public void snapshotRequestRejectsUnexpectedStatePayload() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            buffer.writeByte(1);
            new SnapshotRequest().fromBytes(buffer);
        } finally {
            buffer.release();
        }
    }

    @Test
    public void malformedSnapshotEnvelopeCannotReplaceAnExistingSnapshot() {
        NBTTagCompound state = PlayerState.createNewPlayer()
            .toNBT();
        PlayerStateSyncMessage snapshot = new PlayerStateSyncMessage(42, 0, state);
        for (int malformedCase = 0; malformedCase < 3; malformedCase++) {
            ByteBuf buffer = Unpooled.buffer();
            try {
                buffer.writeInt(99);
                if (malformedCase != 0) {
                    buffer.writeInt(-1);
                    ByteBufUtils.writeTag(buffer, malformedCase == 1 ? null : state);
                    if (malformedCase == 2) buffer.writeByte(1);
                }
                try {
                    snapshot.fromBytes(buffer);
                    fail("Truncated, absent-state and trailing-payload snapshots must fail");
                } catch (IndexOutOfBoundsException | IllegalArgumentException expected) {
                    assertTrue(snapshot.targets(42, 0));
                    assertEquals(state, snapshot.getState());
                }
            } finally {
                buffer.release();
            }
        }
    }
}
