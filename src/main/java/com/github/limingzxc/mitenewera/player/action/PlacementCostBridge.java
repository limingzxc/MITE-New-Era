package com.github.limingzxc.mitenewera.player.action;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.harvest.LayeredHardness;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

/** Server-side admission and hunger settlement for a successful held-block placement. */
public final class PlacementCostBridge {

    private PlacementCostBridge() {}

    public static boolean isEnabled() {
        return FoodStatsBridge.isEnabled();
    }

    /**
     * SURV-024 admission. A zero-energy survival player cannot place a positive-hardness held block.
     * Creative and non-server paths are deliberately left to the host.
     */
    public static boolean allowsPlacement(EntityPlayer player, ItemStack stack, World world, int x, int y, int z) {
        if (!isEnabled() || player == null || stack == null || world == null || world.isRemote) return true;
        if (player.capabilities.isCreativeMode || !(stack.getItem() instanceof ItemBlock)) return true;
        Block block = Block.getBlockFromItem(stack.getItem());
        if (block == null) return true;
        float hardness = LayeredHardness.atPlacementMetadataZero(block, world, x, y, z);
        if (!(hardness > 0.0f)) return true;
        PlayerState state = PlayerStateModule.get(player);
        return state == null || state.getOwner() != player
            || FoodMetabolismRules.hasFoodEnergy(state.getSatiation(), state.getNutrition());
    }

    /** Apply one cost after Forge has accepted the complete placement transaction. */
    public static void chargeSuccessfulPlacement(EntityPlayer player, ItemStack stack, World world, int x, int y,
        int z) {
        if (!isEnabled() || player == null
            || stack == null
            || world == null
            || world.isRemote
            || player.capabilities.isCreativeMode
            || !(stack.getItem() instanceof ItemBlock)) return;
        PlayerState state = PlayerStateModule.get(player);
        if (state == null || state.getOwner() != player) return;
        Block block = Block.getBlockFromItem(stack.getItem());
        if (block == null) return;
        float hardness = LayeredHardness.atPlacementMetadataZero(block, world, x, y, z);
        float cost = ActionCostRules.successfulPlacementCost(true, false, hardness, 0);
        if (!(cost > 0.0f) || !Float.isFinite(cost)) return;
        float hunger = ActionCostRules
            .applyHungerCost(state.getHunger(), cost, 1.0f, player.capabilities.disableDamage);
        state.setFoodState(
            state.getSatiation(),
            state.getNutrition(),
            hunger,
            state.getNutritionOnlyHunger(),
            state.getHealProgress(),
            state.getStarveProgress());
    }
}
