package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.spawn.UnderworldSpawnRules.Entry;

/** G04-05 / WORLD-013. Base entries are fixture data, not a default spawn table. */
public class UnderworldSpawnRulesTest {

    @Test
    public void emptyBaseGetsExactlyTheThreeDocumentedGroups() {
        List<Entry> result = UnderworldSpawnRules.fromBase(Collections.emptyList());

        assertAdditions(result, 0);
    }

    @Test
    public void removesAllFiveKindsIncludingRepeatedGhoulsButKeepsWight() {
        List<Entry> base = Arrays.asList(
            new Entry("Skeleton", 10, 1, 3),
            new Entry("Zombie", 20, 1, 2),
            new Entry("Ghoul", 30, 2, 3),
            new Entry("Wight", 17, 2, 5),
            new Entry("Revenant", 40, 1, 2),
            new Entry("BoneLord", 5, 1, 1),
            new Entry("Ghoul", 6, 1, 1));

        List<Entry> result = UnderworldSpawnRules.fromBase(Collections.unmodifiableList(base));

        assertEntry(result.get(0), "Wight", 17, 2, 5);
        assertAdditions(result, 1);
    }

    @Test
    public void retainsDistinctRowsInOrderEvenWhenNamesOverlap() {
        List<Entry> base = Arrays.asList(
            new Entry("AncientBoneLord", 11, 3, 4),
            new Entry("Ghoul", 8, 1, 2),
            new Entry("CustomGhoul", 23, 1, 6),
            new Entry("CustomGhoul", 7, 2, 2),
            new Entry("CaveSpider", 9, 4, 5));

        List<Entry> result = UnderworldSpawnRules.fromBase(base);

        assertEntry(result.get(0), "AncientBoneLord", 11, 3, 4);
        assertEntry(result.get(1), "CustomGhoul", 23, 1, 6);
        assertEntry(result.get(2), "CustomGhoul", 7, 2, 2);
        assertEntry(result.get(3), "CaveSpider", 9, 4, 5);
        assertAdditions(result, 4);
    }

    @Test
    public void repeatedCallsLeaveTheBaseIntactAndReturnIndependentSnapshots() {
        Entry zombie = new Entry("Zombie", 12, 2, 3);
        Entry wight = new Entry("Wight", 7, 1, 4);
        List<Entry> base = new ArrayList<>(Arrays.asList(zombie, wight));

        List<Entry> first = UnderworldSpawnRules.fromBase(base);
        List<Entry> second = UnderworldSpawnRules.fromBase(base);

        assertEquals(Arrays.asList(zombie, wight), base);
        base.clear();
        assertEntry(first.get(0), "Wight", 7, 1, 4);
        assertAdditions(first, 1);
        assertEntry(second.get(0), "Wight", 7, 1, 4);
        assertAdditions(second, 1);
    }

    @Test
    public void resultCannotBeChangedByTheCaller() {
        List<Entry> result = UnderworldSpawnRules.fromBase(Collections.emptyList());

        assertThrows(UnsupportedOperationException.class, () -> result.remove(0));
    }

    @Test
    public void missingBaseIsDifferentFromAnEmptyBase() {
        assertThrows(NullPointerException.class, () -> UnderworldSpawnRules.fromBase(null));
    }

    @Test
    public void missingRowIsRejectedWithoutEditingEarlierRows() {
        Entry ghoul = new Entry("Ghoul", 3, 1, 2);
        List<Entry> base = new ArrayList<>(Arrays.asList(ghoul, null));

        assertThrows(NullPointerException.class, () -> UnderworldSpawnRules.fromBase(base));
        assertEquals(Arrays.asList(ghoul, null), base);
    }

    @Test
    public void missingIdCannotBecomeAnInheritedEntry() {
        assertThrows(NullPointerException.class, () -> new Entry(null, 1, 1, 1));
    }

    private static void assertAdditions(List<Entry> result, int start) {
        assertEquals(start + 3, result.size());
        assertEntry(result.get(start), "CaveSpider", 40, 1, 2);
        assertEntry(result.get(start + 1), "Longdead", 40, 1, 2);
        assertEntry(result.get(start + 2), "AncientBoneLord", 5, 1, 1);
    }

    private static void assertEntry(Entry actual, String id, int weight, int min, int max) {
        assertEquals(id, actual.id);
        assertEquals(id + " weight", weight, actual.weight);
        assertEquals(id + " minimum", min, actual.minGroupSize);
        assertEquals(id + " maximum", max, actual.maxGroupSize);
    }
}
