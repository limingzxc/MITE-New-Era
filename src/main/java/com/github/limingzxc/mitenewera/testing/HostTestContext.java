package com.github.limingzxc.mitenewera.testing;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

/** The real world and optional player selected by the operator who launched the fixture. */
public final class HostTestContext {

    private final ICommandSender sender;
    private final World world;
    private final EntityPlayer player;

    public HostTestContext(ICommandSender sender, World world, EntityPlayer player) {
        this.sender = sender;
        this.world = world;
        this.player = player;
    }

    public ICommandSender getSender() {
        return sender;
    }

    public World getWorld() {
        return world;
    }

    public EntityPlayer getPlayer() {
        return player;
    }
}
