package com.github.limingzxc.mitenewera.player.action;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.action.ActionCostRules.MovementBranch;
import com.github.limingzxc.mitenewera.player.action.ActionCostRules.MovementCost;

public class ActionCostRulesTest {

    private static final float EPSILON = 0.000001f;

    @Test
    public void movementUsesHeadWaterThenBodyWaterThenGroundPrecedence() {
        MovementCost headWater = ActionCostRules.movement(1.0f, 2.0f, true, true, true, true, true, false);
        assertEquals(MovementBranch.HEAD_UNDERWATER, headWater.getBranch());
        assertEquals(0.03f, headWater.getHunger(), EPSILON);

        MovementCost bodyWater = ActionCostRules.movement(1.0f, 2.0f, true, false, true, true, false, false);
        assertEquals(MovementBranch.BODY_IN_WATER, bodyWater.getBranch());
        assertEquals(0.015f, bodyWater.getHunger(), EPSILON);

        MovementCost ground = ActionCostRules.movement(1.0f, 2.0f, true, false, false, true, false, false);
        assertEquals(MovementBranch.GROUND, ground.getBranch());
        assertEquals(0.01f, ground.getHunger(), EPSILON);
    }

    @Test
    public void groundRunningReplacesWalkingAndBedSuppressesEitherGroundCost() {
        assertEquals(
            0.05f,
            ActionCostRules.movement(1.0f, 0.0f, true, false, false, true, true, false)
                .getHunger(),
            EPSILON);
        assertEquals(
            0.0f,
            ActionCostRules.movement(1.0f, 0.0f, true, false, false, true, true, true)
                .getHunger(),
            0.0f);
        assertEquals(
            0.0f,
            ActionCostRules.movement(1.0f, 0.0f, true, false, false, true, false, true)
                .getHunger(),
            0.0f);
    }

    @Test
    public void groundMovementRetainsPositiveMathRoundFloatHalfBoundary() {
        float below = ActionCostRules.movement(0.0049f, 0.0f, true, false, false, true, false, false)
            .getHunger();
        float tie = ActionCostRules.movement(0.005f, 0.0f, true, false, false, true, false, false)
            .getHunger();
        assertEquals(0.0f, below, 0.0f);
        assertEquals(0.0001f, tie, EPSILON);
    }

    @Test
    public void noMovementOrNonGroundDryMovementHasNoMovementCost() {
        assertEquals(
            MovementBranch.NONE,
            ActionCostRules.movement(1.0f, 1.0f, false, true, true, true, true, false)
                .getBranch());
        assertEquals(
            MovementBranch.NONE,
            ActionCostRules.movement(1.0f, 1.0f, true, false, false, false, false, false)
                .getBranch());
    }

    @Test
    public void climbingOnlyChargesPositiveVerticalDisplacement() {
        assertEquals(0.5f, ActionCostRules.climbingCost(5.0f), 0.0f);
        assertEquals(0.0f, ActionCostRules.climbingCost(0.0f), 0.0f);
        assertEquals(0.0f, ActionCostRules.climbingCost(-5.0f), 0.0f);
    }

    @Test
    public void jumpRequiresTheServerObservedGroundToAirPositiveRiseEdge() {
        assertEquals(0.8f, ActionCostRules.jumpCost(true, true, false, 0.1f, true), 0.0f);
        assertEquals(0.2f, ActionCostRules.jumpCost(true, true, false, 0.1f, false), 0.0f);
        assertEquals(0.0f, ActionCostRules.jumpCost(false, true, false, 0.1f, true), 0.0f);
        assertEquals(0.0f, ActionCostRules.jumpCost(true, false, false, 0.1f, true), 0.0f);
        assertEquals(0.0f, ActionCostRules.jumpCost(true, true, true, 0.1f, true), 0.0f);
        assertEquals(0.0f, ActionCostRules.jumpCost(true, true, false, 0.0f, true), 0.0f);
        assertEquals(0.0f, ActionCostRules.jumpCost(true, true, false, Float.NaN, true), 0.0f);
    }

    @Test
    public void rowingIsOnlyChargedInsideTheMountedBoatBranch() {
        assertEquals(0.02f, ActionCostRules.rowingCost(true, -2.0f), 0.0f);
        assertEquals(0.0f, ActionCostRules.rowingCost(false, 2.0f), 0.0f);
    }

    @Test
    public void enduranceScalesOnlyTheDocumentedActionFamilies() {
        float enduranceTwo = ActionCostRules.enduranceFactor(2);
        assertEquals(0.6f, enduranceTwo, EPSILON);
        assertEquals(0.18f, ActionCostRules.meleeCost(true, 2), EPSILON);
        assertEquals(0.006f, ActionCostRules.bowUseUpdateCost(true, true, 2), EPSILON);
        assertEquals(0.0f, ActionCostRules.meleeCost(false, 2), 0.0f);
        assertEquals(0.0f, ActionCostRules.bowUseUpdateCost(false, true, 2), 0.0f);
        assertEquals(0.0f, ActionCostRules.bowUseUpdateCost(true, false, 2), 0.0f);
        assertEquals(0.2f, ActionCostRules.climbingCost(2.0f), 0.0f);
    }

    @Test
    public void placementRequiresServerSuccessAndNonCreativeAndCapsOnlyTheDocumentedUpperBound() {
        assertEquals(12.0f, ActionCostRules.successfulPlacementCost(true, false, 20.0f, 2), EPSILON);
        assertEquals(12.0f, ActionCostRules.successfulPlacementCost(true, false, 40.0f, 2), EPSILON);
        assertEquals(0.0f, ActionCostRules.successfulPlacementCost(false, false, 20.0f, 0), 0.0f);
        assertEquals(0.0f, ActionCostRules.successfulPlacementCost(true, true, 20.0f, 0), 0.0f);
    }

    @Test
    public void validMiningUpdateRequiresTargetToolProgressBranchAndNonCreative() {
        assertEquals(0.006f, ActionCostRules.validMiningUpdateCost(true, true, true, true, false, false, 2), EPSILON);
        assertEquals(0.006f, ActionCostRules.validMiningUpdateCost(true, true, true, false, true, false, 2), EPSILON);
        assertEquals(0.0f, ActionCostRules.validMiningUpdateCost(false, true, true, true, false, false, 0), 0.0f);
        assertEquals(0.0f, ActionCostRules.validMiningUpdateCost(true, false, true, true, false, false, 0), 0.0f);
        assertEquals(0.0f, ActionCostRules.validMiningUpdateCost(true, true, false, true, false, false, 0), 0.0f);
        assertEquals(0.0f, ActionCostRules.validMiningUpdateCost(true, true, true, false, false, false, 0), 0.0f);
        assertEquals(0.0f, ActionCostRules.validMiningUpdateCost(true, true, true, true, false, true, 0), 0.0f);
    }

    @Test
    public void receivedDamageCostUsesSourceAmountWithoutHealthDamageScaling() {
        assertEquals(0.375f, ActionCostRules.receivedDamageCost(0.375f), 0.0f);
        assertEquals(-0.25f, ActionCostRules.receivedDamageCost(-0.25f), 0.0f);
    }

    @Test
    public void sharedHungerApplicationKeepsRateExemptionAndUpperCapInOnePlace() {
        assertEquals(40.0f, ActionCostRules.applyHungerCost(39.0f, 2.0f, 1.0f, false), 0.0f);
        assertEquals(3.0f, ActionCostRules.applyHungerCost(1.0f, 1.0f, 2.0f, false), 0.0f);
        assertEquals(5.0f, ActionCostRules.applyHungerCost(5.0f, 1.0f, 2.0f, true), 0.0f);
        assertEquals(1.0f, ActionCostRules.enduranceFactor(0), 0.0f);
    }
}
