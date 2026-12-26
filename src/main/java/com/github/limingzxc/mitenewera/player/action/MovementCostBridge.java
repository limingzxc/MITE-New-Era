package com.github.limingzxc.mitenewera.player.action;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.stats.StatBase;
import net.minecraft.stats.StatList;
import net.minecraft.util.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

/** SURV-021 movement charges share B07's authority, initial hunger rate and deferred food exchange. */
public final class MovementCostBridge {

    private static volatile MovementCostBridge active;
    private static final ThreadLocal<EntityPlayer> SERVER_PACKET_JUMP = new ThreadLocal<>();

    private final MinecraftServer server;
    private final Thread thread;

    private MovementCostBridge(MinecraftServer server) {
        this.server = server;
        this.thread = Thread.currentThread();
    }

    public static void serverStarting(MinecraftServer server) {
        active = new MovementCostBridge(server);
    }

    public static void serverStopped() {
        active = null;
    }

    public static boolean replacesVanilla(EntityPlayer player) {
        return FoodStatsBridge.isEnabled() && player.worldObj != null && !player.worldObj.isRemote;
    }

    private boolean owns(EntityPlayer player) {
        return Thread.currentThread() == thread && server == MinecraftServer.getServer()
            && server.isServerRunning()
            && !server.isServerStopped()
            && player instanceof EntityPlayerMP
            && ((EntityPlayerMP) player).mcServer == server
            && player.worldObj instanceof WorldServer
            && ((WorldServer) player.worldObj).func_73046_m() == server
            && DimensionManager.getWorld(player.dimension) == player.worldObj;
    }

    private static boolean canCharge(EntityPlayer player) {
        MovementCostBridge current = active;
        return current != null && current.owns(player)
            && replacesVanilla(player)
            && player.isEntityAlive()
            && !player.capabilities.isCreativeMode
            && !player.capabilities.disableDamage;
    }

    public static void charge(EntityPlayer player, StatBase stat, double dx, double dy, double dz) {
        if (!canCharge(player)) return;
        // Reject non-finite inputs and overflow before Java can silently saturate or wrap a distance statistic.
        double largest = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        if (!(largest * 100.0 <= Integer.MAX_VALUE)) return;

        float cost;
        if (stat == StatList.distanceClimbedStat) {
            // A positive rise can round to zero in the statistic while still costing hunger.
            cost = ActionCostRules.climbingCost((float) dy);
        } else {
            boolean diving = stat == StatList.distanceDoveStat;
            boolean swimming = stat == StatList.distanceSwumStat;
            boolean ground = stat == StatList.distanceWalkedStat;
            if (!diving && !swimming && !ground) return;
            float horizontal = diving ? 0.0f : MathHelper.sqrt_double(dx * dx + dz * dz);
            float spatial = diving ? MathHelper.sqrt_double(dx * dx + dy * dy + dz * dz) : 0.0f;
            if (Math.max(horizontal, spatial) * 100.0f >= Integer.MAX_VALUE) return;
            cost = ActionCostRules
                .movement(
                    horizontal,
                    spatial,
                    true,
                    diving,
                    swimming,
                    ground,
                    ground && player.isSprinting(),
                    ground && player.isPlayerSleeping())
                .getHunger();
        }
        applyCost(player, cost);
    }

    /**
     * Routes the server's grounded-to-airborne C03 movement edge through the same jump and hunger rules. The
     * caller is the single guarded jump() call in NetHandlerPlayServer.processPlayer.
     */
    public static void jumpFromServerPlayerPacket(EntityPlayer player, double rise) {
        MovementCostBridge current = active;
        if (current == null || !current.owns(player) || !replacesVanilla(player)) {
            player.jump();
            return;
        }

        float cost = ActionCostRules.jumpCost(true, player.onGround, false, (float) rise, player.isSprinting());
        EntityPlayer previousJump = SERVER_PACKET_JUMP.get();
        SERVER_PACKET_JUMP.set(player);
        try {
            player.jump();
        } finally {
            if (previousJump == null) SERVER_PACKET_JUMP.remove();
            else SERVER_PACKET_JUMP.set(previousJump);
        }

        if (canCharge(player)) applyCost(player, cost);
    }

    /** EntityPlayer.jump() uses this context so its native exhaustion is replaced only for the packet edge above. */
    public static boolean replacesVanillaJumpExhaustion(EntityPlayer player) {
        return SERVER_PACKET_JUMP.get() == player;
    }

    /** Combat and periodic hunger use the same authority and exemptions as movement. */
    public static void chargeHunger(EntityPlayer player, float cost) {
        if (canCharge(player)) applyCost(player, cost);
    }

    private static void applyCost(EntityPlayer player, float cost) {
        if (!(cost > 0.0f) || !Float.isFinite(cost)) return;

        PlayerState state = PlayerStateModule.get(player);
        if (state == null || state.getOwner() != player) return;
        float hunger = ActionCostRules.applyHungerCost(state.getHunger(), cost, 1.0f, false);
        state.setFoodState(
            state.getSatiation(),
            state.getNutrition(),
            hunger,
            state.getNutritionOnlyHunger(),
            state.getHealProgress(),
            state.getStarveProgress());
    }
}
