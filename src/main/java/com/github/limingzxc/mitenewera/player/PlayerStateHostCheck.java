package com.github.limingzxc.mitenewera.player;

import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Live server-player attachment and snapshot wire-format assertion for A03. */
public final class PlayerStateHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "A03-player-state-host";
    }

    @Override
    public void verify(HostTestContext context) {
        if (context.getPlayer() == null) throw new AssertionError("Run /mne_test as a connected player");
        PlayerState attached = PlayerStateModule.get(context.getPlayer());
        if (attached == null || attached.getOwner() != context.getPlayer()) {
            throw new AssertionError("The live player has no correctly attached MITE state");
        }

        NBTTagCompound savedEntityData = new NBTTagCompound();
        attached.saveNBTData(savedEntityData);
        PlayerState reloaded = PlayerState.createNewPlayer();
        reloaded.loadNBTData(savedEntityData);
        if (!attached.toNBT()
            .equals(reloaded.toNBT())) {
            throw new AssertionError("Attached state changed during Entity NBT save/load");
        }

        PlayerStateSyncMessage outgoing = new PlayerStateSyncMessage(attached.toNBT());
        ByteBuf buffer = Unpooled.buffer();
        PlayerStateSyncMessage incoming = new PlayerStateSyncMessage();
        try {
            outgoing.toBytes(buffer);
            incoming.fromBytes(buffer);
            if (!attached.toNBT()
                .equals(incoming.getState())) {
                throw new AssertionError("Player-state snapshot changed during encode/decode");
            }
        } finally {
            buffer.release();
        }
    }
}
