package com.github.limingzxc.mitenewera.world.spawn;

import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.NIGHTWING;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.REVENANT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.VAMPIRE_BAT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate.WIGHT;
import static com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.select;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.Optional;
import java.util.function.Supplier;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.world.spawn.OverworldCandidateSelectionRules.Candidate;
import com.github.limingzxc.mitenewera.world.time.WorldClockSnapshot;

/** F03-19 / WORLD-010. The script supplies already weighted draws, in order. */
public class OverworldCandidateSelectionRulesTest {

    private static final WorldClockSnapshot ORDINARY_NIGHT = overworld(7L * 24000L + 18000L);
    private static final WorldClockSnapshot BLOOD_DAY = overworld(31L * 24000L);
    private static final WorldClockSnapshot BLOOD_NIGHT = overworld(31L * 24000L + 18000L);

    public static void main(String[] args) {
        JUnitCore.main(OverworldCandidateSelectionRulesTest.class.getName());
    }

    @Test
    public void firstDrawCanPassWithoutReadingAhead() {
        Draws draws = new Draws(WIGHT);
        assertEquals(Optional.of(WIGHT), select(ORDINARY_NIGHT, 48, false, draws));
        assertEquals(1, draws.count);
    }

    @Test
    public void sixteenthDrawCanStillPass() {
        Draws draws = afterRejections(15, NIGHTWING, REVENANT);
        assertEquals(Optional.of(REVENANT), select(ORDINARY_NIGHT, 44, false, draws));
        assertEquals(16, draws.count);
    }

    @Test
    public void sixteenRejectionsLeaveTheEligibleSeventeenthDrawUnread() {
        Draws draws = afterRejections(16, REVENANT, WIGHT);
        assertEquals(Optional.empty(), select(ORDINARY_NIGHT, 45, false, draws));
        assertEquals(16, draws.count);
    }

    @Test
    public void mixedDrawsStopAtTheFirstEligibleSpecies() {
        Draws draws = new Draws(NIGHTWING, REVENANT, VAMPIRE_BAT, WIGHT);
        assertEquals(Optional.of(VAMPIRE_BAT), select(ORDINARY_NIGHT, 48, false, draws));
        assertEquals(3, draws.count);
    }

    @Test
    public void eachSpeciesUsesItsOwnInclusiveLimit() {
        assertLimit(WIGHT, 48);
        assertLimit(REVENANT, 44);
        assertLimit(VAMPIRE_BAT, 48);
        assertLimit(NIGHTWING, 32);
    }

    @Test
    public void bloodMoonDayRejectsAllFourAboveTheirLimitsEvenWhenFrozen() {
        Draws draws = new Draws(WIGHT, REVENANT, VAMPIRE_BAT, NIGHTWING);
        assertEquals(Optional.empty(), select(BLOOD_DAY, 49, true, draws));
        assertEquals(16, draws.count);
    }

    @Test
    public void bloodMoonNightOutsideFrozenBiomesSkipsWightButAllowsTheOtherThree() {
        for (Candidate next : new Candidate[] { REVENANT, VAMPIRE_BAT, NIGHTWING }) {
            Draws draws = new Draws(WIGHT, next);
            assertEquals(Optional.of(next), select(BLOOD_NIGHT, 64, false, draws));
            assertEquals(2, draws.count);
        }
    }

    @Test
    public void frozenBloodMoonNightAllowsWightAboveItsLimit() {
        Draws draws = new Draws(WIGHT, NIGHTWING);
        assertEquals(Optional.of(WIGHT), select(BLOOD_NIGHT, 64, true, draws));
        assertEquals(1, draws.count);
    }

    @Test
    public void nextSelectionGetsItsOwnBudget() {
        Draws draws = afterRejections(16, NIGHTWING, VAMPIRE_BAT);
        assertEquals(Optional.empty(), select(ORDINARY_NIGHT, 48, false, draws));
        assertEquals(16, draws.count);
        assertEquals(Optional.of(VAMPIRE_BAT), select(ORDINARY_NIGHT, 48, false, draws));
        assertEquals(17, draws.count);
    }

    @Test
    public void otherDimensionsFailBeforeDrawing() {
        Draws draws = new Draws(REVENANT);
        WorldClockSnapshot other = new WorldClockSnapshot(0L, 0L, -1);
        assertThrows(IllegalArgumentException.class, () -> select(other, 32, false, draws));
        assertEquals(0, draws.count);
    }

    private static WorldClockSnapshot overworld(long age) {
        return new WorldClockSnapshot(age, age, 0);
    }

    private static void assertLimit(Candidate species, int limit) {
        Draws draws = new Draws(species);
        assertEquals(Optional.of(species), select(ORDINARY_NIGHT, limit, false, draws));
        assertEquals(1, draws.count);
        Draws higher = new Draws(species);
        assertEquals(species.name(), Optional.empty(), select(ORDINARY_NIGHT, limit + 1, false, higher));
        assertEquals(16, higher.count);
    }

    private static Draws afterRejections(int count, Candidate rejected, Candidate next) {
        Candidate[] sequence = new Candidate[count + 1];
        Arrays.fill(sequence, rejected);
        sequence[count] = next;
        return new Draws(sequence);
    }

    private static final class Draws implements Supplier<Candidate> {

        private final Candidate[] cycle;
        private int count;

        Draws(Candidate... cycle) {
            this.cycle = cycle;
        }

        @Override
        public Candidate get() {
            return cycle[count++ % cycle.length];
        }
    }
}
