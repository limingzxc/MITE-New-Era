package com.github.limingzxc.mitenewera.harvest;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.player.action.ActionCostRules;
import com.github.limingzxc.mitenewera.player.action.MovementCostBridge;

/** SURV-022. One accepted non-instant dig on this player's server manager. No prediction or query charges. */
public final class MiningCostSession {

    private final int dimension, x, y, z, metadata, slot;
    private final Block block;
    private final ItemStack held, snapshot;
    private long lastTick;

    private MiningCostSession(EntityPlayerMP player, Block block, int x, int y, int z) {
        dimension = player.dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.block = block;
        metadata = player.worldObj.getBlockMetadata(x, y, z);
        slot = player.inventory.currentItem;
        held = player.getHeldItem();
        snapshot = ItemStack.copyItemStack(held);
        lastTick = player.worldObj.getTotalWorldTime();
    }

    /** Reuse Forge 1.7.10's packet admission radius and eye offset on later updates too. */
    private static boolean inReach(ItemInWorldManager manager, int x, int y, int z) {
        double reach = manager.getBlockReachDistance() + 1;
        return manager.thisPlayerMP.getDistanceSq(x + .5, y - 1, z + .5) <= reach * reach;
    }

    public static MiningCostSession begin(ItemInWorldManager manager, int x, int y, int z) {
        EntityPlayerMP player = manager.thisPlayerMP;
        World world = manager.theWorld;
        if (player == null || player.theItemInWorldManager != manager
            || player.worldObj != world
            || !MovementCostBridge.replacesVanilla(player)
            || !inReach(manager, x, y, z)
            || !world.blockExists(x, y, z)) return null;
        Block block = world.getBlock(x, y, z);
        if (!SurvivalHarvestEvents.handles(player, block, x, y, z)
            && !CopperPickaxeItem.canChargeMining(player, x, y, z)) return null;
        return new MiningCostSession(player, block, x, y, z);
    }

    /** Return null on stale input so switching back cannot resume the old charge. */
    public MiningCostSession advance(ItemInWorldManager manager, Block current, World world, int x, int y, int z,
        float progress) {
        EntityPlayerMP player = manager.thisPlayerMP;
        if (player == null || player.theItemInWorldManager != manager
            || manager.theWorld != world
            || player.worldObj != world
            || dimension != player.dimension
            || this.x != x
            || this.y != y
            || this.z != z
            || current != block
            || !inReach(manager, x, y, z)
            || !world.blockExists(x, y, z)
            || world.getBlock(x, y, z) != block
            || world.getBlockMetadata(x, y, z) != metadata
            || player.inventory.currentItem != slot
            || player.getHeldItem() != held
            || !ItemStack.areItemStacksEqual(held, snapshot)) return null;
        if (held != null && held.getItem() instanceof CopperPickaxeItem
            && !CopperPickaxeItem.canChargeMining(player, x, y, z)) return null;
        long tick = world.getTotalWorldTime();
        if (tick > lastTick && progress > 0 && Float.isFinite(progress)) {
            lastTick = tick;
            charge(player, false);
        }
        return this;
    }

    /** Only the survival one-hit branch calls this. Keep Forge cancellation and all harvest side effects intact. */
    public static boolean tryInstant(ItemInWorldManager manager, int x, int y, int z) {
        MiningCostSession instant = begin(manager, x, y, z);
        boolean removed = manager.tryHarvestBlock(x, y, z);
        if (removed && instant != null) charge(manager.thisPlayerMP, true);
        return removed;
    }

    // Trial parameters: no Endurance, global rate 1 via the shared server authority.
    private static void charge(EntityPlayerMP player, boolean instant) {
        float cost = ActionCostRules
            .validMiningUpdateCost(true, true, true, !instant, instant, player.capabilities.isCreativeMode, 0);
        MovementCostBridge.chargeHunger(player, cost);
    }
}
