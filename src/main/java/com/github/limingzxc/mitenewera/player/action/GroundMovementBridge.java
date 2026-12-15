package com.github.limingzxc.mitenewera.player.action;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.AxisAlignedBB;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

/** SURV-021. Only processPlayer's accepted endpoint can commit a ground segment. */
public final class GroundMovementBridge {

    private GroundMovementBridge() {}

    public static void acceptedMove(EntityPlayerMP player, double startX, double startZ) {
        if (!FoodStatsBridge.isEnabled() || player.worldObj.isRemote || !player.isEntityAlive()) return;
        double dx = player.posX - startX;
        double dz = player.posZ - startZ;
        if (dx == 0 && dz == 0) return;
        if (!player.onGround || player.ridingEntity != null
            || player.capabilities.isFlying
            || player.isPlayerSleeping()
            || player.isOnLadder()
            || player.isInWater()
            || player.worldObj.isAnyLiquid(player.boundingBox)
            || !hasSupport(player)) return;

        charge(
            PlayerStateModule.get(player),
            dx,
            dz,
            player.isSprinting(),
            player.capabilities.isCreativeMode || player.capabilities.disableDamage);
    }

    // processPlayer copies the packet's onGround flag. Require collision support at the actual destination too.
    private static boolean hasSupport(EntityPlayerMP player) {
        AxisAlignedBB box = player.boundingBox;
        AxisAlignedBB feet = AxisAlignedBB
            .getBoundingBox(box.minX, box.minY - 1.0e-5, box.minZ, box.maxX, box.minY, box.maxZ);
        return !player.worldObj.getCollidingBoundingBoxes(player, feet)
            .isEmpty();
    }

    static void charge(PlayerState state, double dx, double dz, boolean sprinting, boolean exempt) {
        float distance = (float) Math.sqrt(dx * dx + dz * dz);
        if (!Float.isFinite(distance) || distance == 0) return;
        // Water, ladders and sleeping already took their own paths. Only horizontal distance participates here.
        float cost = ActionCostRules.movement(distance, 0, true, false, false, true, sprinting, false)
            .getHunger();
        if (cost == 0) return;
        float hunger = ActionCostRules.applyHungerCost(state.getHunger(), cost, 1.0f, exempt);
        if (hunger == state.getHunger()) return;
        state.setFoodState(
            state.getSatiation(),
            state.getNutrition(),
            hunger,
            state.getNutritionOnlyHunger(),
            state.getHealProgress(),
            state.getStarveProgress());
    }
}
