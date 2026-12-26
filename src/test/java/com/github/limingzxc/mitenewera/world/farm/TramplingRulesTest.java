package com.github.limingzxc.mitenewera.world.farm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Random;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.farm.TramplingRules.Actor;
import com.github.limingzxc.mitenewera.world.farm.TramplingRules.Outcome;

public class TramplingRulesTest {

    @Test
    public void clientAndSlimeNeverDrawOrTouchThePlant() {
        for (Actor actor : Actor.values()) {
            assertEquals(Outcome.IGNORED, TramplingRules.onFall(false, actor, true, 4f, null, null));
        }
        assertEquals(Outcome.IGNORED, TramplingRules.onFall(true, Actor.SLIME, true, 4f, null, null));
    }

    @Test
    public void strictFallThresholdGatesTheEntireCallback() {
        check(Actor.PLAYER, false, .5f, 0f, 0, Outcome.MISSED);
        check(Actor.PLAYER, false, 1f, .5f, 0, Outcome.MISSED);
        check(Actor.PLAYER, false, 1f, Math.nextDown(.5f), 0, Outcome.TURN_TO_DIRT);
        check(Actor.PLAYER, false, 1.5f, Math.nextDown(1f), 0, Outcome.TURN_TO_DIRT);
    }

    @Test
    public void dryFertilizedAndAllMoistSoilsKeepThePlantCallbackBeforeSoilProtection() {
        for (int metadata = 1; metadata <= 15; metadata++) {
            check(Actor.PLAYER, false, 2f, .9f, metadata, Outcome.KEEP_FARMLAND);
            check(Actor.OTHER, true, 2f, .9f, metadata, Outcome.KEEP_FARMLAND);
        }
    }

    @Test
    public void mobGriefingOnlyLimitsSoilConversionForNonPlayers() {
        check(Actor.OTHER, false, 2f, 0f, 0, Outcome.KEEP_FARMLAND);
        check(Actor.OTHER, true, 2f, 0f, 0, Outcome.TURN_TO_DIRT);
        check(Actor.PLAYER, false, 2f, 0f, 0, Outcome.TURN_TO_DIRT);
        check(Actor.PLAYER, true, 2f, 0f, 0, Outcome.TURN_TO_DIRT);
    }

    @Test
    public void missingSoilAfterCallbackDoesNotBecomeDirt() {
        check(Actor.PLAYER, true, 3f, 0f, -1, Outcome.SOIL_REMOVED);
    }

    @Test
    public void invalidFallsStopBeforeSideEffectsAndInvalidSoilCannotConvert() {
        for (float bad : new float[] { -1f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> TramplingRules.onFall(true, Actor.PLAYER, false, bad, null, null));
        }
        for (int bad : new int[] { -2, 16 }) {
            Trial trial = new Trial(bad, 0f);
            assertThrows(
                IllegalArgumentException.class,
                () -> TramplingRules.onFall(true, Actor.PLAYER, true, 2f, trial, trial));
            assertEquals("roll plant soil", trial.events);
        }
    }

    private static void check(Actor actor, boolean griefing, float distance, float draw, int soil, Outcome expected) {
        Trial trial = new Trial(soil, draw);
        assertEquals(expected, TramplingRules.onFall(true, actor, griefing, distance, trial, trial));
        assertEquals(expected == Outcome.MISSED ? "roll" : "roll plant soil", trial.events);
    }

    private static final class Trial extends Random implements TramplingRules.Field {

        private String events = "";
        private final int soil;
        private final float draw;

        Trial(int soil, float draw) {
            this.soil = soil;
            this.draw = draw;
        }

        @Override
        public float nextFloat() {
            events += "roll";
            return draw;
        }

        @Override
        public void tramplePlantAbove() {
            events += " plant";
        }

        @Override
        public int farmlandMetadata() {
            events += " soil";
            return soil;
        }
    }
}
