package com.github.limingzxc.mitenewera.network;

import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

/** Immutable snapshot payload sent only from the server to a client. */
public final class PlayerStateSyncMessage implements IMessage {

    private NBTTagCompound state;
    private int entityId;
    private int dimension;
    private long generation;
    private long sequence;

    public PlayerStateSyncMessage() {}

    public static PlayerStateSyncMessage snapshot(int entityId, int dimension, long generation, long sequence,
        PlayerState state) {
        NBTTagCompound payload = state.toNBT();
        if (FoodStatsBridge.isEnabled()) payload.setBoolean(PlayerState.MOVEMENT_BRIDGE_KEY, true);
        return new PlayerStateSyncMessage(entityId, dimension, generation, sequence, payload);
    }

    public PlayerStateSyncMessage(int entityId, int dimension, NBTTagCompound state) {
        this(entityId, dimension, 0, 1, state);
    }

    public PlayerStateSyncMessage(int entityId, int dimension, long generation, long sequence, NBTTagCompound state) {
        validateOrder(generation, sequence);
        if (state == null) throw new IllegalArgumentException("A snapshot must contain player state");
        this.entityId = entityId;
        this.dimension = dimension;
        this.generation = generation;
        this.sequence = sequence;
        this.state = (NBTTagCompound) state.copy();
    }

    private static void validateOrder(long generation, long sequence) {
        if (generation < 0 || sequence <= 0) {
            throw new IllegalArgumentException("Invalid snapshot generation or sequence");
        }
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        int decodedEntityId = buffer.readInt();
        int decodedDimension = buffer.readInt();
        long decodedGeneration = buffer.readLong();
        long decodedSequence = buffer.readLong();
        validateOrder(decodedGeneration, decodedSequence);
        NBTTagCompound decodedState = ByteBufUtils.readTag(buffer);
        if (decodedState == null) throw new IllegalArgumentException("A snapshot must contain player state");
        if (buffer.isReadable()) throw new IllegalArgumentException("Unexpected trailing snapshot payload");
        entityId = decodedEntityId;
        dimension = decodedDimension;
        generation = decodedGeneration;
        sequence = decodedSequence;
        state = decodedState;
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        if (state == null) throw new IllegalStateException("An uninitialized snapshot cannot be sent");
        buffer.writeInt(entityId);
        buffer.writeInt(dimension);
        buffer.writeLong(generation);
        buffer.writeLong(sequence);
        ByteBufUtils.writeTag(buffer, state);
    }

    public boolean targets(int entityId, int dimension) {
        return this.entityId == entityId && this.dimension == dimension;
    }

    /** Zero identifies a push sent before the client requested its first snapshot. */
    public long generation() {
        return generation;
    }

    public long sequence() {
        return sequence;
    }

    public NBTTagCompound getState() {
        return (NBTTagCompound) state.copy();
    }
}
