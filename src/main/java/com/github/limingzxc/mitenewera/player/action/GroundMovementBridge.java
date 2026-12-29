package com.github.limingzxc.mitenewera.player.action;

import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemBow;
import net.minecraft.util.AxisAlignedBB;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** SURV-021. Only processPlayer's accepted endpoint can commit a ground segment. */
public final class GroundMovementBridge {

    private GroundMovementBridge() {}

    public static void acceptedMove(EntityPlayerMP player, double startX, double startY, double startZ,
        boolean previouslyGrounded) {
        if (!FoodStatsBridge.isEnabled() || player.worldObj.isRemote || !player.isEntityAlive()) return;
        double dx = player.posX - startX;
        double dy = player.posY - startY;
        double dz = player.posZ - startZ;
        if (player.ridingEntity != null || player.capabilities.isFlying
            || player.isPlayerSleeping()
            || !Double.isFinite(dx + dy + dz)
            || dx == 0 && dy == 0 && dz == 0) return;
        boolean head = player.isInsideOfMaterial(Material.water);
        boolean body = player.worldObj.isMaterialInBB(player.boundingBox, Material.water);
        if (head || body) {
            ActionCosts.charge(
                player,
                ActionCostRules
                    .movement(
                        (float) Math.sqrt(dx * dx + dz * dz),
                        (float) Math.sqrt(dx * dx + dy * dy + dz * dz),
                        true,
                        head,
                        body,
                        false,
                        false,
                        false)
                    .getHunger());
            return;
        }
        if (player.isOnLadder()) {
            ActionCosts.charge(player, ActionCostRules.climbingCost((float) dy));
            return;
        }
        ActionCosts.charge(
            player,
            ActionCostRules.jumpCost(true, previouslyGrounded, player.onGround, (float) dy, player.isSprinting()));
        if (!player.onGround || player.worldObj.isAnyLiquid(player.boundingBox) || !hasSupport(player)) return;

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

    public static final class Continuous {

        @SubscribeEvent
        public void playerTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)
                || !FoodStatsBridge.isEnabled()
                || !event.player.isEntityAlive()) return;
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            if (player.ridingEntity instanceof EntityBoat && Float.isFinite(player.moveForward))
                ActionCosts.charge(player, ActionCostRules.rowingCost(true, player.moveForward));
            if (player.isUsingItem() && player.getHeldItem() != null
                && player.getHeldItem()
                    .getItem() instanceof ItemBow)
                ActionCosts.charge(player, ActionCostRules.bowUseUpdateCost(true, true, 0));
        }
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
