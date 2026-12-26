package com.github.limingzxc.mitenewera.production.kiln;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class KilnRewardTest {

    @Test
    public void actualUnitsOnlyIncludingPartialAndRepeatedPickup() {
        for (int value : new int[] { 0, 3, Short.MAX_VALUE }) {
            KilnReward reward = new KilnReward(value);
            for (int stocked = 0; stocked <= 8; stocked++) {
                for (int moved = 0; moved <= stocked; moved++) {
                    int left = stocked - moved;
                    assertEquals(moved * value, reward.experience(stocked, left));
                    assertEquals(0, reward.experience(left, left));
                    assertEquals(stocked * value, reward.experience(stocked, left) + reward.experience(left, 0));
                }
            }
        }
    }

    @Test
    public void impossibleCountsAndValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new KilnReward(-1));
        assertThrows(IllegalArgumentException.class, () -> new KilnReward(32768));
        KilnReward reward = new KilnReward(2);
        assertThrows(IllegalArgumentException.class, () -> reward.experience(9, 7));
        assertThrows(IllegalArgumentException.class, () -> reward.experience(0, 1));
        assertThrows(IllegalArgumentException.class, () -> reward.experience(0, -1));
    }

    @Test
    public void hopperOrbPreservesDirectionAndScalesEachComponent() {
        assertEquals(-.04, KilnReward.orbMotion(-.2), 1e-12);
        assertEquals(.06, KilnReward.orbMotion(.3), 1e-12);
        assertEquals(0, KilnReward.orbMotion(0), 0);
    }
}
