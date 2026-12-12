package com.github.limingzxc.mitenewera.crafting;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules.Context;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Ingredient;
import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.CompletionIntent;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.CompletionStatus;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Observation;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.ResetReason;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.State;
import com.github.limingzxc.mitenewera.crafting.CraftingSessionRules.Status;
import com.github.limingzxc.mitenewera.crafting.OrderedCraftingRules.Grid;

public class CraftingSessionRulesTest {

    private static final CraftingRecipe RECIPE = recipe("recipe:fixture", "item:tool", 1, 100f, null);
    private static final Grid GRID = grid(1, 0);
    private static final String RESULT = "tool:variant-and-tags-v1";

    @Test
    public void p08FineCraftHasNoIntentAt136TicksAndRequiresThe137thEffectiveTick() {
        Observation current = observation(0);
        assertEquals(
            137,
            current.getQuote()
                .getTerms()
                .getPeriodTicks());
        State started = running(current, false);
        State before = advance(started, current, 136);
        assertEquals(136, before.getElapsedTicks());
        assertEquals(Status.RUNNING, before.getStatus());
        CompletionIntent incomplete = plan(before, current, 0);
        assertEquals(CompletionStatus.INCOMPLETE, incomplete.getStatus());
        assertNull(incomplete.getQuote());
        State ready = advance(before, current, 1);
        assertEquals(Status.FINISHABLE, ready.getStatus());
        assertEquals(137, ready.getElapsedTicks());
        CompletionIntent intent = plan(ready, current, 0);
        assertTrue(intent.isReady());
        assertEquals(
            40,
            intent.getQuote()
                .getTerms()
                .getXpCost());
        assertEquals(
            "item:tool",
            intent.getQuote()
                .getMatch()
                .getRecipe()
                .getOutputId());
        assertEquals(0, started.getElapsedTicks());
    }

    @Test
    public void selectingDoesNotStartOrAdvanceAndCannotBeStartedTwice() {
        Observation current = observation(0);
        State ready = CraftingSessionRules.select(current);
        State idleTick = tick(ready, current, true);
        assertEquals(Status.READY, idleTick.getStatus());
        assertEquals(0, idleTick.getElapsedTicks());
        State running = CraftingSessionRules.start(ready, false);
        assertThrows(IllegalArgumentException.class, () -> CraftingSessionRules.start(running, false));
        assertEquals(Status.READY, ready.getStatus());
    }

    @Test
    public void energyPauseAndProceedPauseKeepElapsedAndResumeOnlyWithBothGates() {
        State state = advance(running(observation(0), false), observation(0), 10);
        Observation hungry = observation(0, 3, context(40, false, .02f, false), RESULT);
        State paused = tick(state, hungry, true);
        assertEquals(Status.PAUSED, paused.getStatus());
        assertEquals(10, paused.getElapsedTicks());
        State stillPaused = tick(paused, observation(0), false);
        assertEquals(Status.PAUSED, stillPaused.getStatus());
        assertEquals(10, stillPaused.getElapsedTicks());
        State resumed = tick(stillPaused, observation(0), true);
        assertEquals(Status.RUNNING, resumed.getStatus());
        assertEquals(11, resumed.getElapsedTicks());
    }

    @Test
    public void noEnergyMayStartAValidQuoteButItCannotAdvance() {
        Observation hungry = observation(0, 3, context(40, false, .02f, false), RESULT);
        assertTrue(
            hungry.getQuote()
                .canStart());
        State paused = tick(running(hungry, false), hungry, true);
        assertEquals(Status.PAUSED, paused.getStatus());
        assertEquals(0, paused.getElapsedTicks());
    }

    @Test
    public void resultKeyOrSelectedQualityChangesResetRatherThanPause() {
        State mid = advance(running(observation(0), false), observation(0), 20);
        State changedKey = tick(mid, observation(1, 3, goodContext(), "tool:other-tags"), true);
        assertReset(changedKey, ResetReason.RESULT_CHANGED);
        State changedQuality = tick(mid, observation(1, 2, goodContext(), RESULT), true);
        assertReset(changedQuality, ResetReason.RESULT_CHANGED);
        assertSame(changedQuality, tick(changedQuality, observation(2), true));
    }

    @Test
    public void outputItemOrCountChangeResetsEvenWithAnIncorrectlyReusedResultKey() {
        State state = advance(running(observation(0), false), observation(0), 5);
        Observation otherItem = observe(
            recipe("recipe:other", "item:other", 1, 100f, null),
            GRID,
            goodContext(),
            3,
            RESULT,
            1);
        Observation otherCount = observe(
            recipe("recipe:other", "item:tool", 2, 100f, null),
            GRID,
            goodContext(),
            3,
            RESULT,
            1);
        assertReset(tick(state, otherItem, true), ResetReason.RESULT_CHANGED);
        assertReset(tick(state, otherCount, true), ResetReason.RESULT_CHANGED);
    }

    @Test
    public void equivalentInputVersionIncreaseRetainsProgressInsteadOfBlanketResetting() {
        State state = advance(running(observation(3), false), observation(3), 12);
        Observation largerInputStack = observe(RECIPE, grid(20, 0), goodContext(), 3, RESULT, 4);
        State advanced = tick(state, largerInputStack, true);
        assertEquals(Status.RUNNING, advanced.getStatus());
        assertEquals(13, advanced.getElapsedTicks());
        assertEquals(4, advanced.getInputVersion());
        assertEquals(12, state.getElapsedTicks());
        assertEquals(3, state.getInputVersion());
    }

    @Test
    public void oldInputVersionResetsAndChangedPeriodOrXpTermsUseExplicitProjectResetPolicy() {
        State state = advance(running(observation(3), false), observation(3), 12);
        assertReset(tick(state, observation(2), true), ResetReason.STALE_INPUT);
        Observation faster = observation(4, 3, context(40, true, .5f, false), RESULT);
        assertReset(tick(state, faster, true), ResetReason.TERMS_CHANGED);
        CraftingRecipe cheaper = new CraftingRecipe(
            "recipe:exempt",
            0,
            Collections.singletonList("D02 fixture"),
            1,
            1,
            Collections.singletonList(new Ingredient("item:ore", 0)),
            true,
            "item:tool",
            1,
            100f,
            7,
            null,
            null,
            true,
            false);
        Observation feeChanged = observe(cheaper, GRID, goodContext(), 3, RESULT, 4);
        assertEquals(
            137,
            feeChanged.getQuote()
                .getTerms()
                .getPeriodTicks());
        assertEquals(
            0,
            feeChanged.getQuote()
                .getTerms()
                .getXpCost());
        assertReset(tick(state, feeChanged, true), ResetReason.TERMS_CHANGED);
    }

    @Test
    public void explicitCancelCloseAndInvalidActionClearProgressAndCannotResurrect() {
        State state = advance(running(observation(0), true), observation(0), 5);
        State cancelled = CraftingSessionRules.cancel(state);
        assertReset(cancelled, ResetReason.CANCELLED);
        assertSame(cancelled, CraftingSessionRules.cancel(cancelled));
        assertSame(cancelled, tick(cancelled, observation(1), true));
        assertReset(CraftingSessionRules.tick(state, observation(0), true, false, true), ResetReason.CONTAINER_CLOSED);
        assertReset(CraftingSessionRules.tick(state, observation(0), true, true, false), ResetReason.ACTION_INVALID);
    }

    @Test
    public void quoteFailuresClearSessionIncludingXpDamageWebAndMissingStation() {
        State state = advance(running(observation(0), false), observation(0), 5);
        Observation xpLow = observation(1, 3, context(39, true, .02f, false), RESULT);
        Observation damaged = observe(RECIPE, grid(1, 1), goodContext(), 3, RESULT, 1);
        Observation web = observation(1, 3, context(40, true, .02f, true), RESULT);
        Observation missingStation = observe(
            recipe("recipe:bench", "item:tool", 1, 100f, 2f),
            GRID,
            goodContext(),
            3,
            RESULT,
            1);
        for (Observation rejected : new Observation[] { xpLow, damaged, web, missingStation }) {
            assertFalse(
                rejected.getQuote()
                    .canStart());
            assertReset(tick(state, rejected, true), ResetReason.QUOTE_REJECTED);
        }
        State initiallyRejected = CraftingSessionRules.select(xpLow);
        assertReset(initiallyRejected, ResetReason.QUOTE_REJECTED);
        assertEquals(CompletionStatus.INCOMPLETE, plan(initiallyRejected, observation(2), 0).getStatus());
    }

    @Test
    public void finishableStateNeverRunsPastThePeriodWhileAwaitingExternalCommit() {
        Observation current = observation(0);
        State full = finishable(current, false);
        State waited = advance(full, current, 1000);
        assertEquals(Status.FINISHABLE, waited.getStatus());
        assertEquals(137, waited.getElapsedTicks());
        assertTrue(plan(waited, current, 0).isReady());
    }

    @Test
    public void earnedFullPeriodIsNotRemovedByTheTickEnergyOrProceedGateAtCompletion() {
        State full = finishable(observation(0), false);
        Observation hungry = observation(0, 3, context(40, false, .02f, false), RESULT);
        State held = tick(full, hungry, false);
        assertEquals(Status.FINISHABLE, held.getStatus());
        assertEquals(137, held.getElapsedTicks());
        CompletionIntent intent = plan(held, hungry, 0);
        assertTrue(intent.isReady());
        assertFalse(
            intent.getQuote()
                .canAdvance());
        assertEquals(
            40,
            intent.getQuote()
                .getTerms()
                .getXpCost());
    }

    @Test
    public void completionRejectsStaleRevisionsVersionsAndFreshlyInvalidFactsWithoutTerms() {
        Observation current = observation(5);
        State full = finishable(current, false);
        CompletionIntent oldSession = CraftingSessionRules
            .planCompletion(full, current, full.getRevision() - 1, 5, 0, true, true);
        assertRejected(CompletionStatus.STALE_SESSION, oldSession);
        CompletionIntent oldGrid = CraftingSessionRules
            .planCompletion(full, current, full.getRevision(), 4, 0, true, true);
        assertRejected(CompletionStatus.STALE_INPUT, oldGrid);
        assertRejected(CompletionStatus.STALE_INPUT, plan(full, observation(4), 0));
        assertRejected(
            CompletionStatus.REVALIDATION_FAILED,
            plan(full, observation(6, 3, context(39, true, .02f, false), RESULT), 0));
        assertRejected(
            CompletionStatus.REVALIDATION_FAILED,
            plan(full, observation(6, 3, goodContext(), "tool:changed"), 0));
        assertRejected(
            CompletionStatus.REVALIDATION_FAILED,
            CraftingSessionRules.planCompletion(full, current, full.getRevision(), 5, 0, false, true));
        assertRejected(
            CompletionStatus.REVALIDATION_FAILED,
            CraftingSessionRules.planCompletion(full, current, full.getRevision(), 5, 0, true, false));
        assertEquals(Status.FINISHABLE, full.getStatus());
        assertEquals(137, full.getElapsedTicks());
    }

    @Test
    public void equivalentFreshInputCanBeRevalidatedAtCompletionWithoutAnotherTick() {
        State full = finishable(observation(5), false);
        Observation equivalent = observe(RECIPE, grid(8, 0), goodContext(), 3, RESULT, 6);
        CompletionIntent intent = plan(full, equivalent, 8);
        assertTrue(intent.isReady());
        assertEquals(
            8,
            intent.getQuote()
                .getMatch()
                .getGrid()
                .getCells()
                .get(0)
                .getCount());
        State committed = CraftingSessionRules.acknowledgeCompletion(full, intent, true);
        assertEquals(6, committed.getInputVersion());
        assertEquals(8, committed.getLastCommittedRequestId());
    }

    @Test
    public void failedExternalTransactionKeepsTheExactCurrentStateAndCanRetry() {
        Observation current = observation(0);
        State full = finishable(current, false);
        CompletionIntent intent = plan(full, current, 4);
        assertSame(full, CraftingSessionRules.acknowledgeCompletion(full, intent, false));
        assertTrue(plan(full, current, 4).isReady());
        assertEquals(-1, full.getLastCommittedRequestId());
    }

    @Test
    public void paidCraftStopsEvenInContinuousModeAndCurrentStateRejectsOldRequestOrIntent() {
        Observation current = observation(0);
        State full = finishable(current, true);
        CompletionIntent intent = plan(full, current, 7);
        State committed = CraftingSessionRules.acknowledgeCompletion(full, intent, true);
        assertEquals(Status.COMPLETED, committed.getStatus());
        assertEquals(0, committed.getElapsedTicks());
        assertFalse(committed.continuesWhenFree());
        assertSame(committed, tick(committed, current, true));
        assertRejected(CompletionStatus.REPLAYED_REQUEST, plan(committed, current, 7));
        assertRejected(CompletionStatus.REPLAYED_REQUEST, plan(committed, current, 2));
        assertRejected(CompletionStatus.INCOMPLETE, plan(committed, current, 8));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingSessionRules.acknowledgeCompletion(committed, intent, true));
    }

    @Test
    public void zeroFeeContinuousCraftClearsTicksAndRequotesInputsForTheNextCycle() {
        Observation free = observation(0, 2, context(0, true, 0f, false), RESULT);
        assertEquals(
            100,
            free.getQuote()
                .getTerms()
                .getPeriodTicks());
        assertEquals(
            0,
            free.getQuote()
                .getTerms()
                .getXpCost());
        State full = finishable(free, true);
        State next = CraftingSessionRules.acknowledgeCompletion(full, plan(full, free, 0), true);
        assertEquals(Status.AWAITING_INPUT, next.getStatus());
        assertEquals(0, next.getElapsedTicks());
        assertTrue(next.continuesWhenFree());
        assertRejected(CompletionStatus.REPLAYED_REQUEST, plan(next, free, 0));
        assertRejected(CompletionStatus.INCOMPLETE, plan(next, free, 1));
        State staleInputs = advance(next, free, 100);
        assertEquals(Status.AWAITING_INPUT, staleInputs.getStatus());
        assertEquals(0, staleInputs.getElapsedTicks());
        assertRejected(CompletionStatus.INCOMPLETE, plan(staleInputs, free, 1));
        Observation consumed = observe(
            RECIPE,
            new Grid(1, 1, Collections.singletonList(null)),
            context(0, true, 0f, false),
            2,
            RESULT,
            1);
        assertReset(tick(next, consumed, true), ResetReason.QUOTE_REJECTED);
        Observation freshInputs = observation(1, 2, context(0, true, 0f, false), RESULT);
        State resumed = tick(staleInputs, freshInputs, true);
        assertEquals(Status.RUNNING, resumed.getStatus());
        assertEquals(1, resumed.getElapsedTicks());
        State second = advance(resumed, freshInputs, 99);
        assertTrue(plan(second, freshInputs, 1).isReady());
    }

    @Test
    public void zeroFeeSingleModeStopsAndPlansCannotCrossBetweenEquivalentSessionObjects() {
        Observation free = observation(0, 2, goodContext(), RESULT);
        State single = finishable(free, false);
        CompletionIntent intent = plan(single, free, 0);
        State committed = CraftingSessionRules.acknowledgeCompletion(single, intent, true);
        assertEquals(Status.COMPLETED, committed.getStatus());
        State another = finishable(free, false);
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingSessionRules.acknowledgeCompletion(another, intent, true));
        State refreshed = tick(single, free, true);
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingSessionRules.acknowledgeCompletion(refreshed, intent, true));
    }

    @Test
    public void invalidPublicInputsAndRejectedIntentAcknowledgmentFailBeforeChangingState() {
        Observation current = observation(0);
        State running = running(current, false);
        assertThrows(IllegalArgumentException.class, () -> CraftingSessionRules.select(null));
        assertThrows(IllegalArgumentException.class, () -> CraftingSessionRules.start(null, false));
        assertThrows(IllegalArgumentException.class, () -> CraftingSessionRules.cancel(null));
        assertThrows(IllegalArgumentException.class, () -> CraftingSessionRules.tick(running, null, true, true, true));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingSessionRules.observe(null, GRID, goodContext(), 3, RESULT, 0));
        assertThrows(IllegalArgumentException.class, () -> observe(RECIPE, GRID, goodContext(), 3, " ", 0));
        assertThrows(IllegalArgumentException.class, () -> observe(RECIPE, GRID, goodContext(), 3, RESULT, -1));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingSessionRules.planCompletion(running, current, -1, 0, 0, true, true));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingSessionRules.planCompletion(running, current, 0, -1, 0, true, true));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingSessionRules.planCompletion(running, current, 0, 0, -1, true, true));
        assertThrows(
            IllegalArgumentException.class,
            () -> CraftingSessionRules.acknowledgeCompletion(running, plan(running, current, 0), true));
        assertEquals(Status.RUNNING, running.getStatus());
        assertEquals(0, running.getElapsedTicks());
    }

    private static Observation observation(long version) {
        return observation(version, 3, goodContext(), RESULT);
    }

    private static Observation observation(long version, int quality, Context context, String key) {
        return observe(RECIPE, GRID, context, quality, key, version);
    }

    private static Observation observe(CraftingRecipe recipe, Grid grid, Context context, int quality, String key,
        long version) {
        return CraftingSessionRules
            .observe(new OrderedCraftingRules(Collections.singletonList(recipe)), grid, context, quality, key, version);
    }

    private static Context goodContext() {
        return context(40, true, .02f, false);
    }

    private static Context context(int rawXp, boolean energy, float bonus, boolean web) {
        return new Context(rawXp, 0, 7, energy, web, false, 0f, bonus, 0f, false, false, 0);
    }

    private static Grid grid(int count, int damage) {
        return new Grid(1, 1, Collections.singletonList(new Stack("item:ore", 0, count, damage)));
    }

    private static CraftingRecipe recipe(String id, String output, int count, float difficulty, Float bench) {
        return new CraftingRecipe(
            id,
            0,
            Collections.singletonList("synthetic-fixture:D02-01"),
            1,
            1,
            Collections.singletonList(new Ingredient("item:ore", 0)),
            true,
            output,
            count,
            difficulty,
            7,
            bench,
            null,
            false,
            false);
    }

    private static State running(Observation observation, boolean continuous) {
        return CraftingSessionRules.start(CraftingSessionRules.select(observation), continuous);
    }

    private static State advance(State state, Observation observation, int count) {
        for (int index = 0; index < count; index++) state = tick(state, observation, true);
        return state;
    }

    private static State tick(State state, Observation observation, boolean proceed) {
        return CraftingSessionRules.tick(state, observation, proceed, true, true);
    }

    private static State finishable(Observation observation, boolean continuous) {
        return advance(
            running(observation, continuous),
            observation,
            observation.getQuote()
                .getTerms()
                .getPeriodTicks());
    }

    private static CompletionIntent plan(State state, Observation current, long request) {
        return CraftingSessionRules
            .planCompletion(state, current, state.getRevision(), current.getInputVersion(), request, true, true);
    }

    private static void assertRejected(CompletionStatus expected, CompletionIntent intent) {
        assertEquals(expected, intent.getStatus());
        assertFalse(intent.isReady());
        assertNull(intent.getQuote());
    }

    private static void assertReset(State state, ResetReason reason) {
        assertEquals(Status.RESET, state.getStatus());
        assertEquals(0, state.getElapsedTicks());
        assertEquals(reason, state.getResetReason());
        assertFalse(state.continuesWhenFree());
    }
}
