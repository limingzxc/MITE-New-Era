package com.github.limingzxc.mitenewera.harvest;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent.BreakEvent;

import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** GATHER-004/005. Explicit, non-portable trial targets only. Other blocks retain their own harvesting rules. */
public final class SurvivalHarvestEvents {

    static boolean handles(EntityPlayer player, Block block, int x, int y, int z) {
        if (player == null || player.capabilities.isCreativeMode) return false;
        ItemStack stack = player.getHeldItem();
        // The owned copper tool already has its own admission, progress and wear transaction.
        if (stack != null && stack.getItem() instanceof CopperPickaxeItem) return false;
        return block == Blocks.gravel || block == Blocks.sand
            || block == Blocks.dirt
            || block == Blocks.grass
            || block == Blocks.clay
            || HarvestHostAdapter.requiresAxe(block)
            || block == Blocks.stone
            || block == Blocks.cobblestone
            || block == Blocks.sandstone
            || OreBlocks.get(block) != null
            || LayeredHardness.handlesHarvest(block, player.worldObj, x, y, z);
    }

    private static boolean allowed(EntityPlayer player, PlayerState state, Block block, int metadata) {
        if (state == null || state.getOwner() != player
            || !player.isEntityAlive()
            || !FoodMetabolismRules.hasFoodEnergy(state.getSatiation(), state.getNutrition())) return false;
        if (!HarvestHostAdapter.requiresTool(block)) return true;
        ItemStack held = player.getHeldItem();
        if (OreBlocks.get(block) != null) return OreBlocks.canHarvest(block, metadata, held);
        String kind = HarvestHostAdapter.requiresAxe(block) ? "axe" : block.getHarvestTool(metadata);
        return held != null && held.stackSize > 0
            && kind != null
            && held.getItem()
                .getHarvestLevel(held, kind) >= Math.max(0, block.getHarvestLevel(metadata));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSpeed(BreakSpeed event) {
        EntityPlayer player = event.entityPlayer;
        if (!handles(player, event.block, event.x, event.y, event.z)) return;
        float hardness = event.block.getBlockHardness(player.worldObj, event.x, event.y, event.z);
        if (hardness == 0) return;
        PlayerState state = PlayerStateModule.get(player);
        event.newSpeed = allowed(player, state, event.block, event.metadata)
            ? HarvestHostAdapter.forgeBreakSpeed(hardness, event.newSpeed, state.getRawXp())
            : 0f;
    }

    private static boolean denied(EntityPlayer player, World world, int x, int y, int z, Block block) {
        if (!handles(player, block, x, y, z)) return false;
        if (player.worldObj != world) return true;
        float hardness = block.getBlockHardness(world, x, y, z);
        return hardness < 0 || (hardness > 0
            && !allowed(player, PlayerStateModule.get(player), block, world.getBlockMetadata(x, y, z)));
    }

    // Reject before ItemInWorldManager starts accumulating time with an invalid hand.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.LEFT_CLICK_BLOCK) return;
        Block block = event.world.getBlock(event.x, event.y, event.z);
        if (denied(event.entityPlayer, event.world, event.x, event.y, event.z, block)) event.setCanceled(true);
    }

    // A direct tryHarvestBlock may run without any prior speed query. Revalidate the live hand and energy here.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBreak(BreakEvent event) {
        if (denied(event.getPlayer(), event.world, event.x, event.y, event.z, event.block)) event.setCanceled(true);
    }
}
