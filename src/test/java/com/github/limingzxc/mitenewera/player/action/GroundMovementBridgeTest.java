package com.github.limingzxc.mitenewera.player.action;

import static org.junit.Assert.assertEquals;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.PlayerState;

public class GroundMovementBridgeTest {

    private final PlayerState state = PlayerState.createNewPlayer();

    @Test
    public void diagonalWalkAndReverseSprintEachUseOnlyOneRate() {
        GroundMovementBridge.charge(state, .6, -.8, false, false);
        assertEquals(.01f, state.getHunger(), 0);
        GroundMovementBridge.charge(state, -.6, .8, true, false);
        assertEquals(.01f + 5 * .01f, state.getHunger(), 0);
    }

    @Test
    public void eachSegmentRoundsIndependentlyBeforeAccumulation() {
        GroundMovementBridge.charge(state, .0049, 0, false, false);
        GroundMovementBridge.charge(state, .0049, 0, false, false);
        assertEquals(0, state.getHunger(), 0);
        GroundMovementBridge.charge(state, 0, -.005, false, false);
        assertEquals(.0001f, state.getHunger(), 0);
        GroundMovementBridge.charge(state, .005, 0, true, false);
        assertEquals(.0001f + .05f * .01f, state.getHunger(), 0);
    }

    @Test
    public void cappedChargeChangesOnlyMainHungerAndRoundTrips() {
        state.setFoodState(3, 2, 39.99f, 2.75f, .25f, .375f);
        NBTTagCompound expected = state.toNBT();
        expected.setFloat("hunger", 40.0f);
        GroundMovementBridge.charge(state, -1, 0, true, false);
        assertEquals(expected, state.toNBT());
        PlayerState restored = PlayerState.createNewPlayer();
        restored.readFromNBT(state.toNBT());
        assertEquals(expected, restored.toNBT());
    }

    @Test
    public void exemptStationaryAndInvalidSamplesLeaveStateIntact() {
        state.setFoodState(0, 1, 3.98f, 1, .5f, 0);
        NBTTagCompound original = state.toNBT();
        GroundMovementBridge.charge(state, 1, 0, true, true);
        GroundMovementBridge.charge(state, 0, 0, false, false);
        GroundMovementBridge.charge(state, Double.NaN, 0, false, false);
        GroundMovementBridge.charge(state, 0, Double.POSITIVE_INFINITY, true, false);
        assertEquals(original, state.toNBT());
    }

    @Test
    public void crossingFourKeepsBothStoresUntilMetabolism() {
        state.setFoodState(0, 1, 3.98f, 1, 0, 0);
        GroundMovementBridge.charge(state, 0, 1, true, false);
        assertEquals(3.98f + .05f, state.getHunger(), 0);
        assertEquals(0, state.getSatiation());
        assertEquals(1, state.getNutrition());
        assertEquals(1, state.getNutritionOnlyHunger(), 0);
    }
}
