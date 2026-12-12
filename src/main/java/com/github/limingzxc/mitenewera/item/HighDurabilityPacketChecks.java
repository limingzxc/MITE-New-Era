package com.github.limingzxc.mitenewera.item;

import java.util.Collections;

import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.server.S2FPacketSetSlot;
import net.minecraft.network.play.server.S30PacketWindowItems;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Packet codecs only: this deliberately does not claim a live C0E transaction succeeded. */
final class HighDurabilityPacketChecks {

    private HighDurabilityPacketChecks() {}

    static void verify(ItemStack stack) throws Exception {
        ByteBuf bytes = Unpooled.buffer();
        try {
            PacketBuffer buffer = new PacketBuffer(bytes);
            new S2FPacketSetSlot(1, 0, stack).writePacketData(buffer);
            require(buffer.readByte() == 1 && buffer.readShort() == 0, "S2F header");
            ItemStack clientSlot = buffer.readItemStackFromBuffer();
            HighDurabilityHostCheck.requireSameValue(stack, clientSlot, "S2F slot codec");
            require(!buffer.isReadable(), "S2F trailing bytes");

            buffer.clear();
            new S30PacketWindowItems(1, Collections.singletonList(stack)).writePacketData(buffer);
            require(buffer.readUnsignedByte() == 1 && buffer.readShort() == 1, "S30 header");
            HighDurabilityHostCheck.requireSameValue(stack, buffer.readItemStackFromBuffer(), "S30 inventory codec");
            require(!buffer.isReadable(), "S30 trailing bytes");

            buffer.clear();
            // Forge removes the parameterized C0E constructor on a dedicated server.
            // Exercise its real server-side decoder using the documented wire layout.
            buffer.writeByte(1);
            buffer.writeShort(0);
            buffer.writeByte(0);
            buffer.writeShort(23);
            buffer.writeByte(0);
            buffer.writeItemStackToBuffer(clientSlot);
            C0EPacketClickWindow incomingClick = new C0EPacketClickWindow();
            incomingClick.readPacketData(buffer);
            require(!buffer.isReadable(), "C0E decoder must consume the complete payload");
            HighDurabilityHostCheck.requireSameValue(stack, incomingClick.func_149546_g(), "C0E server decoder");
            buffer.clear();
            incomingClick.writePacketData(buffer);
            require(buffer.readUnsignedByte() == 1 && buffer.readShort() == 0, "C0E window and slot");
            require(buffer.readByte() == 0 && buffer.readShort() == 23 && buffer.readByte() == 0, "C0E action header");
            HighDurabilityHostCheck
                .requireSameValue(stack, buffer.readItemStackFromBuffer(), "C0E returned stack codec");
            require(!buffer.isReadable(), "C0E trailing bytes");

            buffer.clear();
            new S32PacketConfirmTransaction(1, (short) 23, true).writePacketData(buffer);
            require(buffer.readUnsignedByte() == 1 && buffer.readShort() == 23 && buffer.readBoolean(), "S32 codec");
            require(!buffer.isReadable(), "S32 trailing bytes");
        } finally {
            bytes.release();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
