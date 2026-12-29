package com.github.limingzxc.mitenewera.player.action;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.harvest.EarlyHarvest;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

/** Server-side SURV-013 accumulator. The next metabolism update owns the food exchange. */
public final class ActionCosts {

    private ActionCosts() {}

    public static void charge(EntityPlayer player, float cost) {
        if (!Float.isFinite(cost) || cost <= 0
            || player.worldObj.isRemote
            || player.capabilities.isCreativeMode
            || player.capabilities.disableDamage
            || !FoodStatsBridge.isEnabled()) return;
        PlayerState state = PlayerStateModule.get(player);
        if (state == null) return;
        float next = ActionCostRules.applyHungerCost(state.getHunger(), cost, 1f, false);
        if (next != state.getHunger()) state.setFoodState(
            state.getSatiation(),
            state.getNutrition(),
            next,
            state.getNutritionOnlyHunger(),
            state.getHealProgress(),
            state.getStarveProgress());
    }

    public static float placement(ItemStack stack, World world, int x, int y, int z) {
        Block block;
        if (stack.getItem() instanceof ItemBlock) block = Block.getBlockFromItem(stack.getItem());
        else if (stack.getItem() == Items.wooden_door) block = Blocks.wooden_door;
        else if (stack.getItem() == Items.bed) block = Blocks.bed;
        else return 0;
        if (block == null || block == Blocks.air) return 0;
        float hardness = EarlyHarvest.hardness(block, block.getBlockHardness(world, x, y, z));
        return ActionCostRules.successfulPlacementCost(true, false, hardness, 0);
    }
}
