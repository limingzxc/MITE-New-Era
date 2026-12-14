package com.github.limingzxc.mitenewera.livestock;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.JUnitCore;

import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Birth;
import com.github.limingzxc.mitenewera.livestock.LivestockBreedingRules.Condition;

public class LivestockAgeRulesTest {

    public static void main(String[] args) {
        JUnitCore.main(LivestockAgeRulesTest.class.getName());
    }

    @Test
    public void positiveAgeStopsAtZero() {
        int age = LivestockAgeRules.advance(2);
        assertEquals(1, age);
        age = LivestockAgeRules.advance(age);
        assertEquals(0, age);
        assertEquals(0, LivestockAgeRules.advance(age));
    }

    @Test
    public void negativeAgeStopsAtZero() {
        int age = LivestockAgeRules.advance(-2);
        assertEquals(-1, age);
        age = LivestockAgeRules.advance(age);
        assertEquals(0, age);
        assertEquals(0, LivestockAgeRules.advance(age));
    }

    @Test
    public void zeroStaysZero() {
        int age = 0;
        for (int step = 0; step < 10; step++) {
            age = LivestockAgeRules.advance(age);
            assertEquals(0, age);
        }
    }

    @Test
    public void integerLimitsMoveInward() {
        assertEquals(Integer.MIN_VALUE + 1, LivestockAgeRules.advance(Integer.MIN_VALUE));
        assertEquals(Integer.MAX_VALUE - 1, LivestockAgeRules.advance(Integer.MAX_VALUE));
    }

    @Test
    public void cowAgesReachZero() {
        assertAgesReachZero(LivestockBreedingRules.COW);
    }

    @Test
    public void sheepAgesReachZero() {
        assertAgesReachZero(LivestockBreedingRules.SHEEP);
    }

    @Test
    public void chickenAgesReachZero() {
        assertAgesReachZero(LivestockBreedingRules.CHICKEN);
    }

    @Test
    public void pigAgesReachZero() {
        assertAgesReachZero(LivestockBreedingRules.PIG);
    }

    private static void assertAgesReachZero(LivestockBreedingRules species) {
        Condition first = new Condition(.5f, .5f, .5f);
        Condition second = new Condition(.5f, .5f, .5f);
        Birth birth = species.afterSuccessfulBreeding(first, second);
        int firstAge = birth.getFirstParentAge();
        int secondAge = birth.getSecondParentAge();
        int youngAge = birth.getYoungAge();
        assertEquals(16000, firstAge);
        assertEquals(16000, secondAge);
        assertEquals(-64000, youngAge);

        for (int step = 1; step <= 64001; step++) {
            firstAge = LivestockAgeRules.advance(firstAge);
            secondAge = LivestockAgeRules.advance(secondAge);
            youngAge = LivestockAgeRules.advance(youngAge);
            assertEquals(Math.max(16000 - step, 0), firstAge);
            assertEquals(Math.max(16000 - step, 0), secondAge);
            assertEquals(Math.min(-64000 + step, 0), youngAge);
        }

        assertEquals(16000, birth.getFirstParentAge());
        assertEquals(16000, birth.getSecondParentAge());
        assertEquals(-64000, birth.getYoungAge());
    }
}
