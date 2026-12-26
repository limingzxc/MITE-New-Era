package com.github.limingzxc.mitenewera.player.progression;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;

/** SURV-026. Only the server needs the name. ForgeData follows the orb through chunk saves. */
public final class DeathExperienceBridge {

    private static final String OWNER_TAG = "mitenewera.deathOwner";

    private DeathExperienceBridge() {}

    public static void drop(EntityPlayerMP player, boolean loot, boolean keep) {
        DeathExperience death = PlayerStateModule.getOrCreate(player)
            .getDeath();
        if (death == null) return;
        DeathExperience.Drop drop = death
            .settle(player.deathTime, !player.worldObj.isRemote, loot, keep, true, player.isChild());
        if (drop == null) return;
        List<EntityXPOrb> spawned = new ArrayList<>();
        while (drop.remaining() > 0) {
            // Both the vanilla spawn packet and entity save encode the denomination as a signed short.
            int amount = drop.remaining() > Short.MAX_VALUE ? Short.MAX_VALUE
                : EntityXPOrb.getXPSplit(drop.remaining());
            DeathExperience.Orb share = drop.split(amount);
            EntityXPOrb orb = new EntityXPOrb(player.worldObj, player.posX, player.posY, player.posZ, share.value);
            orb.getEntityData()
                .setString(OWNER_TAG, share.owner);
            orb.xpOrbAge = DeathExperience.Orb.INITIAL_AGE;
            if (!player.worldObj.spawnEntityInWorld(orb)) {
                for (EntityXPOrb previous : spawned) previous.setDead();
                MiteNewEra.LOG.warn("Death XP spawn rejected, canceled the entire drop for {}", share.owner);
                return;
            }
            spawned.add(orb);
        }
    }

    public static boolean canClaim(EntityXPOrb orb, EntityPlayer player) {
        if (orb.isDead || player.worldObj != orb.worldObj || !player.isEntityAlive() || orb.xpValue <= 0) return false;
        NBTTagCompound data = orb.getEntityData();
        String owner = data.hasKey(OWNER_TAG) ? data.getString(OWNER_TAG) : null;
        return DeathExperience.canPickUp(
            owner,
            player.getCommandSenderName(),
            !orb.worldObj.isRemote,
            player.canEntityBeSeen(orb),
            orb.field_70532_c,
            player.xpCooldown)
            && (long) PlayerStateModule.getOrCreate(player)
                .getRawXp() + orb.xpValue <= Integer.MAX_VALUE;
    }
}
