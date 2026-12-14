package com.github.limingzxc.mitenewera.world.spawn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

/** F03-21 / WORLD-010. Each row is one independently reported habitat check. */
@RunWith(Parameterized.class)
public class WoodSpiderHabitatRulesTest {

    @Parameterized.Parameters(name = "SAWL={0}")
    public static Object[][] habitats() {
        // Sky visible, wood or leaves above, wood within radius, leaves in the area above.
        return new Object[][] {
            { "0000", false },
            { "0001", false },
            { "0010", false },
            { "0011", false },
            { "0100", false },
            { "0101", false },
            { "0110", false },
            { "0111", true },
            { "1000", false },
            { "1001", false },
            { "1010", false },
            { "1011", true },
            { "1100", false },
            { "1101", false },
            { "1110", false },
            { "1111", true } };
    }

    @Parameterized.Parameter
    public String facts;

    @Parameterized.Parameter(1)
    public boolean expected;

    public static void main(String[] args) {
        JUnitCore.main(WoodSpiderHabitatRulesTest.class.getName());
    }

    @Test
    public void checksOverworldHabitat() {
        boolean skyVisible = facts.charAt(0) == '1';
        boolean woodOrLeavesAbove = facts.charAt(1) == '1';
        boolean woodWithinRadius = facts.charAt(2) == '1';
        boolean leavesInAreaAbove = facts.charAt(3) == '1';

        assertEquals(expected, WoodSpiderHabitatRules
            .passesOverworldFilter(skyVisible, woodOrLeavesAbove, woodWithinRadius, leavesInAreaAbove));
    }
}
