package com.github.limingzxc.mitenewera.player.action;

import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;

/** Isolated SURV-021/022/024 action hunger amounts; no inventory, entity, or player state is mutated here. */
public final class ActionCostRules {

    private ActionCostRules() {}

    public enum MovementBranch {

        NONE,
        HEAD_UNDERWATER,
        BODY_IN_WATER,
        GROUND
    }

    /**
     * Selects one mutually exclusive movement cost branch. Head-underwater movement has precedence over body water,
     * which has precedence over ground walking/running. Distances are already measured magnitudes supplied by the
     * host; Math.round(float) and the multiplication order intentionally preserve float32 behavior.
     */
    public static MovementCost movement(float horizontalDistance, float threeDimensionalDistance, boolean moving,
        boolean headUnderwater, boolean bodyInWater, boolean groundMovement, boolean sprinting, boolean inBed) {
        if (!moving) {
            return new MovementCost(MovementBranch.NONE, 0.0f);
        }
        if (headUnderwater) {
            return new MovementCost(
                MovementBranch.HEAD_UNDERWATER,
                0.015f * Math.round(threeDimensionalDistance * 100.0f) * 0.01f);
        }
        if (bodyInWater) {
            return new MovementCost(
                MovementBranch.BODY_IN_WATER,
                0.015f * Math.round(horizontalDistance * 100.0f) * 0.01f);
        }
        if (!groundMovement) {
            return new MovementCost(MovementBranch.NONE, 0.0f);
        }
        if (inBed) {
            return new MovementCost(MovementBranch.GROUND, 0.0f);
        }
        float perHundredthBlock = sprinting ? 0.05f : 0.01f;
        float hunger = perHundredthBlock * Math.round(horizontalDistance * 100.0f) * 0.01f;
        return new MovementCost(MovementBranch.GROUND, hunger);
    }

    /** SURV-021: the highest equipped Endurance level applies only to the event families that specify E. */
    public static float enduranceFactor(int highestEnduranceLevel) {
        return 1.0f - 0.2f * highestEnduranceLevel;
    }

    /** SURV-021: climbing up costs positive vertical displacement / 10; downward movement has no climbing cost. */
    public static float climbingCost(float verticalDisplacement) {
        return verticalDisplacement > 0.0f ? verticalDisplacement / 10.0f : 0.0f;
    }

    /** SURV-021: server-observed jump edge; costs .8 while sprinting, otherwise .2. */
    public static float jumpCost(boolean serverObserved, boolean previousOnGround, boolean currentlyOnGround,
        float verticalDisplacement, boolean sprinting) {
        if (!serverObserved || !previousOnGround || currentlyOnGround || !(verticalDisplacement > 0.0f)) {
            return 0.0f;
        }
        return sprinting ? 0.8f : 0.2f;
    }

    /** SURV-021: rowing cost inside a mounted-boat branch; generic walking must not be added by that branch. */
    public static float rowingCost(boolean mountedInBoat, float moveForward) {
        return mountedInBoat ? Math.abs(moveForward) * 0.01f : 0.0f;
    }

    /** SURV-021: charge only when the host reports entering the actual melee damage-processing branch. */
    public static float meleeCost(boolean enteredDamageProcessing, int highestEnduranceLevel) {
        return enteredDamageProcessing ? 0.3f * enduranceFactor(highestEnduranceLevel) : 0.0f;
    }

    /** SURV-021: charge each server-player update while the player is using a bow, not once per shot. */
    public static float bowUseUpdateCost(boolean serverPlayerUpdate, boolean currentlyUsingBow,
        int highestEnduranceLevel) {
        return serverPlayerUpdate && currentlyUsingBow ? 0.01f * enduranceFactor(highestEnduranceLevel) : 0.0f;
    }

    /**
     * SURV-021: successful placement on the server, outside creative mode. hardnessAtMetadataZero is supplied by the
     * content/host adapter; the upper limit is the documented min(...,20), with no extra lower clamp.
     */
    public static float successfulPlacementCost(boolean serverPlacementSucceeded, boolean creative,
        float hardnessAtMetadataZero, int highestEnduranceLevel) {
        if (!serverPlacementSucceeded || creative) {
            return 0.0f;
        }
        return Math.min(hardnessAtMetadataZero, 20.0f) * enduranceFactor(highestEnduranceLevel);
    }

    /**
     * SURV-022: old client path adds .01E only for a valid same-target/same-tool mining update, including its one-hit
     * branch. A generic click, changed target/tool, invalid update, or creative action is not sufficient. The host
     * still owns its exact delay/progress test and the client/server accounting boundary.
     */
    public static float validMiningUpdateCost(boolean sameTarget, boolean sameTool, boolean validDamageBlockPath,
        boolean repeatedProgressUpdate, boolean oneHitValidBranch, boolean creative, int highestEnduranceLevel) {
        boolean qualifyingUpdate = repeatedProgressUpdate || oneHitValidBranch;
        if (!sameTarget || !sameTool || !validDamageBlockPath || !qualifyingUpdate || creative) {
            return 0.0f;
        }
        return 0.01f * enduranceFactor(highestEnduranceLevel);
    }

    /** SURV-021: the damage source supplies the hunger amount; health damage magnitude is deliberately absent. */
    public static float receivedDamageCost(float damageSourceHungerDamage) {
        return damageSourceHungerDamage;
    }

    /**
     * Applies one event amount through the shared SURV-013 hunger path. Apply separate event amounts in host order;
     * summing them first could change float rounding and when the shared upper cap is reached.
     */
    public static float applyHungerCost(float currentHunger, float actionCost, float globalRate, boolean exempt) {
        return FoodMetabolismRules.addHunger(currentHunger, actionCost, globalRate, exempt);
    }

    /** Result names the selected branch so the adapter can account for one movement path only. */
    public static final class MovementCost {

        private final MovementBranch branch;
        private final float hunger;

        private MovementCost(MovementBranch branch, float hunger) {
            this.branch = branch;
            this.hunger = hunger;
        }

        public MovementBranch getBranch() {
            return branch;
        }

        public float getHunger() {
            return hunger;
        }
    }
}
