package com.github.limingzxc.mitenewera.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

/** Empty request for a server-authoritative state snapshot. */
public final class SnapshotRequest implements IMessage {

    @Override
    public void fromBytes(ByteBuf buffer) {}

    @Override
    public void toBytes(ByteBuf buffer) {}
}
