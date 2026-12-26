package com.github.limingzxc.mitenewera.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class SnapshotRequestTest {

    @Test
    public void requestCarriesExactlyOnePositiveLong() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            for (long generation : new long[] { 1, 4294967297L, Long.MAX_VALUE }) {
                buffer.clear();
                new SnapshotRequest(generation).toBytes(buffer);
                assertEquals(8, buffer.readableBytes());
                assertEquals(generation, buffer.getLong(0));
                SnapshotRequest request = new SnapshotRequest();
                request.fromBytes(buffer);
                assertEquals(generation, request.generation());
                assertEquals(0, buffer.readableBytes());
            }
        } finally {
            buffer.release();
        }
    }

    @Test
    public void uninitializedAndNonPositiveRequestsAreRejected() {
        ByteBuf buffer = Unpooled.buffer();
        try {
            assertThrows(IllegalStateException.class, () -> new SnapshotRequest().toBytes(buffer));
            assertEquals(0, buffer.writerIndex());
            SnapshotRequest request = new SnapshotRequest(7);
            for (long generation : new long[] { 0, -1, Long.MIN_VALUE }) {
                assertThrows(IllegalArgumentException.class, () -> new SnapshotRequest(generation));
                buffer.writeLong(generation);
                assertThrows(IllegalArgumentException.class, () -> request.fromBytes(buffer));
                assertEquals(7L, request.generation());
                buffer.clear();
            }
        } finally {
            buffer.release();
        }
    }

    @Test
    public void emptyTruncatedAndTrailingRequestsCannotReplaceCurrentGeneration() {
        SnapshotRequest request = new SnapshotRequest(7);
        ByteBuf buffer = Unpooled.buffer();
        try {
            buffer.writeLong(11L);
            buffer.writeByte(1);
            for (int length = 0; length <= 9; length++) {
                if (length == 8) continue;
                ByteBuf malformed = buffer.slice(0, length);
                assertThrows(IllegalArgumentException.class, () -> request.fromBytes(malformed));
                assertEquals(7L, request.generation());
            }
        } finally {
            buffer.release();
        }
    }
}
