package com.github.limingzxc.mitenewera.world.spawn;

import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.HELLHOUND;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.INVISIBLE_STALKER;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.REVENANT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.SHADOW;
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

/** F03-26 / WORLD-001..003, WORLD-010. Each removal represents one weighted draw. */
public class OverworldShadowSelectionTest {

    private static final long BLOOD_DAY = 31L * 24000L;
    private static final long BLOOD_NIGHT = BLOOD_DAY + 18000L;
    private static final WorldClockSnapshot ORDINARY = at(7L * 24000L + 18000L);
    private static final WorldClockSnapshot BLOOD = at(BLOOD_NIGHT);

    public static void main(String[] args) {
        JUnitCore.main(OverworldShadowSelectionTest.class.getName());
    }

    @Test
    public void ordinaryNightIncludesY32OutsideDesert() {
        assertDraw(ORDINARY, 32, false, false, 1, SHADOW, WIGHT);
    }

    @Test
    public void ordinaryDesertAtY33RedrawsUntilFirstMatch() {
        assertDraw(ORDINARY, 33, false, true, 3, SHADOW, HELLHOUND, INVISIBLE_STALKER, WIGHT);
    }

    @Test
    public void desertExceptionRequiresNightOnBloodMoonDate() {
        assertDesertAt(BLOOD_DAY, INVISIBLE_STALKER);
        assertDesertAt(BLOOD_NIGHT, SHADOW);
    }

    @Test
    public void eveningExceptionStartsAtAdjustedTime19000() {
        assertDesertAt(BLOOD_DAY + 12999L, INVISIBLE_STALKER);
        assertDesertAt(BLOOD_DAY + 13000L, SHADOW);
    }

    @Test
    public void morningExceptionEndsAfterAdjustedTime5000() {
        assertDesertAt(BLOOD_DAY + 23000L, SHADOW);
        assertDesertAt(BLOOD_DAY + 23001L, INVISIBLE_STALKER);
    }

    @Test
    public void displayedDayCannotStartOrEndTheException() {
        assertDesertAt(BLOOD_NIGHT - 24000L, INVISIBLE_STALKER);
        assertDesertAt(BLOOD_NIGHT - 1L, SHADOW);
        assertDesertAt(BLOOD_NIGHT, SHADOW);
    }

    @Test
    public void nextMoonEventDayDoesNotInheritTheException() {
        assertDesertAt(BLOOD_DAY + 23999L, INVISIBLE_STALKER);
        assertDesertAt(BLOOD_DAY + 24000L, INVISIBLE_STALKER);
        assertDesertAt(BLOOD_NIGHT + 24000L, INVISIBLE_STALKER);
    }

    @Test
    public void blueMoonNightDoesNotLiftTheLimit() {
        assertDesertAt(127L * 24000L + 18000L, INVISIBLE_STALKER);
    }

    @Test
    public void frozenAndDesertFactsAreIndependentInEitherDrawOrder() {
        assertDraw(BLOOD, 64, false, false, 3, SHADOW, WIGHT, REVENANT);
        assertDraw(BLOOD, 64, false, false, 3, WIGHT, SHADOW, REVENANT);
        assertDraw(BLOOD, 64, false, true, 1, SHADOW, WIGHT, REVENANT);
        assertDraw(BLOOD, 64, false, true, 2, WIGHT, SHADOW, REVENANT);
        assertDraw(BLOOD, 64, true, false, 2, SHADOW, WIGHT, REVENANT);
        assertDraw(BLOOD, 64, true, false, 1, WIGHT, SHADOW, REVENANT);
        assertDraw(BLOOD, 64, true, true, 1, SHADOW, WIGHT, REVENANT);
        assertDraw(BLOOD, 64, true, true, 1, WIGHT, SHADOW, REVENANT);
    }

    @Test
    public void mixedRejectionsCanLeadToShadowWithoutReadingAhead() {
        assertDraw(BLOOD, 64, false, true, 3, HELLHOUND, WIGHT, SHADOW, REVENANT);
    }

    @Test
    public void shadowCanPassOnDrawSixteen() {
        Candidate[] draws = new Candidate[17];
        Arrays.fill(draws, 0, 15, WIGHT);
        draws[15] = SHADOW;
        draws[16] = REVENANT;
        assertDraw(BLOOD, 64, false, true, 16, draws);
    }

    @Test
    public void shadowAndWightShareTheSixteenDrawBudget() {
        Deque<Candidate> draws = new ArrayDeque<>();
        for (int pair = 0; pair < 8; pair++) {
            draws.add(SHADOW);
            draws.add(WIGHT);
        }
        draws.add(REVENANT);

        assertEquals(Optional.empty(), select(BLOOD, 64, false, false, draws::remove));
        assertEquals(1, draws.size());
        assertEquals(REVENANT, draws.peek());
    }

    @Test
    public void legacyEntryPreservesFrozenFactWithoutAssumingDesert() {
        for (boolean frozen : new boolean[] { false, true }) {
            Deque<Candidate> draws = new ArrayDeque<>(Arrays.asList(SHADOW, SHADOW, WIGHT, REVENANT));
            assertEquals(Optional.of(SHADOW), select(BLOOD, 32, frozen, draws::remove));
            assertEquals(3, draws.size());
            assertEquals(Optional.of(frozen ? WIGHT : REVENANT), select(BLOOD, 64, frozen, draws::remove));
            assertEquals(frozen ? 1 : 0, draws.size());
        }
    }

    @Test
    public void bothEntriesRejectOtherDimensionsBeforeDrawing() {
        for (int dimension : new int[] { -1, 1 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(BLOOD_NIGHT, BLOOD_NIGHT, dimension);
            Deque<Candidate> draws = new ArrayDeque<>();
            draws.add(SHADOW);
            assertThrows(IllegalArgumentException.class, () -> select(other, 33, false, true, draws::remove));
            assertThrows(IllegalArgumentException.class, () -> select(other, 32, true, draws::remove));
            assertEquals(1, draws.size());
        }
    }

    private static WorldClockSnapshot at(long age) {
        return new WorldClockSnapshot(age, age, 0);
    }

    private static void assertDesertAt(long age, Candidate expected) {
        assertDraw(at(age), 33, false, true, expected == SHADOW ? 1 : 2, SHADOW, INVISIBLE_STALKER);
    }

    private static void assertDraw(WorldClockSnapshot snapshot, int y, boolean frozen, boolean desert, int winningDraw,
        Candidate... sequence) {
        Deque<Candidate> draws = new ArrayDeque<>(Arrays.asList(sequence));
        assertEquals(Optional.of(sequence[winningDraw - 1]), select(snapshot, y, frozen, desert, draws::remove));
        assertEquals(winningDraw, sequence.length - draws.size());
    }
}
