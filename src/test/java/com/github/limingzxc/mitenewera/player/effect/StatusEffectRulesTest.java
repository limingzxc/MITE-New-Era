package com.github.limingzxc.mitenewera.player.effect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.effect.StatusEffectRules.Action;
import com.github.limingzxc.mitenewera.player.effect.StatusEffectRules.Effect;
import com.github.limingzxc.mitenewera.player.effect.StatusEffectRules.Tick;
import com.github.limingzxc.mitenewera.player.effect.StatusEffectRules.Type;

public class StatusEffectRulesTest {

    @Test
    public void pc011ChecksRemainingPoisonDurationBeforeDecrementing() {
        Effect poison = new Effect(Type.POISON, 0, 101);
        Tick first = StatusEffectRules.advance(poison, true, true);
        assertEquals(Action.NONE, first.getAction());
        assertEquals(
            100,
            first.getRemaining()
                .getDuration());
        Tick second = StatusEffectRules.advance(first.getRemaining(), true, true);
        assertEquals(Action.POISON_DAMAGE, second.getAction());
        assertEquals(1.0f, second.getAmount(), 0.0f);
        assertEquals(
            99,
            second.getRemaining()
                .getDuration());
        assertEquals(101, poison.getDuration());
    }

    @Test
    public void periodicEffectsUseTheirDocumentedIntervalsAndJavaShiftCounts() {
        assertEquals(50, StatusEffectRules.interval(Type.REGENERATION, 0));
        assertEquals(25, StatusEffectRules.interval(Type.REGENERATION, 1));
        assertEquals(100, StatusEffectRules.interval(Type.POISON, 0));
        assertEquals(50, StatusEffectRules.interval(Type.POISON, 1));
        assertEquals(40, StatusEffectRules.interval(Type.WITHER, 0));
        assertEquals(20, StatusEffectRules.interval(Type.WITHER, 1));
        assertEquals(1, StatusEffectRules.interval(Type.POISON, 7));
        assertEquals(1, StatusEffectRules.interval(Type.REGENERATION, 31));
        assertEquals(100, StatusEffectRules.interval(Type.POISON, 32));
        assertEquals(1, StatusEffectRules.interval(Type.POISON, -1));
        assertEquals(1, StatusEffectRules.interval(Type.HUNGER, 0));
        assertEquals(-1, StatusEffectRules.interval(Type.ABSORPTION, 0));
        assertEquals(-1, StatusEffectRules.interval(Type.CONFUSION, 0));
    }

    @Test
    public void theLastDurationTickCanActThenExpires() {
        Tick poison = StatusEffectRules.advance(new Effect(Type.POISON, 7, 1), true, true);
        assertEquals(Action.POISON_DAMAGE, poison.getAction());
        assertEquals(
            0,
            poison.getRemaining()
                .getDuration());
        assertFalse(poison.isActive());
        Tick expired = StatusEffectRules.advance(poison.getRemaining(), true, true);
        assertEquals(Action.NONE, expired.getAction());
        assertEquals(0.0f, expired.getAmount(), 0.0f);
        assertEquals(
            0,
            expired.getRemaining()
                .getDuration());
    }

    @Test
    public void nonpositiveDurationsDoNotActOrDecrement() {
        for (int duration : new int[] { 0, -1, Integer.MIN_VALUE }) {
            Effect effect = new Effect(Type.HUNGER, 0, duration);
            assertFalse(StatusEffectRules.isReady(effect));
            Tick tick = StatusEffectRules.advance(effect, true, true);
            assertEquals(Action.NONE, tick.getAction());
            assertFalse(tick.isActive());
            assertSame(effect, tick.getRemaining());
        }
    }

    @Test
    public void hungerActsEveryRemainingTickAndOnlyRequestsHungerForPlayers() {
        Tick first = StatusEffectRules.advance(new Effect(Type.HUNGER, 1, 2), true, true);
        Tick second = StatusEffectRules.advance(first.getRemaining(), true, true);
        assertEquals(Action.ADD_HUNGER, first.getAction());
        assertEquals(0.05f, first.getAmount(), 0.0f);
        assertEquals(Action.ADD_HUNGER, second.getAction());
        assertEquals(0.05f, second.getAmount(), 0.0f);
        assertFalse(second.isActive());
        Tick notPlayer = StatusEffectRules.advance(new Effect(Type.HUNGER, 1, 2), true, false);
        assertEquals(Action.NONE, notPlayer.getAction());
        assertEquals(
            1,
            notPlayer.getRemaining()
                .getDuration());
    }

    @Test
    public void regenerationRequestsOneHealOnlyBelowMaximumAndNeverAddsHunger() {
        Effect regeneration = new Effect(Type.REGENERATION, 0, 50);
        Tick hurt = StatusEffectRules.advance(regeneration, true, true);
        assertEquals(Action.HEAL, hurt.getAction());
        assertEquals(1.0f, hurt.getAmount(), 0.0f);
        Tick full = StatusEffectRules.advance(regeneration, false, true);
        assertEquals(Action.NONE, full.getAction());
        assertEquals(0.0f, full.getAmount(), 0.0f);
        assertEquals(
            49,
            full.getRemaining()
                .getDuration());
    }

    @Test
    public void poisonAndWitherDoNotApplyALeaveOneHealthGate() {
        Tick poison = StatusEffectRules.advance(new Effect(Type.POISON, 0, 100), true, true);
        Tick wither = StatusEffectRules.advance(new Effect(Type.WITHER, 0, 40), true, true);
        assertEquals(Action.POISON_DAMAGE, poison.getAction());
        assertEquals(Action.WITHER_DAMAGE, wither.getAction());
        assertEquals(1.0f, poison.getAmount(), 0.0f);
        assertEquals(1.0f, wither.getAmount(), 0.0f);
    }

    @Test
    public void nonperiodicEffectsExpireWithoutCreatingAnAction() {
        for (Type type : new Type[] { Type.ABSORPTION, Type.CONFUSION }) {
            Tick tick = StatusEffectRules.advance(new Effect(type, 2, 1), true, true);
            assertEquals(Action.NONE, tick.getAction());
            assertEquals(0.0f, tick.getAmount(), 0.0f);
            assertFalse(tick.isActive());
        }
    }

    @Test
    public void pc011SameStrengthNeverShortensButLongerStrengthDoesNotAddDurations() {
        Effect current = new Effect(Type.POISON, 1, 100);
        assertSame(current, StatusEffectRules.merge(current, new Effect(Type.POISON, 1, 80)));
        assertSame(current, StatusEffectRules.merge(current, new Effect(Type.POISON, 1, 100)));
        Effect longer = StatusEffectRules.merge(current, new Effect(Type.POISON, 1, 150));
        assertEquals(1, longer.getAmplifier());
        assertEquals(150, longer.getDuration());
        assertEquals(100, current.getDuration());
    }

    @Test
    public void pc011StrongerReplacesStrengthAndDurationAndWeakerCannotExtend() {
        Effect current = new Effect(Type.POISON, 1, 100);
        Effect stronger = StatusEffectRules.merge(current, new Effect(Type.POISON, 2, 20));
        assertEquals(2, stronger.getAmplifier());
        assertEquals(20, stronger.getDuration());
        assertSame(stronger, StatusEffectRules.merge(stronger, new Effect(Type.POISON, 1, 1000)));
        assertEquals(1, current.getAmplifier());
    }

    @Test
    public void incomingPoisonUsesCoverageTimesOneHalfThenFloatTruncationBeforeMerge() {
        Effect incoming = new Effect(Type.POISON, 1, 101);
        Effect prepared = StatusEffectRules.prepareIncoming(incoming, 0.5f);
        assertNotSame(incoming, prepared);
        assertEquals(75, prepared.getDuration());
        assertEquals(101, incoming.getDuration());
        Effect current = new Effect(Type.POISON, 1, 80);
        assertSame(current, StatusEffectRules.merge(current, prepared));
        assertEquals(
            101,
            StatusEffectRules.prepareIncoming(incoming, 0.0f)
                .getDuration());
        assertEquals(
            50,
            StatusEffectRules.prepareIncoming(incoming, 1.0f)
                .getDuration());
    }

    @Test
    public void incomingPoisonKeepsFloat32ScalingAndSignedDurationSemantics() {
        assertEquals(
            12582912,
            StatusEffectRules.prepareIncoming(new Effect(Type.POISON, 0, 16777217), 0.5f)
                .getDuration());
        assertEquals(
            -75,
            StatusEffectRules.prepareIncoming(new Effect(Type.POISON, 0, -101), 0.5f)
                .getDuration());
        assertEquals(
            0,
            StatusEffectRules.prepareIncoming(new Effect(Type.POISON, 0, 1), 1.0f)
                .getDuration());
    }

    @Test
    public void silverDoesNotShortenOtherEffectTypes() {
        for (Type type : Type.values()) {
            if (type != Type.POISON) {
                Effect effect = new Effect(type, 1, 101);
                assertSame(effect, StatusEffectRules.prepareIncoming(effect, 1.0f));
            }
        }
    }

    @Test
    public void biologicalLifeAdmissionOnlyRestrictsRegenerationPoisonAndWither() {
        for (Type type : Type.values()) {
            assertTrue(StatusEffectRules.isApplicable(type, true));
            boolean restricted = type == Type.REGENERATION || type == Type.POISON || type == Type.WITHER;
            assertEquals(!restricted, StatusEffectRules.isApplicable(type, false));
        }
    }

    @Test
    public void absorptionCallbacksAreSeparateFromMaximumHealthAndMerging() {
        Effect absorption = new Effect(Type.ABSORPTION, 1, 100);
        assertEquals(8, StatusEffectRules.absorptionAdded(absorption));
        assertEquals(-8, StatusEffectRules.absorptionRemoved(absorption));
        Effect stronger = StatusEffectRules.merge(absorption, new Effect(Type.ABSORPTION, 2, 20));
        assertEquals(2, stronger.getAmplifier());
        assertEquals(12, StatusEffectRules.absorptionAdded(stronger));
        assertEquals(-12, StatusEffectRules.absorptionRemoved(stronger));
        assertEquals(0, StatusEffectRules.absorptionAdded(new Effect(Type.CONFUSION, 1, 100)));
    }

    @Test
    public void clearingUniqueEffectsRequestsOnlyTheAbsorptionRemovalCallback() {
        Effect absorption = new Effect(Type.ABSORPTION, 1, 100);
        assertEquals(
            -8,
            StatusEffectRules.absorptionCleared(Arrays.asList(new Effect(Type.POISON, 0, 100), absorption)));
        assertEquals(0, StatusEffectRules.absorptionCleared(Collections.<Effect>emptyList()));
        assertEquals(0, StatusEffectRules.absorptionCleared(Arrays.asList(new Effect(Type.CONFUSION, 1, 100))));
    }

    @Test
    public void invalidCoverageIsRejectedInsteadOfSilentlyNormalized() {
        for (float invalid : new float[] { Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -0.01f,
            1.01f }) {
            expectInvalid(() -> StatusEffectRules.prepareIncoming(new Effect(Type.POISON, 0, 100), invalid));
        }
    }

    @Test
    public void mismatchedTypesDuplicateClearEntriesAndMissingInputsAreRejected() {
        Effect poison = new Effect(Type.POISON, 0, 100);
        expectInvalid(() -> StatusEffectRules.merge(poison, new Effect(Type.WITHER, 0, 100)));
        expectInvalid(() -> StatusEffectRules.absorptionCleared(Arrays.asList(poison, poison)));
        expectInvalid(() -> StatusEffectRules.absorptionCleared(Arrays.asList(poison, null)));
        expectInvalid(() -> StatusEffectRules.absorptionCleared(null));
        expectInvalid(() -> new Effect(null, 0, 0));
        expectInvalid(() -> StatusEffectRules.isApplicable(null, true));
        expectInvalid(() -> StatusEffectRules.interval(null, 0));
        expectInvalid(() -> StatusEffectRules.isReady(null));
        expectInvalid(() -> StatusEffectRules.advance(null, true, true));
        expectInvalid(() -> StatusEffectRules.prepareIncoming(null, 0.0f));
        expectInvalid(() -> StatusEffectRules.merge(null, poison));
        expectInvalid(() -> StatusEffectRules.merge(poison, null));
        expectInvalid(() -> StatusEffectRules.absorptionAdded(null));
        expectInvalid(() -> StatusEffectRules.absorptionRemoved(null));
    }

    private static void expectInvalid(Runnable action) {
        try {
            action.run();
            fail("Expected explicit boundary rejection");
        } catch (IllegalArgumentException expected) {
            assertTrue(
                expected.getMessage()
                    .length() > 0);
        }
    }
}
