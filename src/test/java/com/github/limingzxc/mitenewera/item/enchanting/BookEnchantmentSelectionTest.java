package com.github.limingzxc.mitenewera.item.enchanting;

import static com.github.limingzxc.mitenewera.item.enchanting.BookEnchantmentSelection.forOrdinaryBook;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map.Entry;
import java.util.function.IntUnaryOperator;

import org.junit.Test;

/** G02-17 / ADV-003. Entries pair a synthetic enchantment identity with its already generated level. */
public class BookEnchantmentSelectionTest {

    private static final Entry<String, Integer> A = new SimpleImmutableEntry<>("A", 2);
    private static final Entry<String, Integer> B = new SimpleImmutableEntry<>("B", 5);
    private static final Entry<String, Integer> C = new SimpleImmutableEntry<>("C", 1);
    private static final IntUnaryOperator NO_DRAW = bound -> {
        throw new AssertionError("Unexpected draw with bound " + bound);
    };

    @Test
    public void singleEntryRequestsConversionWithoutDrawing() {
        assertConversion(forOrdinaryBook(Collections.singletonList(B), NO_DRAW), B, 5);
    }

    @Test
    public void twoEntriesAllowEitherOriginalEntry() {
        assertDraw(Arrays.asList(A, C), 0, A, 2);
        assertDraw(Arrays.asList(A, C), 1, C, 1);
    }

    @Test
    public void firstEntryKeepsItsOriginalLevel() {
        assertDraw(Arrays.asList(A, B, C), 0, A, 2);
    }

    @Test
    public void middleEntryKeepsItsOriginalLevel() {
        assertDraw(Arrays.asList(A, B, C), 1, B, 5);
    }

    @Test
    public void lastEntryKeepsItsOriginalLevel() {
        assertDraw(Arrays.asList(A, B, C), 2, C, 1);
    }

    @Test
    public void emptyListRequestsNothingWithoutDrawing() {
        BookEnchantmentSelection<?> result = forOrdinaryBook(Collections.emptyList(), NO_DRAW);
        assertFalse(
            result.getRetained()
                .isPresent());
        assertFalse(result.requestsEnchantedBook());
    }

    @Test
    public void rejectsMoreThanThreeEntriesBeforeDrawing() {
        assertThrows(IllegalArgumentException.class, () -> forOrdinaryBook(Arrays.asList(A, B, C, A), NO_DRAW));
    }

    @Test
    public void rejectsOutOfRangeDraws() {
        assertThrows(IllegalArgumentException.class, () -> forOrdinaryBook(Arrays.asList(A, B), n -> -1));
        assertThrows(IllegalArgumentException.class, () -> forOrdinaryBook(Arrays.asList(A, B, C), n -> n));
    }

    @Test
    public void rejectsMissingInputsBeforeDrawing() {
        assertThrows(NullPointerException.class, () -> forOrdinaryBook(null, NO_DRAW));
        assertThrows(NullPointerException.class, () -> forOrdinaryBook(Arrays.asList(A, null), NO_DRAW));
        assertThrows(NullPointerException.class, () -> forOrdinaryBook(Collections.singletonList(B), null));
    }

    private static void assertDraw(List<Entry<String, Integer>> entries, int index, Entry<String, Integer> expected,
        int level) {
        Object[] original = entries.toArray();
        int[] calls = { 0 };
        BookEnchantmentSelection<Entry<String, Integer>> result = forOrdinaryBook(entries, bound -> {
            assertEquals(original.length, bound);
            calls[0]++;
            return index;
        });
        assertEquals(1, calls[0]);
        assertEquals(Arrays.asList(original), entries);
        assertConversion(result, expected, level);
    }

    private static void assertConversion(BookEnchantmentSelection<Entry<String, Integer>> result,
        Entry<String, Integer> expected, int level) {
        assertTrue(result.requestsEnchantedBook());
        Entry<String, Integer> retained = result.getRetained()
            .get();
        assertSame(expected, retained);
        assertEquals(
            level,
            retained.getValue()
                .intValue());
    }
}
