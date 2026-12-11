package com.github.limingzxc.mitenewera.network;

import net.minecraft.nbt.NBTTagCompound;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

/** Immutable snapshot payload sent only from the server to a client. */
public final class PlayerStateSyncMessage implements IMessage {

    private NBTTagCompound state;

    public PlayerStateSyncMessage() {}

    public PlayerStateSyncMessage(NBTTagCompound state) {
        this.state = (NBTTagCompound) state.copy();
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        state = ByteBufUtils.readTag(buffer);
        if (state == null) state = new NBTTagCompound();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        ByteBufUtils.writeTag(buffer, state);
    }

    public NBTTagCompound getState() {
        return (NBTTagCompound) state.copy();
    }
}
