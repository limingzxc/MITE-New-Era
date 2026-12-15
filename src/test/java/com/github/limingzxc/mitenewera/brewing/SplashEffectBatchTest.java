package com.github.limingzxc.mitenewera.brewing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.brewing.SplashCandidateQuery.Box;
import com.github.limingzxc.mitenewera.brewing.SplashEffectBatch.Result;
import com.github.limingzxc.mitenewera.brewing.SplashEffectDispatch.Requests;
import com.github.limingzxc.mitenewera.brewing.SplashEffectDispatch.Target;

/** G02-33. Each call represents a collision, independent of how the caller obtained the effects. */
public class SplashEffectBatchTest {

    private static final Box BOTTLE = new Box(2, 3, -1, 2.5, 4, -0.5);
    private final SplashEffectDispatch instant = SplashEffectDispatch.instant(false);
    private final SplashEffectDispatch timed = SplashEffectDispatch.duration(false, 2, 1, 0.011);
    private final SplashEffectDispatch badInstant = SplashEffectDispatch.instant(true);
    private final SplashEffectDispatch badTimed = SplashEffectDispatch.duration(true, 2, 1, 0.011);

    @Test
    public void emptyEffectsSkipQuery() {
        assertTrue(collision(Collections.emptyList(), false, false).isEmpty());
    }

    @Test
    public void emptySnapshotKeepsBothEffects() {
        List<Result<Object>> results = collision(Collections.emptyList(), false, false, instant, timed);
        assertEmpty(results.get(0).requests);
        assertEmpty(results.get(1).requests);
    }

    @Test
    public void mixedEffectsShareTargetsButKeepTheirOwnThresholds() {
        Object first = new String("same");
        Object second = new String("same");
        List<Target<Object>> targets = Arrays.asList(
            new Target<>(first, false, false, false, 4, false),
            new Target<>(second, false, false, false, 3.515625, false));
        SplashEffectDispatch longer = SplashEffectDispatch.duration(false, 1, 0, 0.03);

        List<Result<Object>> results = collision(targets, false, false, timed, instant, longer);
        Requests<Object> shortEffect = results.get(0).requests;
        assertEquals(1, shortEffect.durations.size());
        assertDuration(shortEffect, 0, second, 1, 0.53125, 21);

        Requests<Object> immediate = results.get(1).requests;
        assertEquals(2, immediate.instants.size());
        assertInstant(immediate, 0, first, 0.5);
        assertInstant(immediate, 1, second, 0.53125);

        Requests<Object> longEffect = results.get(2).requests;
        assertEquals(2, longEffect.durations.size());
        assertDuration(longEffect, 0, first, 0, 0.5, 41);
        assertDuration(longEffect, 1, second, 0, 0.53125, 44);
    }

    @Test
    public void directHitDoesNotBypassRange() {
        Object inside = new Object();
        List<Target<Object>> targets = Arrays.asList(
            new Target<>(new Object(), false, false, false, 16, true),
            new Target<>(inside, false, false, false, Math.nextDown(16.0), true),
            new Target<>(new Object(), false, false, false, Math.nextUp(16.0), true));

        List<Result<Object>> results = collision(targets, false, false, instant, timed);
        assertEquals(1, results.get(0).requests.instants.size());
        assertInstant(results.get(0).requests, 0, inside, 1);
        assertEquals(1, results.get(1).requests.durations.size());
        assertDuration(results.get(1).requests, 0, inside, 1, 1, 40);
    }

    @Test
    public void badEffectsDoNotSuppressGoodEffects() {
        Object witch = new Object();
        Object ally = new Object();
        List<Result<Object>> results = collision(
            selfAndWolf(witch, ally),
            false,
            true,
            badInstant,
            timed,
            badTimed,
            instant);

        assertEmpty(results.get(0).requests);
        assertEmpty(results.get(2).requests);
        assertBothTargets(results.get(1).requests, results.get(3).requests, witch, ally);
    }

    @Test
    public void repeatedEffectKeepsBothSlotsAcrossCollisions() {
        Object first = new Object();
        Object second = new Object();
        List<Result<Object>> initial = collision(
            Collections.singletonList(new Target<>(first, false, false, false, 1, false)),
            false,
            false,
            instant,
            instant);
        List<Result<Object>> next = collision(
            Collections.singletonList(new Target<>(second, false, false, false, 4, false)),
            false,
            false,
            instant);

        for (Result<Object> result : initial) {
            assertEquals(1, result.requests.instants.size());
            assertInstant(result.requests, 0, first, 0.75);
        }
        assertEquals(1, next.get(0).requests.instants.size());
        assertInstant(next.get(0).requests, 0, second, 0.5);
    }

    @Test
    public void playerBadEffectsReachSelfAndMarkedWolf() {
        Object player = new Object();
        Object markedWolf = new Object();
        List<Result<Object>> results = collision(selfAndWolf(player, markedWolf), true, false, badTimed, badInstant);
        assertBothTargets(results.get(0).requests, results.get(1).requests, player, markedWolf);
    }

    private static List<Target<Object>> selfAndWolf(Object self, Object wolf) {
        return Arrays.asList(
            new Target<>(self, true, false, false, 1, false),
            new Target<>(wolf, false, true, true, 9, true));
    }

    private static List<Result<Object>> collision(List<Target<Object>> targets, boolean player, boolean witch,
        SplashEffectDispatch... effects) {
        List<Box> queries = new ArrayList<>();
        List<Box> iterations = new ArrayList<>();
        List<Result<Object>> results = SplashEffectBatch.requests(BOTTLE, box -> {
            queries.add(box);
            return () -> {
                iterations.add(box);
                return targets.iterator();
            };
        }, player, witch, Arrays.asList(effects));

        assertEquals(effects.length, results.size());
        assertEquals(effects.length == 0 ? 0 : 1, queries.size());
        assertEquals(queries, iterations);
        if (!queries.isEmpty()) {
            Box box = queries.get(0);
            assertEquals(-2, box.minX, 0);
            assertEquals(1, box.minY, 0);
            assertEquals(-5, box.minZ, 0);
            assertEquals(6.5, box.maxX, 0);
            assertEquals(6, box.maxY, 0);
            assertEquals(3.5, box.maxZ, 0);
        }
        for (int i = 0; i < effects.length; i++) {
            assertSame(effects[i], results.get(i).effect);
        }
        return results;
    }

    private static void assertEmpty(Requests<Object> requests) {
        assertTrue(requests.durations.isEmpty());
        assertTrue(requests.instants.isEmpty());
    }

    private static void assertBothTargets(Requests<Object> timed, Requests<Object> instant, Object self, Object wolf) {
        assertEquals(2, timed.durations.size());
        assertDuration(timed, 0, self, 1, 0.75, 30);
        assertDuration(timed, 1, wolf, 1, 1, 40);
        assertEquals(2, instant.instants.size());
        assertInstant(instant, 0, self, 0.75);
        assertInstant(instant, 1, wolf, 1);
    }

    private static void assertInstant(Requests<Object> requests, int index, Object target, double factor) {
        assertTrue(requests.durations.isEmpty());
        SplashInstantBatch.Request<Object> request = requests.instants.get(index);
        assertSame(target, request.target);
        assertEquals(factor, request.factor, 0);
    }

    private static void assertDuration(Requests<Object> requests, int index, Object target, int amplifier,
        double factor, int ticks) {
        assertTrue(requests.instants.isEmpty());
        SplashDurationBatch.Request<Object> request = requests.durations.get(index);
        assertSame(target, request.target);
        assertEquals(amplifier, request.amplifier);
        assertEquals(factor, request.duration.getFactor(), 0);
        assertEquals(ticks, request.duration.getDurationTicks());
    }
}
