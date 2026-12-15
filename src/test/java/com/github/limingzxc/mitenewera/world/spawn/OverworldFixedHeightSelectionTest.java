package com.github.limingzxc.mitenewera.world.spawn;

import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.BONE_LORD;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.DEMON_SPIDER;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.HELLHOUND;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.INVISIBLE_STALKER;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.NIGHTWING;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.PHASE_SPIDER;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.REVENANT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.WIGHT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.select;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Optional;

import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-25 / WORLD-010. Each queue removal consumes one draw from the caller's table. */
@RunWith(Parameterized.class)
public class OverworldFixedHeightSelectionTest {

    private static final WorldClockSnapshot ORDINARY_NIGHT = new WorldClockSnapshot(186000L, 186000L, 0);
    private static final WorldClockSnapshot BLOOD_DAY = new WorldClockSnapshot(744000L, 744000L, 0);
    private static final WorldClockSnapshot BLOOD_NIGHT = new WorldClockSnapshot(762000L, 762000L, 0);

    @Parameterized.Parameters(name = "{0}")
    public static Candidate[] candidates() {
        return new Candidate[] { DEMON_SPIDER, PHASE_SPIDER, HELLHOUND };
    }

    @Parameterized.Parameter
    public Candidate candidate;

    public static void main(String[] args) {
        JUnitCore.main(OverworldFixedHeightSelectionTest.class.getName());
    }

    @Test
    public void ordinaryNightStopsAtY32() {
        assertSelection(ORDINARY_NIGHT, 32, false, 1, candidate, candidate, WIGHT);
    }

    @Test
    public void ordinaryNightRedrawsAtY33UntilFirstMatch() {
        assertSelection(
            ORDINARY_NIGHT,
            33,
            false,
            3,
            INVISIBLE_STALKER,
            candidate,
            NIGHTWING,
            INVISIBLE_STALKER,
            WIGHT);
    }

    @Test
    public void bloodMoonNightIncludesY32() {
        assertSelection(BLOOD_NIGHT, 32, false, 1, candidate, candidate, BONE_LORD);
    }

    @Test
    public void frozenBloodMoonNightStillRejectsAtY33() {
        assertTrue(BLOOD_NIGHT.isBloodMoon(true));
        assertSelection(BLOOD_NIGHT, 33, true, 2, BONE_LORD, candidate, BONE_LORD, WIGHT);
    }

    @Test
    public void bloodMoonDayStillRejectsAtY33() {
        assertTrue(BLOOD_DAY.isDaytime());
        assertTrue(BLOOD_DAY.isBloodMoon(false));
        assertSelection(BLOOD_DAY, 33, false, 2, REVENANT, candidate, REVENANT);
    }

    @Test
    public void fifteenRejectionsLeaveOneDraw() {
        Candidate[] draws = new Candidate[17];
        Arrays.fill(draws, 0, 15, candidate);
        draws[15] = WIGHT;
        draws[16] = REVENANT;
        assertSelection(ORDINARY_NIGHT, 33, false, 16, WIGHT, draws);
    }

    @Test
    public void mixedRejectionsExhaustOneBudget() {
        Deque<Candidate> draws = new ArrayDeque<>();
        for (int pair = 0; pair < 8; pair++) {
            draws.add(candidate);
            draws.add(BONE_LORD);
        }
        draws.add(WIGHT);

        assertEquals(Optional.empty(), select(ORDINARY_NIGHT, 33, false, draws::remove));
        assertEquals(1, draws.size());
        assertEquals(WIGHT, draws.peek());
    }

    @Test
    public void otherDimensionsFailBeforeDrawing() {
        for (int dimension : new int[] { -1, 1 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(762000L, 762000L, dimension);
            Deque<Candidate> draws = new ArrayDeque<>();
            draws.add(candidate);
            assertThrows(IllegalArgumentException.class, () -> select(other, 32, false, draws::remove));
            assertEquals(1, draws.size());
        }
    }

    private static void assertSelection(WorldClockSnapshot snapshot, int y, boolean frozen, int expectedDraws,
        Candidate expected, Candidate... sequence) {
        Deque<Candidate> draws = new ArrayDeque<>(Arrays.asList(sequence));
        assertEquals(Optional.of(expected), select(snapshot, y, frozen, draws::remove));
        assertEquals(expectedDraws, sequence.length - draws.size());
    }
}
