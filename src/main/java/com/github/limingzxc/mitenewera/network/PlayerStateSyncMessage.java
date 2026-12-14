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

    public PlayerStateSyncMessage() {}

    public static PlayerStateSyncMessage snapshot(int entityId, int dimension, PlayerState state) {
        NBTTagCompound payload = state.toNBT();
        if (FoodStatsBridge.isEnabled()) payload.setBoolean(PlayerState.MOVEMENT_BRIDGE_KEY, true);
        return new PlayerStateSyncMessage(entityId, dimension, payload);
    }

    public PlayerStateSyncMessage(int entityId, int dimension, NBTTagCompound state) {
        if (state == null) throw new IllegalArgumentException("A snapshot must contain player state");
        this.entityId = entityId;
        this.dimension = dimension;
        this.state = (NBTTagCompound) state.copy();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        int decodedEntityId = buffer.readInt();
        int decodedDimension = buffer.readInt();
        NBTTagCompound decodedState = ByteBufUtils.readTag(buffer);
        if (decodedState == null) throw new IllegalArgumentException("A snapshot must contain player state");
        if (buffer.isReadable()) throw new IllegalArgumentException("Unexpected trailing snapshot payload");
        entityId = decodedEntityId;
        dimension = decodedDimension;
        state = decodedState;
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        if (state == null) throw new IllegalStateException("An uninitialized snapshot cannot be sent");
        buffer.writeInt(entityId);
        buffer.writeInt(dimension);
        ByteBufUtils.writeTag(buffer, state);
    }

    public boolean targets(int entityId, int dimension) {
        return this.entityId == entityId && this.dimension == dimension;
    }

    public NBTTagCompound getState() {
        return (NBTTagCompound) state.copy();
    }
}
