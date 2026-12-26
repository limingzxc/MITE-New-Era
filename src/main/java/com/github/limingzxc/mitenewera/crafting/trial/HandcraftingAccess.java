package com.github.limingzxc.mitenewera.crafting.trial;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.github.limingzxc.mitenewera.MiteNewEra;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Opens the timed hand station from a reachable, permitted vanilla crafting table. */
public final class HandcraftingAccess {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void interact(PlayerInteractEvent event) {
        if (event.isCanceled() || event.useBlock == Event.Result.DENY
            || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
            || !(event.entityPlayer instanceof EntityPlayerMP)
            || event.world == null
            || event.world.isRemote) return;

        EntityPlayerMP player = (EntityPlayerMP) event.entityPlayer;
        if (player.worldObj != event.world || player.getHeldItem() != null
            || !player.isSneaking()
            || !player.isEntityAlive()
            || player.isPlayerSleeping()
            || !event.world.blockExists(event.x, event.y, event.z)
            || event.world.getBlock(event.x, event.y, event.z) != Blocks.crafting_table) return;

        double reach = Math.min(5.0D, player.theItemInWorldManager.getBlockReachDistance() + 1.0D);
        if (player.getDistanceSq(event.x + 0.5D, event.y + 0.5D, event.z + 0.5D) > reach * reach
            || !player.canPlayerEdit(event.x, event.y, event.z, event.face, null)
            || !event.world.canMineBlock(player, event.x, event.y, event.z)
            || MinecraftServer.getServer()
                .isBlockProtected(event.world, event.x, event.y, event.z, player))
            return;

        event.setCanceled(true);
        player.openGui(MiteNewEra.INSTANCE, 1, event.world, event.x, event.y, event.z);
    }
}
