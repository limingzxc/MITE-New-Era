package com.github.limingzxc.mitenewera.world.spawn;

import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.BONE_LORD;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.DEMON_SPIDER;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.EARTH_ELEMENTAL;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.HELLHOUND;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.INVISIBLE_STALKER;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.NIGHTWING;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.PHASE_SPIDER;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.REVENANT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.SHADOW;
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

import com.github.limingzxc.mitenewera.world.spawn.EarthElementalSpawnRules.Ground;
import com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-27 / WORLD-010, COMBAT-010. Each queue removal consumes one weighted draw. */
public class OverworldEarthElementalSelectionTest {

    private static final WorldClockSnapshot ORDINARY = new WorldClockSnapshot(186000L, 186000L, 0);
    private static final WorldClockSnapshot BLOOD = new WorldClockSnapshot(762000L, 762000L, 0);

    public static void main(String[] args) {
        JUnitCore.main(OverworldEarthElementalSelectionTest.class.getName());
    }

    @Test
    public void allFourGroundsAllowTheFirstDrawAtY40() {
        for (Ground ground : new Ground[] { Ground.STONE, Ground.OBSIDIAN, Ground.NETHERRACK, Ground.END_STONE }) {
            assertDraw(ORDINARY, 40, ground, 1, EARTH_ELEMENTAL, WIGHT);
        }
    }

    @Test
    public void stoneDoesNotAllowY41() {
        assertDraw(ORDINARY, 41, Ground.STONE, 2, EARTH_ELEMENTAL, REVENANT, WIGHT);
    }

    @Test
    public void bloodMoonNightRelaxesNeitherHeightNorGround() {
        assertDraw(BLOOD, 40, Ground.STONE, 1, EARTH_ELEMENTAL, REVENANT);
        assertDraw(BLOOD, 41, Ground.STONE, 2, EARTH_ELEMENTAL, REVENANT);
        assertDraw(BLOOD, 40, Ground.COBBLESTONE, 2, EARTH_ELEMENTAL, REVENANT);
        assertDraw(BLOOD, 41, Ground.COBBLESTONE, 2, EARTH_ELEMENTAL, REVENANT);
    }

    @Test
    public void cobblestoneAndOtherGroundRejectOnlyTheElemental() {
        assertDraw(ORDINARY, 40, Ground.COBBLESTONE, 2, EARTH_ELEMENTAL, INVISIBLE_STALKER);
        assertDraw(ORDINARY, 40, Ground.OTHER, 2, EARTH_ELEMENTAL, INVISIBLE_STALKER);
    }

    @Test
    public void missingGroundStillAllowsTheNextCandidate() {
        assertDraw(ORDINARY, 40, null, 2, EARTH_ELEMENTAL, INVISIBLE_STALKER, WIGHT);
    }

    @Test
    public void legacyEntriesRejectElementalsAndRespectTheSuppliedBiomeFacts() {
        Deque<Candidate> noDesertFact = new ArrayDeque<>(Arrays.asList(EARTH_ELEMENTAL, SHADOW, WIGHT));
        Deque<Candidate> desert = new ArrayDeque<>(noDesertFact);
        assertEquals(Optional.of(WIGHT), select(BLOOD, 40, false, noDesertFact::remove));
        assertEquals(0, noDesertFact.size());
        assertEquals(Optional.of(SHADOW), select(BLOOD, 40, false, true, desert::remove));
        assertEquals(1, desert.size());
    }

    @Test
    public void existingCandidatesIgnoreGround() {
        Candidate[] existing = { WIGHT, REVENANT, VAMPIRE_BAT, NIGHTWING, BONE_LORD, INVISIBLE_STALKER, DEMON_SPIDER,
            PHASE_SPIDER, HELLHOUND, SHADOW };
        for (Candidate candidate : existing) {
            assertDraw(ORDINARY, 32, Ground.COBBLESTONE, 1, candidate, EARTH_ELEMENTAL);
        }
    }

    @Test
    public void newEntryKeepsFrozenAndDesertExceptionsIndependent() {
        assertBiomeDraw(false, false, REVENANT, 4);
        assertBiomeDraw(false, true, SHADOW, 3);
        assertBiomeDraw(true, false, WIGHT, 2);
        assertBiomeDraw(true, true, WIGHT, 2);
    }

    @Test
    public void firstEligibleElementalStopsMixedDraws() {
        assertDraw(ORDINARY, 39, Ground.OBSIDIAN, 3, HELLHOUND, SHADOW, EARTH_ELEMENTAL, WIGHT);
        assertDraw(ORDINARY, 40, Ground.OBSIDIAN, 3, HELLHOUND, SHADOW, EARTH_ELEMENTAL, WIGHT);
    }

    @Test
    public void elementalCanWinOnDrawSixteen() {
        Candidate[] draws = new Candidate[17];
        Arrays.fill(draws, 0, 15, SHADOW);
        draws[15] = EARTH_ELEMENTAL;
        draws[16] = WIGHT;
        assertDraw(ORDINARY, 40, Ground.END_STONE, 16, draws);
    }

    @Test
    public void mixedRejectionsLeaveDrawSeventeenUnread() {
        Deque<Candidate> draws = new ArrayDeque<>();
        for (int pair = 0; pair < 8; pair++) {
            draws.add(EARTH_ELEMENTAL);
            draws.add(SHADOW);
        }
        draws.add(WIGHT);

        assertEquals(Optional.empty(), select(ORDINARY, 40, false, false, Ground.COBBLESTONE, draws::remove));
        assertEquals(1, draws.size());
        assertEquals(WIGHT, draws.peek());
    }

    @Test
    public void allEntriesRejectOtherDimensionsBeforeDrawing() {
        for (int dimension : new int[] { -2, -1, 1, 7 }) {
            WorldClockSnapshot other = new WorldClockSnapshot(762000L, 762000L, dimension);
            Deque<Candidate> draws = new ArrayDeque<>();
            draws.add(EARTH_ELEMENTAL);
            assertThrows(IllegalArgumentException.class, () -> select(other, 40, false, draws::remove));
            assertThrows(IllegalArgumentException.class, () -> select(other, 40, false, false, draws::remove));
            assertThrows(
                IllegalArgumentException.class,
                () -> select(other, 40, false, false, Ground.STONE, draws::remove));
            assertEquals(1, draws.size());
        }
    }

    private static void assertBiomeDraw(boolean frozen, boolean desert, Candidate expected, int winningDraw) {
        Deque<Candidate> draws = new ArrayDeque<>(Arrays.asList(EARTH_ELEMENTAL, WIGHT, SHADOW, REVENANT));
        assertEquals(Optional.of(expected), select(BLOOD, 64, frozen, desert, Ground.STONE, draws::remove));
        assertEquals(winningDraw, 4 - draws.size());
    }

    private static void assertDraw(WorldClockSnapshot snapshot, int y, Ground ground, int winningDraw,
        Candidate... sequence) {
        Deque<Candidate> draws = new ArrayDeque<>(Arrays.asList(sequence));
        Optional<Candidate> result = select(snapshot, y, false, false, ground, draws::remove);
        assertEquals(Optional.of(sequence[winningDraw - 1]), result);
        assertEquals(winningDraw, sequence.length - draws.size());
    }
}
