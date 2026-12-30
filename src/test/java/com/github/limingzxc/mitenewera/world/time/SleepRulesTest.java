package com.github.limingzxc.mitenewera.world.time;

import static org.junit.Assert.*;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.SleepRules.Denial;

public class SleepRulesTest {

    @Test
    public void admissionOrderedAndIndependentOfTime() {
        assertEquals(Denial.HOSTILE, SleepRules.admission(true, true, 0, false, true, true));
        assertEquals(Denial.EXPOSED, SleepRules.admission(false, true, 0, false, true, true));
        assertEquals(Denial.STARVING, SleepRules.admission(false, false, 0, false, true, true));
        assertEquals(Denial.BLOCKED, SleepRules.admission(false, false, 1, false, true, true));
        assertEquals(Denial.POISON, SleepRules.admission(false, false, 1, true, true, true));
        assertEquals(Denial.DIGGING, SleepRules.admission(false, false, 1, true, false, true));
        assertEquals(Denial.NONE, SleepRules.admission(false, false, 1, true, false, false));
    }

    @Test
    public void coordinatedSleepRequiresAllLivingPlayersAndLateNight() {
        for (int time : new int[] { 0, 3999, 21000, 23999 }) {
            assertTrue(SleepRules.window(time, false, 2, 2));
            assertFalse(SleepRules.window(time, false, 2, 1));
            assertFalse(SleepRules.window(time, false, 0, 0));
            assertFalse(SleepRules.window(time, true, 1, 1));
        }
        for (int time : new int[] { 4000, 5000, 19000, 20999 }) assertFalse(SleepRules.window(time, false, 1, 1));
        assertEquals(8000, SleepRules.tillSunrise(21000));
        assertEquals(5000, SleepRules.tillSunrise(0));
        assertEquals(1001, SleepRules.tillSunrise(3999));
    }

    @Test
    public void interruptedTickIsCountedAndFoodPreemptsEncounter() {
        int[] calls = new int[2];
        SleepRules.Night night = new SleepRules.Night() {

            public boolean feedEveryone() {
                return ++calls[0] != 999;
            }

            public boolean encounter() {
                return ++calls[1] == 1000;
            }
        };
        assertEquals(999, SleepRules.simulate(8000, night));
        assertArrayEquals(new int[] { 999, 998 }, calls);
        assertEquals(2, SleepRules.simulate(8000, night));
        assertArrayEquals(new int[] { 1001, 1000 }, calls);
        assertEquals(0, SleepRules.simulate(0, night));
        assertThrows(IllegalArgumentException.class, () -> SleepRules.simulate(24001, night));
    }
}
