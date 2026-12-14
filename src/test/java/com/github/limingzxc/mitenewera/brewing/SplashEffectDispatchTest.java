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
import com.github.limingzxc.mitenewera.brewing.SplashEffectDispatch.Requests;
import com.github.limingzxc.mitenewera.brewing.SplashEffectDispatch.Target;

/** G02-27. Each dispatch is a separate collision with a single externally selected effect. */
public class SplashEffectDispatchTest {

    private static final Box BOTTLE = new Box(1, 2, 3, 1.5, 3, 3.5);
    // Equal values must still identify two distinct targets.
    private final String twenty = new String("target");
    private final String twentyOne = new String("target");
    private final String edge = new String("target");
    private final List<Target<String>> nearThreshold = Arrays.asList(
        new Target<>(twenty, false, false, false, 4, false),
        new Target<>(twentyOne, false, false, false, 3.515625, false),
        new Target<>(edge, false, false, false, Math.nextDown(16.0), false));

    @Test
    public void durationKeepsTwentyOneTicksButDropsTwenty() {
        Requests<String> result = dispatch(false, false, false, false, nearThreshold);
        assertEquals(1, result.durations.size());
        assertDuration(result.durations.get(0), twentyOne, 0.53125, 21);
    }

    @Test
    public void instantKeepsAllThreeFactorsWithoutADurationThreshold() {
        Requests<String> result = dispatch(true, false, false, false, nearThreshold);
        assertEquals(3, result.instants.size());
        assertInstant(result.instants.get(0), twenty, 0.5);
        assertInstant(result.instants.get(1), twentyOne, 0.53125);
        assertInstant(result.instants.get(2), edge, 0x1.0p-53);
    }

    @Test
    public void directHitOverridesAttenuationButCannotBypassRange() {
        Object hit = new Object();
        List<Target<Object>> targets = Arrays.asList(
            new Target<>(new Object(), false, false, false, 16, true),
            new Target<>(hit, false, false, false, 9, true));
        Requests<Object> timed = dispatch(false, false, false, false, targets);
        assertEquals(1, timed.durations.size());
        assertDuration(timed.durations.get(0), hit, 1.0, 40);
        Requests<Object> instant = dispatch(true, false, false, false, targets);
        assertEquals(1, instant.instants.size());
        assertInstant(instant.instants.get(0), hit, 1.0);
    }

    @Test
    public void badEffectSkipsNonPlayerSelfAndWitchAllyWolfButKeepsUnmarkedWolf() {
        List<Target<Object>> self = Collections.singletonList(new Target<>(new Object(), true, false, false, 0, false));
        assertTrue(dispatch(false, true, false, false, self).durations.isEmpty());
        assertTrue(dispatch(true, true, false, false, self).instants.isEmpty());

        Object otherWolf = new Object();
        List<Target<Object>> targets = Arrays.asList(
            new Target<>(new Object(), true, false, false, 0, false),
            new Target<>(new Object(), false, true, true, 9, true),
            new Target<>(otherWolf, false, true, false, 1, false));
        Requests<Object> timed = dispatch(false, true, false, true, targets);
        assertEquals(1, timed.durations.size());
        assertDuration(timed.durations.get(0), otherWolf, 0.75, 30);
        Requests<Object> instant = dispatch(true, true, false, true, targets);
        assertEquals(1, instant.instants.size());
        assertInstant(instant.instants.get(0), otherWolf, 0.75);
    }

    @Test
    public void goodEffectReachesWitchAndAllyWolf() {
        assertSelfAndMarkedWolf(false, false, true);
    }

    @Test
    public void playerBadEffectReachesSelfAndMarkedWolf() {
        assertSelfAndMarkedWolf(true, true, false);
    }

    @Test
    public void emptyQueryStillRunsOnceForEachSelectedKind() {
        assertTrue(dispatch(false, true, false, false, Collections.emptyList()).durations.isEmpty());
        assertTrue(dispatch(true, true, false, false, Collections.emptyList()).instants.isEmpty());
    }

    private static void assertSelfAndMarkedWolf(boolean bad, boolean player, boolean witch) {
        Object self = new Object();
        Object wolf = new Object();
        List<Target<Object>> targets = Arrays.asList(
            new Target<>(self, true, false, false, 0, false),
            new Target<>(wolf, false, true, true, 9, true));
        Requests<Object> timed = dispatch(false, bad, player, witch, targets);
        assertEquals(2, timed.durations.size());
        assertDuration(timed.durations.get(0), self, 1.0, 40);
        assertDuration(timed.durations.get(1), wolf, 1.0, 40);
        Requests<Object> instant = dispatch(true, bad, player, witch, targets);
        assertEquals(2, instant.instants.size());
        assertInstant(instant.instants.get(0), self, 1.0);
        assertInstant(instant.instants.get(1), wolf, 1.0);
    }

    private static <T> Requests<T> dispatch(boolean instant, boolean bad, boolean player, boolean witch,
        List<Target<T>> targets) {
        // (9600 >> 1) * .011 rounds to 53, then the splash modifier gives 40 ticks.
        SplashEffectDispatch effect = instant ? SplashEffectDispatch.instant(bad)
            : SplashEffectDispatch.duration(bad, 2, 1, 0.011);
        List<Box> queries = new ArrayList<>();
        Requests<T> result = effect.requests(BOTTLE, box -> {
            queries.add(box);
            return targets;
        }, player, witch);

        assertEquals(1, queries.size());
        Box box = queries.get(0);
        assertEquals(-3, box.minX, 0.0);
        assertEquals(0, box.minY, 0.0);
        assertEquals(-1, box.minZ, 0.0);
        assertEquals(5.5, box.maxX, 0.0);
        assertEquals(5, box.maxY, 0.0);
        assertEquals(7.5, box.maxZ, 0.0);
        assertTrue(instant ? result.durations.isEmpty() : result.instants.isEmpty());
        return result;
    }

    private static void assertDuration(SplashDurationBatch.Request<?> request, Object target, double factor,
        int ticks) {
        assertSame(target, request.target);
        assertEquals(1, request.amplifier);
        assertEquals(factor, request.duration.getFactor(), 0.0);
        assertEquals(ticks, request.duration.getDurationTicks());
    }

    private static void assertInstant(SplashInstantBatch.Request<?> request, Object target, double factor) {
        assertSame(target, request.target);
        assertEquals(factor, request.factor, 0.0);
    }
}
