package com.github.limingzxc.mitenewera.world.spawn;

import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.BONE_LORD;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.INVISIBLE_STALKER;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.NIGHTWING;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.REVENANT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.VAMPIRE_BAT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.WIGHT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.select;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Optional;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-24 / WORLD-010. Each removal represents one draw from the caller's table. */
public class OverworldCandidateHeightSelectionTest {

    private static final WorldClockSnapshot ORDINARY_NIGHT = new WorldClockSnapshot(186000L, 186000L, 0);
    private static final WorldClockSnapshot BLOOD_DAY = new WorldClockSnapshot(744000L, 744000L, 0);
    private static final WorldClockSnapshot BLOOD_NIGHT = new WorldClockSnapshot(762000L, 762000L, 0);

    public static void main(String[] args) {
        JUnitCore.main(OverworldCandidateHeightSelectionTest.class.getName());
    }

    @Test
    public void boneLordIncludesY32() {
        assertSelection(ORDINARY_NIGHT, 32, false, 1, BONE_LORD, BONE_LORD, WIGHT);
    }

    @Test
    public void ordinaryNightRedrawsAboveY32() {
        assertSelection(ORDINARY_NIGHT, 33, false, 2, INVISIBLE_STALKER, BONE_LORD, INVISIBLE_STALKER);
    }

    @Test
    public void bloodMoonDayDoesNotLiftBoneLordLimit() {
        assertSelection(BLOOD_DAY, 33, true, 2, REVENANT, BONE_LORD, REVENANT);
    }

    @Test
    public void bloodMoonNightAllowsBoneLordAtY33() {
        assertSelection(BLOOD_NIGHT, 33, false, 1, BONE_LORD, BONE_LORD, INVISIBLE_STALKER);
    }

    @Test
    public void invisibleStalkerIncludesY40OnBothNights() {
        assertSelection(ORDINARY_NIGHT, 40, false, 1, INVISIBLE_STALKER, INVISIBLE_STALKER, WIGHT);
        assertSelection(BLOOD_NIGHT, 40, false, 1, INVISIBLE_STALKER, INVISIBLE_STALKER, WIGHT);
    }

    @Test
    public void mixedDrawsStopAtTheFirstPassingOldCandidate() {
        assertSelection(
            ORDINARY_NIGHT,
            41,
            false,
            4,
            VAMPIRE_BAT,
            NIGHTWING,
            BONE_LORD,
            INVISIBLE_STALKER,
            VAMPIRE_BAT,
            WIGHT);
    }

    @Test
    public void bloodMoonNightStillRejectsInvisibleStalkerAtY41() {
        assertSelection(BLOOD_NIGHT, 41, true, 2, BONE_LORD, INVISIBLE_STALKER, BONE_LORD);
    }

    @Test
    public void invisibleStalkerCanPassOnDrawSixteen() {
        Candidate[] draws = new Candidate[16];
        Arrays.fill(draws, BONE_LORD);
        draws[15] = INVISIBLE_STALKER;
        assertSelection(ORDINARY_NIGHT, 40, false, 16, INVISIBLE_STALKER, draws);
    }

    @Test
    public void rejectionsShareTheSixteenDrawLimit() {
        Deque<Candidate> draws = new ArrayDeque<>();
        for (int pair = 0; pair < 8; pair++) {
            draws.add(BONE_LORD);
            draws.add(INVISIBLE_STALKER);
        }
        draws.add(WIGHT);

        assertEquals(Optional.empty(), select(ORDINARY_NIGHT, 41, false, draws::remove));
        assertEquals(1, draws.size());
        assertEquals(WIGHT, draws.peek());
    }

    @Test
    public void otherDimensionsFailBeforeDrawing() {
        for (int dimension : new int[] { -1, 1 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(762000L, 762000L, dimension);
            for (Candidate candidate : new Candidate[] { BONE_LORD, INVISIBLE_STALKER }) {
                Deque<Candidate> draws = new ArrayDeque<>();
                draws.add(candidate);
                assertThrows(IllegalArgumentException.class, () -> select(other, 32, false, draws::remove));
                assertEquals(1, draws.size());
            }
        }
    }

    private static void assertSelection(WorldClockSnapshot snapshot, int y, boolean frozen, int expectedDraws,
        Candidate expected, Candidate... sequence) {
        Deque<Candidate> draws = new ArrayDeque<>(Arrays.asList(sequence));
        assertEquals(Optional.of(expected), select(snapshot, y, frozen, draws::remove));
        assertEquals(expectedDraws, sequence.length - draws.size());
    }
}
