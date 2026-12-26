package com.github.limingzxc.mitenewera.player.progression;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.progression.DeathExperience.Drop;
import com.github.limingzxc.mitenewera.player.progression.DeathExperience.Orb;
import com.github.limingzxc.mitenewera.player.progression.DeathExperience.Pickup;

public class DeathExperienceTest {

    @Test
    public void onlyPositiveTruncatedThirdsDrop() {
        for (int xp : new int[] { -800, 0, 2 }) {
            assertNull(settle(new DeathExperience("MNEA", xp), 20));
        }
        total(3, 1);
        total(19, 6);
        total(1000, 333);
        total(Integer.MAX_VALUE, 715827882);
    }

    @Test
    public void onlyServerTickTwentyCanSettleAndOnlyOnce() {
        DeathExperience death = new DeathExperience("MNEA", 1000);
        assertNull(settle(death, 19));
        assertNull(death.settle(20, false, true, false, true, false));
        assertEquals(333, settle(death, 20).remaining());
        assertNull(settle(death, 20));
        assertNull(settle(death, 21));
        assertNull(settle(new DeathExperience("MNEA", 1000), 21));
    }

    @Test
    public void eachExcludedBranchClosesTheServerDecision() {
        for (int i = 0; i < 4; i++) {
            DeathExperience death = new DeathExperience("MNEA", 1000);
            assertNull(death.settle(20, true, i != 0, i == 1, i != 2, i == 3));
            assertNull(settle(death, 20));
        }
    }

    @Test
    public void hostSplitsCannotCreateOrLoseExperienceOnInvalidInput() {
        Drop drop = settle(new DeathExperience("MNEA", 1000), 20);
        Orb first = drop.split(101);
        assertEquals("MNEA", first.owner);
        assertEquals(-18000, Orb.INITIAL_AGE);
        assertEquals(101, first.value);
        for (int value : new int[] { -1, 0, 233, Integer.MAX_VALUE }) {
            assertThrows(IllegalArgumentException.class, () -> drop.split(value));
            assertEquals(232, drop.remaining());
        }
        Orb second = drop.split(232);
        assertEquals("MNEA", second.owner);
        assertEquals(0, drop.remaining());
        assertThrows(IllegalArgumentException.class, () -> drop.split(1));
        assertEquals(333, claim(first).xp + claim(second).xp);
    }

    @Test
    public void rejectedCollisionsLeaveOneClaimForTheOriginalUsername() {
        Orb orb = settle(new DeathExperience("MNEA", 19), 20).split(6);
        assertNull(orb.pickup("MNEB", true, true, 0, 0));
        assertNull(orb.pickup("mnea", true, true, 0, 0));
        assertNull(orb.pickup(null, true, true, 0, 0));
        assertNull(orb.pickup("MNEA", false, true, 0, 0));
        assertNull(orb.pickup("MNEA", true, false, 0, 0));
        for (int delay : new int[] { -1, 1 }) {
            assertNull(orb.pickup("MNEA", true, true, delay, 0));
            assertNull(orb.pickup("MNEA", true, true, 0, delay));
        }
        Pickup pickup = claim(orb);
        assertEquals(6, pickup.xp);
        assertEquals(2, pickup.cooldown);
        assertNull(claim(orb));
    }

    @Test
    public void originalPlayerCanRepayDebtWithOneAcceptedPickup() {
        Orb orb = settle(new DeathExperience("MNEA", 19), 20).split(6);
        assertNull(orb.pickup("MNEB", true, true, 0, 0));
        Pickup pickup = claim(orb);
        ProgressionRules.ExperienceChange result = ProgressionRules.changeExperience(-1, pickup.xp, false, 4, 3, 2);
        assertEquals(5, result.getRawXp());
        assertEquals(0, result.getLevel());
        assertEquals(3, result.getSatiation());
        assertEquals(2, result.getNutrition());
        assertNull(claim(orb));
    }

    @Test
    public void aMissingUsernameCannotTurnADeathOrbIntoAnUnownedReward() {
        assertThrows(IllegalArgumentException.class, () -> new DeathExperience(null, 1000));
        assertThrows(IllegalArgumentException.class, () -> new DeathExperience("", 1000));
    }

    private static void total(int xp, int expected) {
        Drop drop = settle(new DeathExperience("MNEA", xp), 20);
        assertEquals(expected, drop.remaining());
    }

    private static Drop settle(DeathExperience death, int tick) {
        return death.settle(tick, true, true, false, true, false);
    }

    private static Pickup claim(Orb orb) {
        return orb.pickup("MNEA", true, true, 0, 0);
    }
}
