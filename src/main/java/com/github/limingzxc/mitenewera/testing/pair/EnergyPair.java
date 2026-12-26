package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.pair.PairSession.Step;

/** B06-09. Check the same public movement state on the server and each local client. */
final class EnergyPair {

    private EnergyPair() {}

    static Step next(Step step) {
        switch (step) {
            case LOGIN:
                return Step.SPRINT;
            case SPRINT:
                return Step.DEPLETED;
            case DEPLETED:
                return Step.REPLAY_RETURN;
            case REPLAY_RETURN:
                return Step.LOGOUT;
            case LOGOUT:
                return Step.RELOAD;
            case RELOAD:
                return Step.RESTORED;
            case RESTORED:
                return Step.EXIT;
            default:
                throw new AssertionError(step);
        }
    }

    static boolean matches(EntityPlayer player, boolean a, Step step) {
        PlayerState state = PlayerStateModule.get(player);
        boolean empty = a
            && (step == Step.DEPLETED || step == Step.REPLAY_RETURN || step == Step.LOGOUT || step == Step.RELOAD);
        boolean sprint = a && (step == Step.SPRINT || step == Step.RESTORED);
        int satiation = a ? (step == Step.RESTORED || step == Step.EXIT ? 1 : 0) : 4;
        int nutrition = a ? (step == Step.LOGIN || step == Step.SPRINT ? 1 : 0) : 5;
        return state != null && state.getOwner() == player
            && state.getSatiation() == satiation
            && state.getNutrition() == nutrition
            && player.getFoodStats()
                .getFoodLevel() == satiation
            && player.isEntityAlive()
            && !player.capabilities.allowFlying
            && player.isSprinting() == sprint
            && Math.abs(baseSpeed(player) - (empty ? .075 : .1)) < .000001
            && Math.abs(player.jumpMovementFactor - (empty ? .015 : sprint ? .026 : .02)) < .000001;
    }

    private static double baseSpeed(EntityPlayer player) {
        return player.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .getBaseValue();
    }

    static String describe(EntityPlayer player) {
        return "z=" + player.posZ
            + " sprint="
            + player.isSprinting()
            + " base="
            + baseSpeed(player)
            + " air="
            + player.jumpMovementFactor
            + " "
            + PairState.describe(player);
    }
}
