package com.github.limingzxc.mitenewera.item.damage;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Registered once on the Forge event bus. Pickup deadlines belong only to live server players. */
public final class CopperToolEvents {

    private static final Map<EntityPlayer, Long> PICKUP_DEADLINES = new WeakHashMap<>();

    static void clearDeadlines() {
        PICKUP_DEADLINES.clear();
    }

    static void delayPickup(EntityPlayer player, int millis, long now) {
        if (millis > 0) PICKUP_DEADLINES.put(player, now + TimeUnit.MILLISECONDS.toNanos(millis));
    }

    static boolean blocksPickup(EntityPlayer player, long now) {
        Long until = PICKUP_DEADLINES.get(player);
        if (until == null) return false;
        if (CopperWearPolicy.stillBlocked(now, until)) return true;
        PICKUP_DEADLINES.remove(player);
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPickup(EntityItemPickupEvent event) {
        if (CopperWear.onServerThread() && !event.entityPlayer.worldObj.isRemote
            && blocksPickup(event.entityPlayer, System.nanoTime())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEvent event) {
        CopperMining.start(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSpeed(BreakSpeed event) {
        CopperMining.speed(event);
    }

    // Forge sends predicted air before onBlockStartBreak. Cancellation here also sends the correcting packet.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        EntityPlayer player = event.getPlayer();
        ItemStack held = player == null ? null : player.getHeldItem();
        if (held != null && held.getItem() instanceof CopperPickaxeItem
            && (event.world != player.worldObj || !CopperMining.canFinish(player, held, event.x, event.y, event.z))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onHarvest(BlockEvent.HarvestDropsEvent event) {
        CopperMining.harvested(event);
    }
}
