package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.Box;
import com.github.limingzxc.mitenewera.brewing.SplashInstantBatch.Request;
import com.github.limingzxc.mitenewera.brewing.SplashInstantBatch.Target;

/** G02-24 / ADV-007. Each invocation models a separate collision with one instant effect. */
public class SplashInstantBatchTest {

    private static final Box BOTTLE = new Box(2, 6, -3, 2.5, 7, -2.5);
    private static final InstantSplashRules OTHER = new InstantSplashRules(false, false, false, false, false);
    private static final InstantSplashRules WITCH_SELF = new InstantSplashRules(false, true, true, false, false);
    private static final InstantSplashRules ALLY_WOLF = new InstantSplashRules(false, false, true, true, true);

    @Test
    public void emptyQueryProducesNoRequests() {
        assertTrue(requests(false).isEmpty());
    }

    @Test
    public void mixedTargetsKeepTheirOwnFactorsAfterOneExpandedQuery() {
        Object wolf = new Object();
        Object nearby = new Object();
        Object hit = new Object();
        InstantSplashRules unmarkedWolf = new InstantSplashRules(false, false, true, true, false);
        InstantSplashRules bystander = new InstantSplashRules(false, false, true, false, false);
        List<Request<Object>> result = requests(
            true,
            new Target<>(new Object(), WITCH_SELF, 0, false),
            new Target<>(wolf, unmarkedWolf, 2.25, false),
            new Target<>(new Object(), ALLY_WOLF, 1, false),
            new Target<>(nearby, bystander, 9, false),
            new Target<>(new Object(), bystander, 25, false),
            new Target<>(hit, bystander, 9, true));

        assertEquals(3, result.size());
        assertRequest(result.get(0), wolf, 0.625);
        assertRequest(result.get(1), nearby, 0.25);
        assertRequest(result.get(2), hit, 1.0);
    }

    @Test
    public void directHitCannotBypassTheStrictRadius() {
        Object hit = new Object();
        for (double squared : new double[] { 16.0, Math.nextUp(16.0) }) {
            assertTrue(requests(true, new Target<>(hit, OTHER, squared, true)).isEmpty());
        }
        List<Request<Object>> inside = requests(true, new Target<>(hit, OTHER, Math.nextDown(16.0), true));
        assertEquals(1, inside.size());
        assertRequest(inside.get(0), hit, 1.0);
    }

    @Test
    public void tinyFactorSurvivesAlongsideTheFullCenterFactor() {
        Object center = new Object();
        Object edge = new Object();
        List<Request<Object>> result = requests(
            false,
            new Target<>(center, OTHER, 0, false),
            new Target<>(edge, OTHER, Math.nextDown(16.0), false));

        assertEquals(2, result.size());
        assertRequest(result.get(0), center, 1.0);
        assertRequest(result.get(1), edge, 0x1.0p-53);
    }

    @Test
    public void nonPlayerSelfBlocksOnlyTheBadEffectEvenOnDirectHit() {
        Object thrower = new Object();
        InstantSplashRules self = new InstantSplashRules(false, true, false, false, false);
        Target<Object> hit = new Target<>(thrower, self, 9, true);
        assertTrue(requests(true, hit).isEmpty());
        List<Request<Object>> good = requests(false, hit);
        assertEquals(1, good.size());
        assertRequest(good.get(0), thrower, 1.0);
    }

    @Test
    public void witchAndWolfRejectTheBadEffectButKeepTheGoodEffect() {
        Object witch = new Object();
        Object wolf = new Object();
        Target<Object> self = new Target<>(witch, WITCH_SELF, 4, false);
        Target<Object> ally = new Target<>(wolf, ALLY_WOLF, 9, true);
        assertTrue(requests(true, self, ally).isEmpty());
        List<Request<Object>> good = requests(false, self, ally);
        assertEquals(2, good.size());
        assertRequest(good.get(0), witch, 0.5);
        assertRequest(good.get(1), wolf, 1.0);
    }

    @Test
    public void playerThrownBadEffectReachesSelfAndMarkedWolf() {
        Object player = new Object();
        Object wolf = new Object();
        InstantSplashRules self = new InstantSplashRules(true, true, false, false, false);
        InstantSplashRules markedWolf = new InstantSplashRules(true, false, false, true, true);
        List<Request<Object>> result = requests(
            true,
            new Target<>(player, self, 1, false),
            new Target<>(wolf, markedWolf, 4, false));

        assertEquals(2, result.size());
        assertRequest(result.get(0), player, 0.75);
        assertRequest(result.get(1), wolf, 0.5);
    }

    @Test
    public void invalidDistanceIsRejectedByTheRangeQuery() {
        for (double squared : new double[] { -1.0, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }) {
            Target<Object> invalid = new Target<>(new Object(), OTHER, squared, true);
            assertThrows(IllegalArgumentException.class, () -> requests(false, invalid));
        }
    }

    @SafeVarargs
    private static List<Request<Object>> requests(boolean badEffect, Target<Object>... living) {
        List<Box> queries = new ArrayList<>();
        List<Request<Object>> result = SplashInstantBatch.requests(BOTTLE, box -> {
            queries.add(box);
            return Arrays.asList(living);
        }, badEffect);
        assertEquals(1, queries.size());
        Box box = queries.get(0);
        assertEquals(-2, box.minX, 0.0);
        assertEquals(4, box.minY, 0.0);
        assertEquals(-7, box.minZ, 0.0);
        assertEquals(6.5, box.maxX, 0.0);
        assertEquals(9, box.maxY, 0.0);
        assertEquals(1.5, box.maxZ, 0.0);
        return result;
    }

    private static void assertRequest(Request<Object> request, Object target, double factor) {
        assertSame(target, request.target);
        assertEquals(factor, request.factor, 0.0);
    }
}
