package com.github.limingzxc.mitenewera.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

/** The client identifies the local player generation without sending player state. */
public final class SnapshotRequest implements IMessage {

    private long generation;

    public SnapshotRequest() {}

    public SnapshotRequest(long generation) {
        this.generation = checkedGeneration(generation);
    }

    private static long checkedGeneration(long generation) {
        if (generation <= 0) throw new IllegalArgumentException("Expected a positive snapshot generation");
        return generation;
    }

    public long generation() {
        return generation;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        if (buffer.readableBytes() != Long.BYTES) {
            throw new IllegalArgumentException("Expected one snapshot generation");
        }
        generation = checkedGeneration(buffer.readLong());
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        if (generation == 0) throw new IllegalStateException("An uninitialized request cannot be sent");
        buffer.writeLong(generation);
    }
}
