package com.github.limingzxc.mitenewera.player.food;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.github.limingzxc.mitenewera.content.ContentCatalog;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Evidence;
import com.github.limingzxc.mitenewera.content.ContentCatalog.FoodDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;
import com.github.limingzxc.mitenewera.content.R196MinimalContent;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.BeginResult;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Completion;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Context;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.FinishResult;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.FoodUseDefinition;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.HeldStack;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Reason;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Session;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.State;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.EffectKind;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.ResistanceTier;

public class FoodUseRulesTest {

    private static final Context NORMAL = new Context(false, false, false, false, false, false, false);
    private static final HeldStack HELD = held("actor", 0, "instance", 0, "item:food", "nbt:one", 2);

    @Test
    public void bodyChecksPrecedeMissingItemsAndAlwaysEdibleCapacity() {
        State full = state(6, 6);
        FoodUseDefinition always = definition(2, 1, 1000, false, false, false, true, false, false, false, false, null);
        assertEquals(
            Reason.UNDERWATER,
            FoodUseRules.query(null, null, full, new Context(true, false, true, false, false, false, false)));
        assertEquals(
            Reason.CONFUSION,
            FoodUseRules.query(always, HELD, full, new Context(false, false, true, false, false, false, false)));
        assertEquals(
            Reason.ALLOWED,
            FoodUseRules.query(always, HELD, full, new Context(true, true, false, false, false, false, false)));
    }

    @Test
    public void emptyMismatchedAndOverLimitStacksHaveNoSession() {
        FoodUseDefinition food = ordinary(2, 1, 0);
        assertBeginRejected(Reason.EMPTY_HAND, food, null, state(0, 0), NORMAL);
        assertBeginRejected(
            Reason.EMPTY_HAND,
            food,
            held("actor", 0, "instance", 0, "item:food", "x", 0),
            state(0, 0),
            NORMAL);
        assertBeginRejected(
            Reason.NOT_INGESTIBLE,
            food,
            held("actor", 0, "instance", 0, "item:other", "x", 1),
            state(0, 0),
            NORMAL);
        assertBeginRejected(
            Reason.INVALID_STACK,
            food,
            held("actor", 0, "instance", 0, "item:food", "x", 65),
            state(0, 0),
            NORMAL);
    }

    @Test
    public void zeroValueFoodPassesFullCapacity() {
        assertEquals(Reason.ALLOWED, FoodUseRules.query(ordinary(0, 0, 0), HELD, state(6, 6), NORMAL));
        assertEquals(Reason.CAPACITY, FoodUseRules.query(ordinary(0, 0, 1), HELD, state(6, 6), NORMAL));
    }

    @Test
    public void deficientProteinAndPhytonutrientsAllowTheirFoodAtFullCapacity() {
        FoodUseDefinition protein = definition(1, 1, 0, true, false, false, false, false, false, false, false, null);
        FoodUseDefinition plant = definition(1, 1, 0, false, false, true, false, false, false, false, false, null);
        assertEquals(
            Reason.ALLOWED,
            FoodUseRules.query(protein, HELD, state(6, 6, nutrition(0, 10, 10, 0, ResistanceTier.NONE)), NORMAL));
        assertEquals(
            Reason.ALLOWED,
            FoodUseRules.query(plant, HELD, state(6, 6, nutrition(10, 10, 0, 0, ResistanceTier.NONE)), NORMAL));
        assertEquals(
            Reason.CAPACITY,
            FoodUseRules.query(protein, HELD, state(6, 6, nutrition(10, 10, 0, 0, ResistanceTier.NONE)), NORMAL));
    }

    @Test
    public void fatDeficiencyDoesNotGrantCapacityException() {
        FoodUseDefinition fat = definition(1, 1, 0, false, true, false, false, false, false, false, false, null);
        assertEquals(
            Reason.CAPACITY,
            FoodUseRules.query(fat, HELD, state(6, 6, nutrition(10, 0, 10, 0, ResistanceTier.NONE)), NORMAL));
    }

    @Test
    public void capacityBranchesPreserveTheirPriority() {
        assertEquals(Reason.ALLOWED, FoodUseRules.query(ordinary(2, 1, 0), HELD, state(5, 6), NORMAL));
        assertEquals(Reason.CAPACITY, FoodUseRules.query(ordinary(0, 1, 0), HELD, state(5, 6), NORMAL));
        assertEquals(Reason.CAPACITY, FoodUseRules.query(ordinary(2, 1, 0), HELD, state(6, 1), NORMAL));
        assertEquals(Reason.ALLOWED, FoodUseRules.query(ordinary(2, 1, 0), HELD, state(6, 0), NORMAL));
        assertEquals(Reason.ALLOWED, FoodUseRules.query(ordinary(0, 1, 0), HELD, state(6, 1), NORMAL));
        assertEquals(Reason.CAPACITY, FoodUseRules.query(ordinary(0, 0, 1), HELD, state(5, 0), NORMAL));
    }

    @Test
    public void dietaryTagsAreIndependentAndAlwaysEdibleStillChecksCurses() {
        FoodUseDefinition mixed = definition(1, 1, 0, false, false, false, true, true, true, true, false, null);
        assertEquals(
            Reason.ANIMAL_CURSE,
            FoodUseRules.query(mixed, HELD, state(6, 6), new Context(false, false, false, true, true, true, false)));
        assertEquals(
            Reason.PLANT_CURSE,
            FoodUseRules.query(mixed, HELD, state(6, 6), new Context(false, false, false, false, true, true, false)));
        assertEquals(
            Reason.DRINK_CURSE,
            FoodUseRules.query(mixed, HELD, state(6, 6), new Context(false, false, false, false, false, true, false)));
    }

    @Test
    public void ordinaryCapacityFailurePrecedesCurseRejection() {
        FoodUseDefinition plant = definition(1, 1, 0, false, false, false, false, false, true, false, false, null);
        assertEquals(
            Reason.CAPACITY,
            FoodUseRules.query(plant, HELD, state(6, 6), new Context(false, false, false, false, true, false, false)));
    }

    @Test
    public void unresolvedCatalogFoodItemsCannotBeActivatedByKnownProfiles() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new FoodUseDefinition(
                R196MinimalContent.create(),
                "item:red_apple",
                false,
                false,
                true,
                false,
                false,
                null));
        assertThrows(
            IllegalArgumentException.class,
            () -> new FoodUseDefinition(
                R196MinimalContent.create(),
                "item:copper_ingot",
                false,
                false,
                false,
                false,
                false,
                null));
    }

    @Test
    public void unknownReturnedContainerIsRejectedBeforeUse() {
        assertThrows(
            IllegalArgumentException.class,
            () -> definition(2, 1, 0, false, false, false, false, false, false, false, false, "item:unknown"));
    }

    @Test
    public void beginningAndEarlyFinishDoNotProduceRewards() {
        FoodUseDefinition food = ordinary(2, 1, 0);
        Session session = begin(food, state(0, 0), NORMAL);
        assertEquals(0, session.getTicksUsed());
        assertNull(
            session.finish(HELD, state(0, 0), NORMAL)
                .getCompletion());
        assertEquals(
            Reason.NOT_READY,
            session.finish(HELD, state(0, 0), NORMAL)
                .getReason());
        advance(session, 31, HELD, state(0, 0), NORMAL);
        assertEquals(
            Reason.NOT_READY,
            session.finish(HELD, state(0, 0), NORMAL)
                .getReason());
        session.advance(HELD, state(0, 0), NORMAL);
        Completion result = session.finish(HELD, state(0, 0), NORMAL)
            .getCompletion();
        assertEquals(2, result.getSatiation());
        assertEquals(1, result.getNutrition());
        assertEquals(1, result.getConsumedCount());
    }

    @Test
    public void finishCanEmitOnlyOneCompletionPlan() {
        Session session = begin(ordinary(2, 1, 0), state(0, 0), NORMAL);
        advance(session, 32, HELD, state(0, 0), NORMAL);
        assertEquals(
            Reason.ALLOWED,
            session.finish(HELD, state(0, 0), NORMAL)
                .getReason());
        FinishResult second = session.finish(HELD, state(0, 0), NORMAL);
        assertEquals(Reason.ENDED, second.getReason());
        assertNull(second.getCompletion());
        assertEquals(Reason.ENDED, session.advance(HELD, state(0, 0), NORMAL));
        assertEquals(Reason.ENDED, session.interrupt());
    }

    @Test
    public void extraTicksCannotOverflowOrGrantExtraIntakes() {
        Session session = begin(ordinary(2, 1, 0), state(0, 0), NORMAL);
        advance(session, 100, HELD, state(0, 0), NORMAL);
        assertEquals(32, session.getTicksUsed());
        assertEquals(
            1,
            session.finish(HELD, state(0, 0), NORMAL)
                .getCompletion()
                .getConsumedCount());
    }

    @Test
    public void interruptAtReadyTimeReturnsNoContainerAndCannotResume() {
        FoodUseDefinition food = definition(
            2,
            1,
            0,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            "item:bowl");
        Session session = begin(food, state(0, 0), NORMAL);
        advance(session, 32, HELD, state(0, 0), NORMAL);
        assertEquals(Reason.INTERRUPTED, session.interrupt());
        assertEquals(
            Reason.ENDED,
            session.finish(HELD, state(0, 0), NORMAL)
                .getReason());
        assertNull(
            session.finish(HELD, state(0, 0), NORMAL)
                .getCompletion());
    }

    @Test
    public void finishRevalidatesEveryHeldIdentityField() {
        HeldStack[] changed = { null, held("other", 0, "instance", 0, "item:food", "nbt:one", 2),
            held("actor", 1, "instance", 0, "item:food", "nbt:one", 2),
            held("actor", 0, "other", 0, "item:food", "nbt:one", 2),
            held("actor", 0, "instance", 1, "item:food", "nbt:one", 2),
            held("actor", 0, "instance", 0, "item:other", "nbt:one", 2),
            held("actor", 0, "instance", 0, "item:food", "nbt:two", 2),
            held("actor", 0, "instance", 0, "item:food", "nbt:one", 1) };
        for (HeldStack current : changed) {
            Session session = begin(ordinary(2, 1, 0), state(0, 0), NORMAL);
            advance(session, 32, HELD, state(0, 0), NORMAL);
            FinishResult result = session.finish(current, state(0, 0), NORMAL);
            assertEquals(Reason.HELD_CHANGED, result.getReason());
            assertNull(result.getCompletion());
            assertEquals(
                Reason.ENDED,
                session.finish(HELD, state(0, 0), NORMAL)
                    .getReason());
        }
    }

    @Test
    public void advanceCancelsPermanentlyWhenHeldStackChanges() {
        Session session = begin(ordinary(2, 1, 0), state(0, 0), NORMAL);
        assertEquals(Reason.HELD_CHANGED, session.advance(null, state(0, 0), NORMAL));
        assertEquals(0, session.getTicksUsed());
        assertEquals(Reason.ENDED, session.advance(HELD, state(0, 0), NORMAL));
    }

    @Test
    public void finishRechecksCurrentCapacityAndBodyState() {
        Session session = begin(ordinary(2, 1, 0), state(0, 0), NORMAL);
        advance(session, 32, HELD, state(0, 0), NORMAL);
        assertEquals(
            Reason.CAPACITY,
            session.finish(HELD, state(6, 6), NORMAL)
                .getReason());
        Session confused = begin(ordinary(2, 1, 0), state(0, 0), NORMAL);
        advance(confused, 32, HELD, state(0, 0), NORMAL);
        FinishResult rejected = confused
            .finish(HELD, state(0, 0), new Context(false, false, true, false, false, false, false));
        assertEquals(Reason.CONFUSION, rejected.getReason());
        assertNull(rejected.getCompletion());
    }

    @Test
    public void advanceRechecksNewDietaryCurse() {
        FoodUseDefinition animal = definition(2, 1, 0, false, false, false, false, true, false, false, false, null);
        Session session = begin(animal, state(0, 0), NORMAL);
        assertEquals(
            Reason.ANIMAL_CURSE,
            session.advance(HELD, state(0, 0), new Context(false, false, false, true, false, false, false)));
        assertEquals(Reason.ENDED, session.advance(HELD, state(0, 0), NORMAL));
    }

    @Test
    public void completionUsesCurrentFoodStateInsteadOfBeginningSnapshot() {
        Session session = begin(ordinary(2, 1, 0), state(0, 0), NORMAL);
        advance(session, 32, HELD, state(0, 0), NORMAL);
        Completion result = session.finish(HELD, state(4, 3), NORMAL)
            .getCompletion();
        assertEquals(6, result.getSatiation());
        assertEquals(4, result.getNutrition());
    }

    @Test
    public void crossingToMediumResistanceUsesOldTierForThisMouthful() {
        State before = state(0, 0, nutrition(10, 10, 10, 95000, ResistanceTier.LIGHT));
        Completion result = finish(ordinary(2, 1, 1000), before, NORMAL);
        assertEquals(2, result.getRequestedSatiationGain());
        assertEquals(2, result.getSatiation());
        assertEquals(
            99800,
            result.getIntake()
                .getState()
                .getInsulinResistance());
        assertEquals(
            ResistanceTier.MEDIUM,
            result.getIntake()
                .getState()
                .getResistanceTier());
        assertEquals(
            EffectKind.CONFUSION,
            result.getIntake()
                .getEffects()
                .get(0)
                .getKind());
        assertEquals(
            2,
            result.getIntake()
                .getEffects()
                .get(0)
                .getAmplifier());
        assertEquals(
            400,
            result.getIntake()
                .getEffects()
                .get(0)
                .getDuration());
    }

    @Test
    public void existingMediumTierReducesPositiveSugarBelowOneThousandByOne() {
        State before = state(0, 0, nutrition(10, 10, 10, 96000, ResistanceTier.MEDIUM));
        assertEquals(2, finish(ordinary(2, 1, 0), before, NORMAL).getSatiation());
        assertEquals(1, finish(ordinary(2, 1, 1), before, NORMAL).getSatiation());
        assertEquals(1, finish(ordinary(2, 1, 999), before, NORMAL).getSatiation());
        assertEquals(1, finish(ordinary(2, 1, 1000), before, NORMAL).getSatiation());
    }

    @Test
    public void negativeSatiationGainIsPreservedAndNutritionIsSeparatelyCapped() {
        State before = state(0, 5, nutrition(10, 10, 10, 144000, ResistanceTier.HEAVY));
        Completion result = finish(ordinary(1, 3, 3000), before, NORMAL);
        assertEquals(-2, result.getRequestedSatiationGain());
        assertEquals(-2, result.getSatiation());
        assertEquals(6, result.getNutrition());
        assertEquals(
            2,
            result.getIntake()
                .getEffects()
                .size());
        assertEquals(
            EffectKind.POISON,
            result.getIntake()
                .getEffects()
                .get(1)
                .getKind());
        assertEquals(
            300,
            result.getIntake()
                .getEffects()
                .get(1)
                .getDuration());
    }

    @Test
    public void clippedNutritionStillGrantsNominalLongTermSupplementsAndSeedFat() {
        FoodUseDefinition food = definition(2, 3, 0, true, true, true, false, false, false, false, true, null);
        State before = state(0, 5, nutrition(159000, 1, 10, 0, ResistanceTier.NONE));
        Completion result = finish(food, before, NORMAL);
        assertEquals(6, result.getNutrition());
        assertEquals(
            24000,
            result.getIntake()
                .getRequestedProteinGain());
        assertEquals(
            26000,
            result.getIntake()
                .getRequestedFatGain());
        assertEquals(
            160000,
            result.getIntake()
                .getState()
                .getProtein());
        assertEquals(
            26001,
            result.getIntake()
                .getState()
                .getEssentialFat());
        assertEquals(
            24010,
            result.getIntake()
                .getState()
                .getPhytonutrients());
    }

    @Test
    public void finishedFoodReturnsOneExplicitContainerRequest() {
        FoodUseDefinition food = definition(
            2,
            1,
            0,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            "item:bowl");
        Completion result = finish(food, state(0, 0), NORMAL);
        assertEquals(1, result.getConsumedCount());
        assertEquals("item:bowl", result.getReturnedItemId());
        assertNull(finish(ordinary(2, 1, 0), state(0, 0), NORMAL).getReturnedItemId());
    }

    @Test
    public void creativeCompletesFoodEffectsWithoutConsumingOrProducingContainer() {
        FoodUseDefinition food = definition(
            2,
            1,
            1000,
            false,
            false,
            true,
            false,
            false,
            true,
            false,
            false,
            "item:bowl");
        Context creative = new Context(false, false, false, false, false, false, true);
        Completion result = finish(food, state(0, 0), creative);
        assertEquals(2, result.getSatiation());
        assertEquals(1, result.getNutrition());
        assertEquals(
            4800,
            result.getIntake()
                .getState()
                .getInsulinResistance());
        assertEquals(
            8010,
            result.getIntake()
                .getState()
                .getPhytonutrients());
        assertEquals(0, result.getConsumedCount());
        assertNull(result.getReturnedItemId());
    }

    @Test
    public void malformedStateAndIdentityAreRejected() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new State(7, 0, 6, nutrition(1, 1, 1, 0, ResistanceTier.NONE)));
        assertThrows(
            IllegalArgumentException.class,
            () -> new State(0, -1, 6, nutrition(1, 1, 1, 0, ResistanceTier.NONE)));
        assertThrows(IllegalArgumentException.class, () -> held(" ", 0, "instance", 0, "item:food", "x", 1));
        assertThrows(IllegalArgumentException.class, () -> held("actor", -1, "instance", 0, "item:food", "x", 1));
        assertThrows(IllegalArgumentException.class, () -> FoodUseRules.query(ordinary(2, 1, 0), HELD, null, NORMAL));
    }

    private static FoodUseDefinition ordinary(int satiation, int nutrition, int sugar) {
        return definition(satiation, nutrition, sugar, false, false, false, false, false, false, false, false, null);
    }

    private static FoodUseDefinition definition(int satiation, int nutrition, int sugar, boolean protein, boolean fat,
        boolean phytonutrients, boolean always, boolean animal, boolean plant, boolean drink, boolean seeds,
        String container) {
        Evidence evidence = new Evidence(
            Availability.ACTIVE,
            ContentCatalog.RULESET_SCOPE,
            Collections.singletonList("B04-01-test-fixture"),
            Collections.singletonList("SURV-009/010/011"),
            Collections.<String>emptyList(),
            Collections.singletonList("Synthetic ordinary-food fixture"));
        FoodDefinition food = new FoodDefinition(
            "food:fixture",
            evidence,
            satiation,
            nutrition,
            sugar,
            protein,
            fat,
            phytonutrients);
        ContentCatalog catalog = new ContentCatalog(
            "b04-test-v1",
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.singletonList(food),
            Arrays.asList(
                new ItemDefinition("item:food", evidence, 64, Collections.emptyList(), "food:fixture"),
                new ItemDefinition("item:bowl", evidence, 16, Collections.emptyList(), null)));
        return new FoodUseDefinition(catalog, "item:food", always, animal, plant, drink, seeds, container);
    }

    private static HeldStack held(String actor, int slot, String instance, long revision, String item,
        String fingerprint, int count) {
        return new HeldStack(actor, slot, instance, revision, item, fingerprint, count);
    }

    private static LongTermNutritionRules.State nutrition(int protein, int fat, int phytonutrients, int resistance,
        ResistanceTier tier) {
        return new LongTermNutritionRules.State(protein, fat, phytonutrients, resistance, tier);
    }

    private static State state(int satiation, int nutrition) {
        return state(satiation, nutrition, nutrition(10, 10, 10, 0, ResistanceTier.NONE));
    }

    private static State state(int satiation, int nutrition, LongTermNutritionRules.State longTerm) {
        return new State(satiation, nutrition, 6, longTerm);
    }

    private static Session begin(FoodUseDefinition food, State state, Context context) {
        BeginResult result = FoodUseRules.begin(food, HELD, state, context);
        assertEquals(Reason.ALLOWED, result.getReason());
        return result.getSession();
    }

    private static void advance(Session session, int ticks, HeldStack held, State state, Context context) {
        for (int tick = 0; tick < ticks; tick++) assertEquals(Reason.ALLOWED, session.advance(held, state, context));
    }

    private static Completion finish(FoodUseDefinition food, State state, Context context) {
        Session session = begin(food, state, context);
        advance(session, 32, HELD, state, context);
        FinishResult result = session.finish(HELD, state, context);
        assertEquals(Reason.ALLOWED, result.getReason());
        return result.getCompletion();
    }

    private static void assertBeginRejected(Reason expected, FoodUseDefinition food, HeldStack held, State state,
        Context context) {
        BeginResult result = FoodUseRules.begin(food, held, state, context);
        assertEquals(expected, result.getReason());
        assertNull(result.getSession());
    }
}
