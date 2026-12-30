package com.github.limingzxc.mitenewera.player.progression;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.player.PlayerStateModule;

public final class DeathAwards {

    private static final String OWNER = "mitenewera.deathOwner";

    private DeathAwards() {}

    public static void bind(EntityXPOrb orb, EntityPlayer player) {
        orb.getEntityData()
            .setString(OWNER, player.getCommandSenderName());
        orb.xpOrbAge = -18000;
    }

    public static boolean mayPickUp(EntityXPOrb orb, EntityPlayer player) {
        if (orb.isDead || !player.isEntityAlive() || player.worldObj != orb.worldObj || orb.getXpValue() <= 0)
            return false;
        NBTTagCompound data = orb.getEntityData();
        if (data.hasKey(OWNER) && !player.getCommandSenderName()
            .equals(data.getString(OWNER))) return false;
        return (long) PlayerStateModule.getOrCreate(player)
            .getRawXp() + orb.getXpValue() <= Integer.MAX_VALUE && player.canEntityBeSeen(orb);
    }
}
