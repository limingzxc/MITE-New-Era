package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import com.github.limingzxc.mitenewera.world.spawn.FixedHeightCandidate.Result;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-20 / WORLD-010. Each candidate has its own set of reported boundary cases. */
@RunWith(Parameterized.class)
public class FixedHeightCandidateTest {

    private static final WorldClockSnapshot ORDINARY_NIGHT = overworld(186000L);
    private static final WorldClockSnapshot BLOOD_MOON_NIGHT = overworld(762000L);

    @Parameterized.Parameters(name = "{0}")
    public static FixedHeightCandidate[] candidates() {
        return new FixedHeightCandidate[] { FixedHeightCandidate.DEMON_SPIDER, FixedHeightCandidate.PHASE_SPIDER,
            FixedHeightCandidate.HELLHOUND };
    }

    @Parameterized.Parameter
    public FixedHeightCandidate candidate;

    public static void main(String[] args) {
        JUnitCore.main(FixedHeightCandidateTest.class.getName());
    }

    @Test
    public void ordinaryNightAllowsY31() {
        assertFalse(ORDINARY_NIGHT.isDaytime());
        assertFalse(ORDINARY_NIGHT.isBloodMoon(true));
        assertEquals(Result.ELIGIBLE, candidate.evaluate(ORDINARY_NIGHT, 31));
    }

    @Test
    public void ordinaryNightIncludesY32() {
        assertEquals(Result.ELIGIBLE, candidate.evaluate(ORDINARY_NIGHT, 32));
    }

    @Test
    public void ordinaryNightRejectsY33() {
        assertEquals(Result.REJECTED, candidate.evaluate(ORDINARY_NIGHT, 33));
    }

    @Test
    public void bloodMoonNightAllowsY31() {
        assertEquals(Result.ELIGIBLE, candidate.evaluate(BLOOD_MOON_NIGHT, 31));
    }

    @Test
    public void bloodMoonNightIncludesY32() {
        assertEquals(Result.ELIGIBLE, candidate.evaluate(BLOOD_MOON_NIGHT, 32));
    }

    @Test
    public void bloodMoonNightStillRejectsY33() {
        assertTrue(BLOOD_MOON_NIGHT.isBloodMoon(true));
        assertEquals(Result.REJECTED, candidate.evaluate(BLOOD_MOON_NIGHT, 33));
    }

    @Test
    public void ordinaryDayKeepsTheLimit() {
        assertDaytimeLimit(overworld(168000L), false);
    }

    @Test
    public void bloodMoonDayKeepsTheLimit() {
        assertDaytimeLimit(overworld(744000L), true);
    }

    @Test
    public void otherDimensionsAreNotApplicable() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            for (long age : new long[] { ORDINARY_NIGHT.getRawAge(), BLOOD_MOON_NIGHT.getRawAge() }) {
                WorldClockSnapshot snapshot = new WorldClockSnapshot(age, age, dimension);
                for (int y = 31; y <= 33; y++) {
                    String input = "dimension=" + dimension + ", age=" + age + ", y=" + y;
                    assertEquals(input, Result.NOT_APPLICABLE, candidate.evaluate(snapshot, y));
                }
            }
        }
    }

    @Test(expected = NullPointerException.class)
    public void missingSnapshotIsRejectedAtY32() {
        candidate.evaluate(null, 32);
    }

    private void assertDaytimeLimit(WorldClockSnapshot snapshot, boolean bloodMoon) {
        assertTrue(snapshot.isDaytime());
        assertEquals(bloodMoon, snapshot.isBloodMoon(false));
        assertEquals(Result.ELIGIBLE, candidate.evaluate(snapshot, 31));
        assertEquals(Result.ELIGIBLE, candidate.evaluate(snapshot, 32));
        assertEquals(Result.REJECTED, candidate.evaluate(snapshot, 33));
    }

    private static WorldClockSnapshot overworld(long age) {
        return new WorldClockSnapshot(age, age, 0);
    }
}
