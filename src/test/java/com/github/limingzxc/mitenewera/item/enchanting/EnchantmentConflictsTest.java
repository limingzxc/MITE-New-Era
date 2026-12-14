package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.EnchantmentConflicts.filter;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.List;

import org.junit.Test;

/** G02-21 / ADV-003. All conflicts are supplied by the fixture. */
public class EnchantmentConflictsTest {

    @Test
    public void checksEverySelectedEntry() {
        List<String> result = filter(
            asList("A", "B"),
            asList("X", "Y", "Z"),
            (entry, candidate) -> {
                return ("A".equals(entry) && "X".equals(candidate)) || ("B".equals(entry) && "Z".equals(candidate));
            });

        assertEquals(singletonList("Y"), result);
    }

    @Test
    public void preservesSurvivorsAndBothInputs() {
        List<String> selected = singletonList("A");
        List<String> remaining = asList("Z", "X", "Y", "Z");

        List<String> result = filter(selected, remaining, (entry, candidate) -> "X".equals(candidate));

        assertEquals(asList("Z", "Y", "Z"), result);
        assertEquals(singletonList("A"), selected);
        assertEquals(asList("Z", "X", "Y", "Z"), remaining);
    }

    @Test
    public void removesAllConflictingCandidates() {
        assertEquals(emptyList(), filter(singletonList("A"), asList("X", "Y"), (entry, candidate) -> true));
    }

    @Test
    public void copiesThePoolWhenNothingConflicts() {
        List<String> remaining = asList("Y", "X");
        List<String> result = filter(
            singletonList("A"),
            remaining,
            (entry, candidate) -> "Y".equals(entry) && "A".equals(candidate));

        assertNotSame(remaining, result);
        assertEquals(remaining, result);
        assertSame(remaining.get(0), result.get(0));
        remaining.set(0, "Z");
        assertEquals(asList("Y", "X"), result);
    }

    @Test
    public void emptyPoolNeedsNoConflictChecks() {
        assertEquals(
            emptyList(),
            filter(
                singletonList("A"),
                emptyList(),
                (entry, candidate) -> { throw new AssertionError("No candidate to check"); }));
    }

    @Test
    public void requiresConflictFacts() {
        assertThrows(NullPointerException.class, () -> filter(singletonList("A"), singletonList("X"), null));
    }
}
