package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.Box;
import com.github.limingzxc.mitenewera.brewing.SplashDurationBatch.Request;
import com.github.limingzxc.mitenewera.brewing.SplashDurationBatch.Target;

/** G02-22 / ADV-007. Each call represents one collision with a single timed effect. */
public class SplashDurationBatchTest {

    private static final Box BOTTLE = new Box(3, 5, -2, 3.5, 6, -1.5);
    private static final SplashCandidate OTHER = new SplashCandidate(false, false, false, false, false);
    private static final SplashCandidate WITCH_SELF = new SplashCandidate(false, true, true, false, false);
    private static final SplashCandidate ALLY_WOLF = new SplashCandidate(false, false, true, true, true);

    @Test
    public void queriesOnceAndKeepsOnlyEligibleTargetsWithTheirOwnDurations() {
        Object wolf = new Object();
        Object hit = new Object();
        SplashCandidate unmarkedWolf = new SplashCandidate(false, false, true, true, false);
        SplashCandidate bystander = new SplashCandidate(false, false, true, false, false);
        List<Target<Object>> living = Arrays.asList(
            new Target<>(new Object(), WITCH_SELF, 0, false),
            new Target<>(wolf, unmarkedWolf, 4, false),
            new Target<>(new Object(), ALLY_WOLF, 1, false),
            new Target<>(new Object(), bystander, 16, false),
            new Target<>(hit, bystander, 9, true),
            new Target<>(new Object(), bystander, 9.01, false));
        List<Box> queries = new ArrayList<>();
        // (9600 >> 1) * .0225 = 108 ticks before the splash modifier, 82 after it.
        List<Request<Object>> requests = SplashDurationBatch.requests(BOTTLE, box -> {
            queries.add(box);
            return living;
        }, true, 2, 1, 0.0225);

        assertEquals(1, queries.size());
        Box box = queries.get(0);
        assertEquals(-1, box.minX, 0.0);
        assertEquals(3, box.minY, 0.0);
        assertEquals(-6, box.minZ, 0.0);
        assertEquals(7.5, box.maxX, 0.0);
        assertEquals(8, box.maxY, 0.0);
        assertEquals(2.5, box.maxZ, 0.0);
        assertEquals(2, requests.size());
        // The fixture currently follows encounter order.
        assertRequest(requests.get(0), wolf, 1, 0.5, 41);
        assertRequest(requests.get(1), hit, 1, 1.0, 82);
    }

    @Test
    public void directHitStillRequiresStrictlyLessThanSixteen() {
        Object hit = new Object();
        for (double squared : new double[] { 16.0, Math.nextUp(16.0) }) {
            assertTrue(requests(true, new Target<>(hit, OTHER, squared, true)).isEmpty());
        }
        List<Request<Object>> inside = requests(true, new Target<>(hit, OTHER, Math.nextDown(16.0), true));
        assertEquals(1, inside.size());
        assertRequest(inside.get(0), hit, 0, 1.0, 82);
    }

    @Test
    public void dropsRoundedTwentyButKeepsTwentyOneInTheSameBatch() {
        Object eligible = new Object();
        List<Request<Object>> result = requests(
            false,
            new Target<>(new Object(), OTHER, 9.01, false),
            new Target<>(eligible, OTHER, 9, false));
        assertEquals(1, result.size());
        assertRequest(result.get(0), eligible, 0, 0.25, 21);
    }

    @Test
    public void badEffectCanExcludeTheWholeBatchEvenOnDirectHit() {
        Target<Object> self = new Target<>(new Object(), WITCH_SELF, 0, false);
        Target<Object> ally = new Target<>(new Object(), ALLY_WOLF, 9, true);
        assertTrue(requests(true, self, ally).isEmpty());
    }

    @Test
    public void goodEffectReachesBothWitchAndAllyWolf() {
        Object witch = new Object();
        Object wolf = new Object();
        List<Request<Object>> result = requests(
            false,
            new Target<>(witch, WITCH_SELF, 0, false),
            new Target<>(wolf, ALLY_WOLF, 4, false));
        assertEquals(2, result.size());
        assertRequest(result.get(0), witch, 0, 1.0, 82);
        assertRequest(result.get(1), wolf, 0, 0.5, 41);
    }

    @Test
    public void playerThrownBadEffectReachesSelfAndMarkedWolf() {
        Object player = new Object();
        Object wolf = new Object();
        SplashCandidate self = new SplashCandidate(true, true, false, false, false);
        SplashCandidate markedWolf = new SplashCandidate(true, false, false, true, true);
        List<Request<Object>> result = requests(
            true,
            new Target<>(player, self, 1, false),
            new Target<>(wolf, markedWolf, 9, false));
        assertEquals(2, result.size());
        assertRequest(result.get(0), player, 0, 0.75, 62);
        assertRequest(result.get(1), wolf, 0, 0.25, 21);
    }

    @Test
    public void emptyQueryRunsOnceAndReturnsNoRequests() {
        List<Box> queries = new ArrayList<>();
        List<Request<Object>> result = SplashDurationBatch.requests(BOTTLE, box -> {
            queries.add(box);
            return Collections.emptyList();
        }, false, 1, 0, 0.03);
        assertEquals(1, queries.size());
        assertTrue(result.isEmpty());
    }

    @Test
    public void rejectsInvalidSquaredDistanceFromQuery() {
        Target<Object> invalid = new Target<>(new Object(), OTHER, Double.NaN, true);
        assertThrows(IllegalArgumentException.class, () -> requests(false, invalid));
    }

    @SafeVarargs
    private static List<Request<Object>> requests(boolean badEffect, Target<Object>... living) {
        return SplashDurationBatch.requests(BOTTLE, box -> Arrays.asList(living), badEffect, 1, 0, 0.03);
    }

    private static void assertRequest(Request<Object> request, Object target, int amplifier, double factor, int ticks) {
        assertSame(target, request.target);
        assertEquals(amplifier, request.amplifier);
        assertEquals(factor, request.duration.getFactor(), 0.0);
        assertEquals(ticks, request.duration.getDurationTicks());
    }
}
