package com.github.limingzxc.mitenewera.combat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.combat.HitRules.Hit;
import com.github.limingzxc.mitenewera.combat.HitRules.Kind;
import com.github.limingzxc.mitenewera.combat.HitRules.Stage;
import com.github.limingzxc.mitenewera.combat.HitRules.Window;

public class HitRulesTest {

    private final Window protectedWindow = new Window(11, 20, 6);

    @Test
    public void naturalCriticalRequiresAllSixFacts() {
        assertTrue(HitRules.isCritical(0.01F, false, false, false, false, false));
        assertFalse(HitRules.isCritical(0, false, false, false, false, false));
        assertFalse(HitRules.isCritical(1, true, false, false, false, false));
        assertFalse(HitRules.isCritical(1, false, true, false, false, false));
        assertFalse(HitRules.isCritical(1, false, false, true, false, false));
        assertFalse(HitRules.isCritical(1, false, false, false, true, false));
        assertFalse(HitRules.isCritical(1, false, false, false, false, true));
    }

    @Test
    public void pc018HandProtectionOverridesEachWeakness() {
        assertFalse(HitRules.isWeak(false, 2, 0, 1, 1));
        assertFalse(HitRules.isWeak(false, 2, 1, 0, 1));
        assertTrue(HitRules.isWeak(false, 1.99F, 0, 1, 1));
        assertTrue(HitRules.isWeak(false, 2, 0, 0, 1));
        assertTrue(HitRules.isWeak(false, 2, 0, 1, 0.99F));
        assertFalse(HitRules.isWeak(true, 1, 0, 0, 0.5F));
    }

    @Test
    public void knockbackIsAttemptedBeforeWeakAndKnockbackOnlyExits() {
        for (Kind kind : new Kind[] { Kind.WEAK, Kind.KNOCKBACK_ONLY }) {
            int[] calls = { 0 };
            Hit hit = HitRules.admit(10, kind, protectedWindow, weak -> {
                calls[0]++;
                assertEquals(kind == Kind.WEAK, weak);
                return weak;
            });
            assertEquals(1, calls[0]);
            assertEquals(kind == Kind.WEAK, hit.knockback);
            assertEquals(kind == Kind.WEAK ? Stage.WEAK : Stage.KNOCKBACK_ONLY, hit.stage);
            assertEquals(0, hit.toDefense, 0);
            assertSame(protectedWindow, hit.window);
        }
    }

    @Test
    public void pc013KeepsKnockbackButOnlyForwardsAnIncreaseOfAtLeastOne() {
        for (float amount : new float[] { 5, 6, 6.5F }) {
            Hit hit = HitRules.admit(amount, Kind.NORMAL, protectedWindow, weak -> !weak);
            assertTrue(hit.knockback);
            assertSame(protectedWindow, hit.window);
            assertEquals(amount <= 6 ? Stage.PROTECTED : Stage.SMALL_DIFFERENCE, hit.stage);
            assertEquals(0, hit.toDefense, 0);
        }
        assertEquals(1, HitRules.admit(7, Kind.NORMAL, protectedWindow, weak -> false).toDefense, 0);
        Hit nine = HitRules.admit(9, Kind.NORMAL, protectedWindow, weak -> false);
        assertEquals(Stage.DIFFERENCE, nine.stage);
        assertEquals(3, nine.toDefense, 0);
        assertEquals(11, nine.window.remaining);
        assertEquals(9, nine.window.lastDamage, 0);
        assertEquals(0, HitRules.admit(9, Kind.NORMAL, nine.window, weak -> false).toDefense, 0);
    }

    @Test
    public void halfwayRestartsTimerAndPositiveFractionsRiseToOne() {
        Hit hit = HitRules.admit(0.1F, Kind.NORMAL, new Window(10, 20, 6), weak -> false);
        assertEquals(Stage.FRESH, hit.stage);
        assertEquals(1, hit.toDefense, 0);
        assertEquals(1, hit.window.lastDamage, 0);
        assertEquals(20, hit.window.remaining);
        assertEquals(0, HitRules.admit(4, Kind.NORMAL, new Window(10, 19, 6), weak -> false).toDefense, 0);
        assertEquals(4, HitRules.admit(4, Kind.NORMAL, new Window(9, 19, 6), weak -> false).toDefense, 0);
    }

    @Test
    public void invalidOrNonPositiveInputCannotStartKnockback() {
        for (float amount : new float[] { -1, 0 }) {
            Hit hit = HitRules.admit(amount, Kind.NORMAL, protectedWindow, null);
            assertEquals(Stage.NON_POSITIVE, hit.stage);
            assertFalse(hit.knockback);
            assertSame(protectedWindow, hit.window);
        }
        assertThrows(IllegalArgumentException.class, () -> new Window(-1, 20, 6));
        assertThrows(IllegalArgumentException.class, () -> new Window(0, 20, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> HitRules.admit(Float.NaN, Kind.WEAK, protectedWindow, null));
    }
}
