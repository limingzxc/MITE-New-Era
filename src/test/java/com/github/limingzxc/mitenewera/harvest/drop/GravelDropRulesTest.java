package com.github.limingzxc.mitenewera.harvest.drop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.Decision;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.Facts;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.OrdinaryReason;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.RandomSource;
import com.github.limingzxc.mitenewera.harvest.drop.GravelDropRules.SpecialDrop;

public class GravelDropRulesTest {

    private static final String ORDINARY = "ordinary";
    private static final SpecialDrop[] MINERALS = { SpecialDrop.COPPER_NUGGET, SpecialDrop.SILVER_NUGGET,
        SpecialDrop.GOLD_NUGGET, SpecialDrop.OBSIDIAN_FRAGMENT, SpecialDrop.EMERALD_SHARD, SpecialDrop.DIAMOND_SHARD,
        SpecialDrop.MITHRIL_NUGGET, SpecialDrop.ADAMANTIUM_NUGGET };

    @Test
    public void ordinaryCausesShortCircuitWithoutRandomAndPreserveTheirPriority() {
        assertOrdinary(new Facts(1, true, false, false, 0), OrdinaryReason.VILLAGE_ROAD);
        assertOrdinary(new Facts(0, true, true, false, 3), OrdinaryReason.EXPLOSION);
        assertOrdinary(new Facts(0, false, false, false, 4), OrdinaryReason.NON_PLAYER);
        assertOrdinary(new Facts(1, false, true, true, Integer.MAX_VALUE), OrdinaryReason.VILLAGE_ROAD);
        assertOrdinary(new Facts(0, false, true, true, 0), OrdinaryReason.EXPLOSION);
    }

    @Test
    public void onlyMetadataOneIsVillageRoadAndOrdinaryRollsNeverPreselectSpecials() {
        for (int metadata = 0; metadata <= 15; metadata++) {
            Draws random = new Draws(metadata == 1 ? new int[0] : new int[] { 3 });
            Decision decision = GravelDropRules.evaluate(new Facts(metadata, true, false, false, 0), random);
            assertTrue(decision.delegatesOrdinaryDrop());
            assertEquals(
                metadata == 1 ? OrdinaryReason.VILLAGE_ROAD : OrdinaryReason.RANDOM_ROLL,
                decision.getOrdinaryReason());
            assertNull(decision.getSpecialDrop());
            random.assertBounds(metadata == 1 ? new int[0] : new int[] { 12 });
        }
    }

    @Test
    public void p04EveryFortuneEntryRollUsesItsDocumentedBoundAndExactlyThreeSpecialLabels() {
        for (int fortune = 0; fortune <= 3; fortune++) {
            int bound = 12 - 2 * fortune;
            int specials = 0;
            for (int entry = 0; entry < bound; entry++) {
                Draws random = entry < 3 ? new Draws(entry, 1, 0) : new Draws(entry);
                Decision decision = GravelDropRules.evaluate(facts(fortune, false), random);
                if (entry < 3) {
                    assertSpecial(SpecialDrop.FLINT, decision);
                    random.assertBounds(bound, 3, 16);
                    specials++;
                } else {
                    assertTrue(decision.delegatesOrdinaryDrop());
                    assertEquals(OrdinaryReason.RANDOM_ROLL, decision.getOrdinaryReason());
                    assertNull(decision.getSpecialDrop());
                    random.assertBounds(bound);
                }
            }
            assertEquals(3, specials);
        }
    }

    @Test
    public void fortuneFourAndMaximumMatchThreeForEveryCompleteRandomTrajectory() {
        List<WeightedDecision> leaves = enumerate(facts(3, false));
        assertEquals(144, leaves.size());
        for (WeightedDecision leaf : leaves) {
            for (int fortune : new int[] { 4, Integer.MAX_VALUE }) {
                Draws random = new Draws(leaf.draws);
                Decision decision = GravelDropRules.evaluate(facts(fortune, false), random);
                assertEquals(key(leaf.decision), key(decision));
                random.assertBounds(leaf.bounds);
            }
        }
    }

    @Test
    public void bothFlintFamilySelectorsAndAllSixteenFlintRollsStopAfterThreeDraws() {
        for (int family = 1; family <= 2; family++) {
            for (int flint = 0; flint < 16; flint++) {
                Draws random = new Draws(2, family, flint);
                assertSpecial(
                    flint == 0 ? SpecialDrop.FLINT : SpecialDrop.FLINT_FRAGMENT,
                    GravelDropRules.evaluate(facts(0, false), random));
                random.assertBounds(12, 3, 16);
            }
        }
    }

    @Test
    public void mineralChainKeepsOrderAndStopsOnEitherPositiveTernaryLabel() {
        for (int mineral = 0; mineral < 7; mineral++) {
            for (int stop = 1; stop <= 2; stop++) {
                int[] draws = mineralDraws(mineral, stop);
                Draws random = new Draws(draws);
                assertSpecial(MINERALS[mineral], GravelDropRules.evaluate(facts(0, false), random));
                random.assertBounds(mineralBounds(draws.length, 12));
            }
        }
    }

    @Test
    public void sevenContinuationsReachAdamantiumWithoutAnEighthMineralDraw() {
        Draws random = new Draws(new int[9]);
        assertSpecial(SpecialDrop.ADAMANTIUM_NUGGET, GravelDropRules.evaluate(facts(0, false), random));
        random.assertBounds(12, 3, 3, 3, 3, 3, 3, 3, 3);
    }

    @Test
    public void netherMapsEveryMineralWithoutExtraDraws() {
        SpecialDrop[] expected = { SpecialDrop.GOLD_NUGGET, SpecialDrop.GOLD_NUGGET, SpecialDrop.GOLD_NUGGET,
            SpecialDrop.QUARTZ_SHARD, SpecialDrop.QUARTZ_SHARD, SpecialDrop.QUARTZ_SHARD, SpecialDrop.GOLD_NUGGET,
            SpecialDrop.GOLD_NUGGET };
        for (int mineral = 0; mineral < MINERALS.length; mineral++) {
            int[] values = mineral == 7 ? new int[9] : mineralDraws(mineral, 1);
            Draws random = new Draws(values);
            assertSpecial(expected[mineral], GravelDropRules.evaluate(facts(0, true), random));
            random.assertBounds(mineralBounds(values.length, 12));
        }
    }

    @Test
    public void netherRetainsBothFlintCandidatesAndOrdinaryDelegation() {
        for (int flint = 0; flint <= 1; flint++) {
            Draws random = new Draws(0, 1, flint);
            assertSpecial(
                flint == 0 ? SpecialDrop.FLINT : SpecialDrop.FLINT_FRAGMENT,
                GravelDropRules.evaluate(facts(0, true), random));
            random.assertBounds(12, 3, 16);
        }
        Draws ordinary = new Draws(11);
        Decision decision = GravelDropRules.evaluate(facts(0, true), ordinary);
        assertTrue(decision.delegatesOrdinaryDrop());
        assertEquals(OrdinaryReason.RANDOM_ROLL, decision.getOrdinaryReason());
        assertNull(decision.getSpecialDrop());
        ordinary.assertBounds(12);
    }

    @Test
    public void exhaustiveFortuneZeroTreeHasExactDocumentedUnequalProbabilities() {
        List<WeightedDecision> leaves = enumerate(facts(0, false));
        assertEquals(150, leaves.size());
        Map<String, Fraction> expected = new HashMap<>();
        expected.put(ORDINARY, new Fraction(3, 4));
        expected.put(SpecialDrop.FLINT.name(), new Fraction(1, 96));
        expected.put(SpecialDrop.FLINT_FRAGMENT.name(), new Fraction(5, 32));
        expected.put(SpecialDrop.COPPER_NUGGET.name(), new Fraction(1, 18));
        expected.put(SpecialDrop.SILVER_NUGGET.name(), new Fraction(1, 54));
        expected.put(SpecialDrop.GOLD_NUGGET.name(), new Fraction(1, 162));
        expected.put(SpecialDrop.OBSIDIAN_FRAGMENT.name(), new Fraction(1, 486));
        expected.put(SpecialDrop.EMERALD_SHARD.name(), new Fraction(1, 1458));
        expected.put(SpecialDrop.DIAMOND_SHARD.name(), new Fraction(1, 4374));
        expected.put(SpecialDrop.MITHRIL_NUGGET.name(), new Fraction(1, 13122));
        expected.put(SpecialDrop.ADAMANTIUM_NUGGET.name(), new Fraction(1, 26244));
        assertEquals(expected, histogram(leaves));
        assertEquals(Fraction.ONE, total(histogram(leaves)));
    }

    @Test
    public void exhaustiveFortuneEntryProbabilitiesAndClampedTreesConserveAllWeight() {
        for (int fortune = 0; fortune <= 3; fortune++) {
            Map<String, Fraction> histogram = histogram(enumerate(facts(fortune, false)));
            assertEquals(new Fraction(9 - 2 * fortune, 12 - 2 * fortune), histogram.get(ORDINARY));
            assertEquals(Fraction.ONE, total(histogram));
        }
        assertEquals(histogram(enumerate(facts(3, false))), histogram(enumerate(facts(4, false))));
    }

    @Test
    public void exhaustiveNetherTreeAggregatesAllMappedBranchesAndKeepsTotalOne() {
        Map<String, Fraction> expected = new HashMap<>();
        expected.put(ORDINARY, new Fraction(3, 4));
        expected.put(SpecialDrop.FLINT.name(), new Fraction(1, 96));
        expected.put(SpecialDrop.FLINT_FRAGMENT.name(), new Fraction(5, 32));
        expected.put(SpecialDrop.GOLD_NUGGET.name(), new Fraction(703, 8748));
        expected.put(SpecialDrop.QUARTZ_SHARD.name(), new Fraction(13, 4374));
        Map<String, Fraction> actual = histogram(enumerate(facts(0, true)));
        assertEquals(expected, actual);
        assertEquals(Fraction.ONE, total(actual));
    }

    @Test
    public void missingInputsAreRejectedEvenForAnOrdinaryShortCircuit() {
        Draws untouched = new Draws();
        assertThrows(IllegalArgumentException.class, () -> GravelDropRules.evaluate(null, untouched));
        untouched.assertBounds();
        assertThrows(
            IllegalArgumentException.class,
            () -> GravelDropRules.evaluate(new Facts(1, true, false, false, 0), null));
    }

    @Test
    public void invalidFactsAreRejectedInsteadOfSilentlyNormalizingThem() {
        assertThrows(IllegalArgumentException.class, () -> new Facts(-1, true, false, false, 0));
        assertThrows(IllegalArgumentException.class, () -> new Facts(16, true, false, false, 0));
        assertThrows(IllegalArgumentException.class, () -> new Facts(0, true, false, false, -1));
        assertThrows(IllegalArgumentException.class, () -> new Facts(1, false, true, true, Integer.MIN_VALUE));
    }

    @Test
    public void everyRandomStageRejectsNegativeOrUpperBoundValuesAndFactsRemainReusable() {
        Facts facts = facts(0, false);
        List<int[]> prefixes = new ArrayList<>();
        prefixes.add(new int[0]);
        prefixes.add(new int[] { 0 });
        prefixes.add(new int[] { 0, 1 });
        for (int length = 2; length <= 8; length++) {
            prefixes.add(new int[length]);
        }
        for (int[] prefix : prefixes) {
            int bound = prefix.length == 0 ? 12 : prefix.length == 2 && prefix[1] == 1 ? 16 : 3;
            for (int invalid : new int[] { -1, bound, Integer.MAX_VALUE }) {
                int[] values = Arrays.copyOf(prefix, prefix.length + 1);
                values[prefix.length] = invalid;
                Draws random = new Draws(values);
                assertThrows(IllegalArgumentException.class, () -> GravelDropRules.evaluate(facts, random));
                int[] bounds = mineralBounds(values.length, 12);
                bounds[bounds.length - 1] = bound;
                random.assertBounds(bounds);
            }
        }
        Draws valid = new Draws(0, 0, 2);
        assertSpecial(SpecialDrop.COPPER_NUGGET, GravelDropRules.evaluate(facts, valid));
        valid.assertBounds(12, 3, 3);
    }

    private static Facts facts(int fortune, boolean netherGravel) {
        return new Facts(0, true, false, netherGravel, fortune);
    }

    private static void assertOrdinary(Facts facts, OrdinaryReason reason) {
        Draws random = new Draws();
        Decision decision = GravelDropRules.evaluate(facts, random);
        assertTrue(decision.delegatesOrdinaryDrop());
        assertEquals(reason, decision.getOrdinaryReason());
        assertNull(decision.getSpecialDrop());
        random.assertBounds();
    }

    private static void assertSpecial(SpecialDrop expected, Decision decision) {
        assertFalse(decision.delegatesOrdinaryDrop());
        assertNull(decision.getOrdinaryReason());
        assertEquals(expected, decision.getSpecialDrop());
    }

    private static int[] mineralDraws(int depth, int stop) {
        int[] draws = new int[depth + 3];
        draws[draws.length - 1] = stop;
        return draws;
    }

    private static int[] mineralBounds(int length, int entryBound) {
        int[] bounds = new int[length];
        Arrays.fill(bounds, 3);
        if (length > 0) bounds[0] = entryBound;
        return bounds;
    }

    private static String key(Decision decision) {
        return decision.delegatesOrdinaryDrop() ? ORDINARY
            : decision.getSpecialDrop()
                .name();
    }

    private static final class Draws implements RandomSource {

        private final int[] values;
        private final List<Integer> bounds = new ArrayList<>();

        private Draws(int... values) {
            this.values = values.clone();
        }

        @Override
        public int nextInt(int bound) {
            assertTrue("Unexpected random draw", bounds.size() < values.length);
            bounds.add(bound);
            return values[bounds.size() - 1];
        }

        private void assertBounds(int... expected) {
            assertEquals("All supplied draws must be consumed", values.length, bounds.size());
            assertEquals(expected.length, bounds.size());
            for (int index = 0; index < expected.length; index++) {
                assertEquals(
                    "Random bound at draw " + index,
                    expected[index],
                    bounds.get(index)
                        .intValue());
            }
        }
    }

    /** Discovers requests solely by running the public API, without duplicating its branch logic. */
    private static List<WeightedDecision> enumerate(Facts facts) {
        List<WeightedDecision> result = new ArrayList<>();
        enumerate(facts, new int[0], new int[0], Fraction.ONE, result);
        return result;
    }

    private static void enumerate(Facts facts, int[] prefix, int[] bounds, Fraction weight,
        List<WeightedDecision> result) {
        int[] cursor = { 0 };
        try {
            Decision decision = GravelDropRules.evaluate(facts, bound -> {
                if (cursor[0] == prefix.length) throw new NeedDraw(bound);
                assertEquals(bounds[cursor[0]], bound);
                return prefix[cursor[0]++];
            });
            assertEquals(prefix.length, cursor[0]);
            result.add(new WeightedDecision(decision, prefix, bounds, weight));
        } catch (NeedDraw request) {
            assertTrue("The finite rule must terminate within nine draws", prefix.length < 9);
            assertTrue(request.bound > 0 && request.bound <= 16);
            for (int value = 0; value < request.bound; value++) {
                int[] next = Arrays.copyOf(prefix, prefix.length + 1);
                int[] nextBounds = Arrays.copyOf(bounds, bounds.length + 1);
                next[prefix.length] = value;
                nextBounds[bounds.length] = request.bound;
                enumerate(facts, next, nextBounds, weight.divide(request.bound), result);
            }
        }
    }

    private static Map<String, Fraction> histogram(List<WeightedDecision> leaves) {
        Map<String, Fraction> result = new HashMap<>();
        for (WeightedDecision leaf : leaves) {
            String key = key(leaf.decision);
            Fraction previous = result.get(key);
            result.put(key, previous == null ? leaf.weight : previous.add(leaf.weight));
        }
        return result;
    }

    private static Fraction total(Map<String, Fraction> histogram) {
        Fraction result = new Fraction(0, 1);
        for (Fraction weight : histogram.values()) {
            result = result.add(weight);
        }
        return result;
    }

    private static final class WeightedDecision {

        private final Decision decision;
        private final int[] draws;
        private final int[] bounds;
        private final Fraction weight;

        private WeightedDecision(Decision decision, int[] draws, int[] bounds, Fraction weight) {
            this.decision = decision;
            this.draws = draws;
            this.bounds = bounds;
            this.weight = weight;
        }
    }

    private static final class NeedDraw extends RuntimeException {

        private static final long serialVersionUID = 1L;
        private final int bound;

        private NeedDraw(int bound) {
            this.bound = bound;
        }
    }

    /** Reduced exact rational weights keep probability checks independent of floating point tolerance. */
    private static final class Fraction {

        private static final Fraction ONE = new Fraction(1, 1);
        private final long numerator;
        private final long denominator;

        private Fraction(long numerator, long denominator) {
            long divisor = gcd(numerator, denominator);
            this.numerator = numerator / divisor;
            this.denominator = denominator / divisor;
        }

        private Fraction add(Fraction other) {
            return new Fraction(
                numerator * other.denominator + other.numerator * denominator,
                denominator * other.denominator);
        }

        private Fraction divide(int divisor) {
            return new Fraction(numerator, denominator * divisor);
        }

        private static long gcd(long first, long second) {
            while (second != 0) {
                long remainder = first % second;
                first = second;
                second = remainder;
            }
            return first;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Fraction)) return false;
            Fraction fraction = (Fraction) other;
            return numerator == fraction.numerator && denominator == fraction.denominator;
        }

        @Override
        public int hashCode() {
            return Long.hashCode(numerator) * 31 + Long.hashCode(denominator);
        }

        @Override
        public String toString() {
            return numerator + "/" + denominator;
        }
    }
}
