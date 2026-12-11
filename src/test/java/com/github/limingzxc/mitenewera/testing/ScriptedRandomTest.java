package com.github.limingzxc.mitenewera.testing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class ScriptedRandomTest {

    @Test
    public void returnsValuesInOrderAndTracksConsumption() {
        ScriptedRandom random = new ScriptedRandom(2, 0);

        assertEquals(2, random.nextInt(3));
        assertEquals(0, random.nextInt(5));
        assertEquals(2, random.getCalls());
        assertEquals(0, random.getRemaining());
    }

    @Test
    public void rejectsUnexpectedDrawsAndOutOfRangeValues() {
        ScriptedRandom exhausted = new ScriptedRandom(0);
        exhausted.nextInt(1);
        assertThrows(AssertionError.class, () -> exhausted.nextInt(1));

        ScriptedRandom invalid = new ScriptedRandom(2);
        assertThrows(AssertionError.class, () -> invalid.nextInt(2));
    }

    @Test
    public void rejectsNonPositiveBounds() {
        assertThrows(IllegalArgumentException.class, () -> new ScriptedRandom(0).nextInt(0));
    }
}
