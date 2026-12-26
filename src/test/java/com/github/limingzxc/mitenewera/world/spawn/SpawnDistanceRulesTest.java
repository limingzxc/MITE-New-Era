package com.github.limingzxc.mitenewera.world.spawn;

import static com.github.limingzxc.mitenewera.world.spawn.SpawnDistanceRules.passesBlueMoonLight;
import static com.github.limingzxc.mitenewera.world.spawn.SpawnDistanceRules.passesPlayerDistance;
import static com.github.limingzxc.mitenewera.world.spawn.SpawnDistanceRules.passesWorldSpawnDistance;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

import org.junit.Test;

public class SpawnDistanceRulesTest {

    @Test
    public void wa13BothBlocksMustBeDarkToAdmitAPlayerTwelveBlocksAway() {
        IntPredicate playerAtTwelve = radius -> radius > 12;
        assertTrue(passesPlayerDistance(true, true, 0, 0, false, playerAtTwelve));
        assertFalse(passesPlayerDistance(true, true, 0, 1, false, playerAtTwelve));
        assertFalse(passesPlayerDistance(true, true, 1, 0, false, playerAtTwelve));
    }

    @Test
    public void reducedRadiusRequiresBothTheDimensionAndSpecialQueryHit() {
        IntPredicate ordinaryHit = radius -> {
            assertEquals(24, radius);
            return true;
        };
        assertFalse(passesPlayerDistance(false, true, 0, 0, false, ordinaryHit));
        assertFalse(passesPlayerDistance(true, false, 0, 0, false, ordinaryHit));
        assertTrue(passesPlayerDistance(false, false, 15, 15, false, radius -> false));
    }

    @Test
    public void darknessDoesNotOverrideAnEightBlockHit() {
        assertFalse(passesPlayerDistance(true, true, 0, 0, false, radius -> {
            assertEquals(8, radius);
            return true;
        }));
    }

    @Test
    public void ghastsAlsoRequireTheFortyEightBlockExclusion() {
        List<Integer> queries = new ArrayList<>();
        IntPredicate playerAtThirty = radius -> {
            queries.add(radius);
            return radius > 30;
        };
        assertTrue(passesPlayerDistance(false, false, 0, 0, false, playerAtThirty));
        assertEquals(Arrays.asList(24), queries);
        queries.clear();
        assertFalse(passesPlayerDistance(false, false, 0, 0, true, playerAtThirty));
        assertEquals(Arrays.asList(24, 48), queries);
        assertFalse(passesPlayerDistance(true, true, 0, 0, true, radius -> radius > 12));
        assertTrue(passesPlayerDistance(false, false, 0, 0, true, radius -> false));
    }

    @Test
    public void worldSpawnUsesTheInclusiveSquaredDistanceBoundary() {
        assertFalse(passesWorldSpawnDistance(575.99));
        assertFalse(passesWorldSpawnDistance(Math.nextDown(576.0)));
        assertTrue(passesWorldSpawnDistance(576));
        assertTrue(passesWorldSpawnDistance(577));
    }

    @Test
    public void blueMoonNightRejectsEvenFractionalEyeSkyLight() {
        assertTrue(passesBlueMoonLight(true, 0));
        assertFalse(passesBlueMoonLight(true, .01));
        assertFalse(passesBlueMoonLight(true, 15));
        assertTrue(passesBlueMoonLight(false, 15));
    }

    @Test
    public void rejectsMalformedDistanceAndLightInputs() {
        for (double bad : new double[] { -1, Double.NaN, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> passesWorldSpawnDistance(bad));
            assertThrows(IllegalArgumentException.class, () -> passesBlueMoonLight(false, bad));
        }
        for (int bad : new int[] { -1, 16 }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> passesPlayerDistance(true, true, bad, 0, false, r -> false));
            assertThrows(
                IllegalArgumentException.class,
                () -> passesPlayerDistance(true, true, 0, bad, false, r -> false));
        }
    }
}
