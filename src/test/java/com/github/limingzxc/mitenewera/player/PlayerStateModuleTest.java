package com.github.limingzxc.mitenewera.player;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PlayerStateModuleTest {

    @Test
    public void foodSnapshotDetectsHungerOnlyChanges() {
        PlayerState state = PlayerState.createNewPlayer();
        state.setFoodState(5, 4, 2.0f, 0.25f, 0.5f, 0.75f);
        PlayerStateModule.FoodSnapshot snapshot = new PlayerStateModule.FoodSnapshot(state, 100);

        assertFalse(snapshot.shouldSend(state, 120));
        state.setFoodState(5, 4, 2.2f, 0.25f, 0.5f, 0.75f);
        assertTrue(snapshot.shouldSend(state, 101));
        state.setFoodState(5, 4, 1.2f, 0.25f, 0.5f, 0.75f);
        assertTrue(snapshot.shouldSend(state, 101));
    }

    @Test
    public void basalChangesCoalesceForAtMostTwentyTicks() {
        PlayerState state = PlayerState.createNewPlayer();
        PlayerStateModule.FoodSnapshot snapshot = new PlayerStateModule.FoodSnapshot(state, 100);
        for (int tick = 1; tick < 20; tick++) {
            state.setFoodState(6, 6, tick * .002f, 0, 0, 0);
            assertFalse(snapshot.shouldSend(state, 100 + tick));
        }
        assertTrue(snapshot.shouldSend(state, 120));
        assertTrue(snapshot.shouldSend(state, 99));
        state.setFoodState(6, 6, .1f, 0, 0, 0);
        assertTrue(snapshot.shouldSend(state, 101));
    }

    @Test
    public void hudChangesBypassHungerCoalescing() {
        PlayerState state = PlayerState.createNewPlayer();
        PlayerStateModule.FoodSnapshot snapshot = new PlayerStateModule.FoodSnapshot(state, 100);
        state.setFoodState(5, 6, 0, 0, 0, 0);
        assertTrue(snapshot.shouldSend(state, 101));
        state.setFoodState(6, 5, 0, 0, 0, 0);
        assertTrue(snapshot.shouldSend(state, 101));
        state.setFoodState(6, 6, 0, 0, 0, 0);
        state.setLongTermNutrition(1, 1, 0);
        assertTrue(snapshot.shouldSend(state, 101));
    }
}
