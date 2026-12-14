package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentBookCandidate.fromRegistry;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import org.junit.Test;
import org.junit.runner.JUnitCore;

/** G02-29 / ADV-001. All entries and values are synthetic. */
public class EnchantmentBookCandidateTest {

    public static void main(String[] args) {
        JUnitCore.main(EnchantmentBookCandidateTest.class.getName());
    }

    private static final class Entry {

        private final int standardWeight;
        private final int difficulty;

        private Entry(int standardWeight, int difficulty) {
            this.standardWeight = standardWeight;
            this.difficulty = difficulty;
        }
    }

    private static final ToIntFunction<Entry> WEIGHT = entry -> entry.standardWeight;
    private static final ToIntFunction<Entry> DIFFICULTY = entry -> entry.difficulty;

    @Test
    public void sparseSlotsKeepReferencesAndFacts() {
        Entry a = new Entry(7, 31);
        Entry b = new Entry(2, 9);
        List<Entry> slots = asList(null, a, null, null, b, null);
        List<EnchantmentBookCandidate<Entry>> pool = fromRegistry(slots, WEIGHT, DIFFICULTY);

        assertEquals(2, pool.size());
        assertCandidate(a, pool.get(0));
        assertCandidate(b, pool.get(1));
    }

    @Test
    public void emptyRegistriesNeverReadFactsOrAddEntries() {
        ToIntFunction<Entry> unexpected = entry -> {
            throw new AssertionError("Read a fact without a registration");
        };
        assertTrue(fromRegistry(emptyList(), unexpected, unexpected).isEmpty());
        assertTrue(fromRegistry(asList(null, null, null), unexpected, unexpected).isEmpty());
    }

    @Test
    public void mixedRegistryKeepsEveryOccupiedSlot() {
        Entry first = new Entry(3, 0);
        Entry second = new Entry(3, Integer.MAX_VALUE);
        Entry last = new Entry(0, 8);
        List<Entry> slots = asList(first, second, null, last);
        List<EnchantmentBookCandidate<Entry>> pool = fromRegistry(slots, WEIGHT, DIFFICULTY);

        assertEquals(3, pool.size());
        assertCandidate(first, pool.get(0));
        assertCandidate(second, pool.get(1));
        assertCandidate(last, pool.get(2));
    }

    @Test
    public void allThirtyEightSyntheticRegistrationsSurvive() {
        List<Entry> slots = new ArrayList<>();
        for (int i = 0; i < 38; i++) {
            slots.add(null);
            slots.add(new Entry(i + 1, 100 - i));
        }
        List<EnchantmentBookCandidate<Entry>> pool = fromRegistry(slots, WEIGHT, DIFFICULTY);

        assertEquals(38, pool.size());
        for (int i = 0; i < 38; i++) {
            assertCandidate(slots.get(2 * i + 1), pool.get(i));
        }
    }

    @Test
    public void projectionIsIndependentOfSlotChanges() {
        Entry entry = new Entry(4, 12);
        List<Entry> slots = asList(null, entry);
        List<EnchantmentBookCandidate<Entry>> pool = fromRegistry(slots, WEIGHT, DIFFICULTY);

        assertEquals(asList(null, entry), slots);
        slots.set(1, null);
        assertEquals(1, pool.size());
        assertCandidate(entry, pool.get(0));
    }

    @Test
    public void missingInputsAreRejected() {
        assertThrows(NullPointerException.class, () -> fromRegistry(null, WEIGHT, DIFFICULTY));
        assertThrows(NullPointerException.class, () -> fromRegistry(emptyList(), null, DIFFICULTY));
        assertThrows(NullPointerException.class, () -> fromRegistry(emptyList(), WEIGHT, null));
    }

    private static void assertCandidate(Entry expected, EnchantmentBookCandidate<Entry> actual) {
        assertSame(expected, actual.getEnchantment());
        assertEquals(expected.standardWeight, actual.getWeight());
        assertEquals(expected.difficulty, actual.getDifficulty());
    }
}
