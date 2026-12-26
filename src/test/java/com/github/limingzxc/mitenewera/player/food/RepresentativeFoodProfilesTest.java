package com.github.limingzxc.mitenewera.player.food;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Completion;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Context;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.FoodUseDefinition;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.HeldStack;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Reason;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Session;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.State;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.ResistanceTier;

public class RepresentativeFoodProfilesTest {

    private final RepresentativeFoodProfiles foods = new RepresentativeFoodProfiles(64, 64, 64, 64, 64);
    private final Context normal = new Context(false, false, false, false, false, false, false);

    @Test
    public void appleRaisesSatiationNutritionAndPlantStockUsingThePreviousSugarTier() {
        Completion result = eat(foods.apple, 1, 2, 95000, ResistanceTier.LIGHT);
        assertEquals(3, result.getSatiation());
        assertEquals(3, result.getNutrition());
        LongTermNutritionRules.State nutrients = result.getIntake()
            .getState();
        assertEquals(99800, nutrients.getInsulinResistance());
        assertEquals(ResistanceTier.MEDIUM, nutrients.getResistanceTier());
        assertEquals(9000, nutrients.getPhytonutrients());
        assertEquals(1000, nutrients.getProtein());
        assertEquals(1000, nutrients.getEssentialFat());
        assertEquals(2, eat(foods.apple, 1, 2, 99800, ResistanceTier.MEDIUM).getSatiation());
    }

    @Test
    public void breadHasNoSugarOrLongTermSupplementsAndCapsBothStores() {
        Completion result = eat(foods.bread, 1, 5, 0, ResistanceTier.NONE);
        assertEquals(8, result.getRequestedSatiationGain());
        assertEquals(6, result.getSatiation());
        assertEquals(6, result.getNutrition());
        assertEquals(2, eat(foods.bread, 1, 0, 0, ResistanceTier.NONE).getNutrition());
        LongTermNutritionRules.State nutrients = result.getIntake()
            .getState();
        assertEquals(0, nutrients.getInsulinResistance());
        assertEquals(1000, nutrients.getPhytonutrients());
        assertEquals(1000, nutrients.getProtein());
        assertEquals(1000, nutrients.getEssentialFat());
    }

    @Test
    public void cookedBeefUsesNominalNutritionEvenWhenBothFoodStoresOverflow() {
        Completion result = eat(foods.cookedBeef, 5, 5, 144000, ResistanceTier.HEAVY);
        assertEquals(10, result.getRequestedSatiationGain());
        assertEquals(6, result.getSatiation());
        assertEquals(6, result.getNutrition());
        LongTermNutritionRules.State nutrients = result.getIntake()
            .getState();
        assertEquals(81000, nutrients.getProtein());
        assertEquals(1000, nutrients.getEssentialFat());
        assertEquals(1000, nutrients.getPhytonutrients());
        assertEquals(144000, nutrients.getInsulinResistance());
        assertEquals(ResistanceTier.HEAVY, nutrients.getResistanceTier());
        State nearCap = new State(1, 2, 12, new LongTermNutritionRules.State(80001, 1, 1, 0, ResistanceTier.NONE));
        Completion fullGain = eat(foods.cookedBeef, nearCap);
        assertEquals(11, fullGain.getSatiation());
        assertEquals(12, fullGain.getNutrition());
        assertEquals(
            160000,
            fullGain.getIntake()
                .getState()
                .getProtein());
    }

    @Test
    public void proteinDeficitAllowsCookedBeefAtCapacityButNeverBypassesOtherChecks() {
        HeldStack beef = held("item:minecraft/cooked_beef", 1);
        State deficient = new State(6, 6, 6, new LongTermNutritionRules.State(0, 1, 1, 0, ResistanceTier.NONE));
        State restored = new State(6, 6, 6, new LongTermNutritionRules.State(1, 0, 0, 0, ResistanceTier.NONE));
        Context confused = new Context(false, false, true, false, false, false, false);
        Context noMeat = new Context(false, false, false, true, false, false, false);
        assertEquals(Reason.CONFUSION, FoodUseRules.query(foods.cookedBeef, beef, deficient, confused));
        assertEquals(Reason.ANIMAL_CURSE, FoodUseRules.query(foods.cookedBeef, beef, deficient, noMeat));
        assertEquals(Reason.CAPACITY, FoodUseRules.query(foods.cookedBeef, beef, restored, normal));
        assertEquals(
            80000,
            eat(foods.cookedBeef, deficient).getIntake()
                .getState()
                .getProtein());
        Session session = FoodUseRules.begin(foods.cookedBeef, beef, deficient, normal)
            .getSession();
        for (int i = 0; i < 32; i++) assertEquals(Reason.ALLOWED, session.advance(beef, deficient, normal));
        assertEquals(
            Reason.CAPACITY,
            session.finish(beef, restored, normal)
                .getReason());
        assertNull(
            session.finish(beef, deficient, normal)
                .getCompletion());
    }

    @Test
    public void interruptedBeefUseCannotBeResumedOrCompletedWithAnotherStack() {
        HeldStack beef = held("item:minecraft/cooked_beef", 2);
        State state = new State(1, 2, 6, new LongTermNutritionRules.State(1, 1, 1, 0, ResistanceTier.NONE));
        Session session = FoodUseRules.begin(foods.cookedBeef, beef, state, normal)
            .getSession();
        for (int i = 0; i < 31; i++) assertEquals(Reason.ALLOWED, session.advance(beef, state, normal));
        assertEquals(Reason.INTERRUPTED, session.interrupt());
        assertEquals(Reason.ENDED, session.advance(beef, state, normal));
        assertNull(
            session.finish(beef, state, normal)
                .getCompletion());
        Session next = FoodUseRules.begin(foods.cookedBeef, beef, state, normal)
            .getSession();
        assertEquals(Reason.HELD_CHANGED, next.advance(held("item:minecraft/bread", 2), state, normal));
        assertEquals(Reason.ENDED, next.advance(beef, state, normal));
    }

    @Test
    public void wheatSeedsAddOnlySatiationAndTheFlatFatSupplement() {
        Completion result = eat(foods.seeds, 2, 3, 144000, ResistanceTier.HEAVY);
        assertEquals(3, result.getSatiation());
        assertEquals(3, result.getNutrition());
        LongTermNutritionRules.State nutrients = result.getIntake()
            .getState();
        assertEquals(3000, nutrients.getEssentialFat());
        assertEquals(1000, nutrients.getProtein());
        assertEquals(1000, nutrients.getPhytonutrients());
        assertEquals(144000, nutrients.getInsulinResistance());
        assertEquals(ResistanceTier.HEAVY, nutrients.getResistanceTier());
        State highFat = new State(5, 6, 6, new LongTermNutritionRules.State(1, 158001, 1, 0, ResistanceTier.NONE));
        assertEquals(
            160000,
            eat(foods.seeds, highFat).getIntake()
                .getState()
                .getEssentialFat());
    }

    @Test
    public void fatDeficiencyDoesNotBypassCapacityOrThePlantRestrictionForWheatSeeds() {
        HeldStack seeds = held("item:minecraft/wheat_seeds", 1);
        LongTermNutritionRules.State deficient = new LongTermNutritionRules.State(1, 0, 1, 0, ResistanceTier.NONE);
        State full = new State(6, 6, 6, deficient);
        State noNutrition = new State(6, 0, 6, deficient);
        State room = new State(5, 6, 6, deficient);
        Context noPlants = new Context(false, false, false, false, true, false, false);
        assertEquals(Reason.CAPACITY, FoodUseRules.query(foods.seeds, seeds, full, normal));
        assertEquals(Reason.CAPACITY, FoodUseRules.query(foods.seeds, seeds, noNutrition, normal));
        assertEquals(Reason.PLANT_CURSE, FoodUseRules.query(foods.seeds, seeds, room, noPlants));
        assertEquals(Reason.ALLOWED, FoodUseRules.query(foods.seeds, seeds, room, normal));
        assertEquals(
            Reason.NOT_INGESTIBLE,
            FoodUseRules.query(foods.seeds, held("item:minecraft/pumpkin_seeds", 1), room, normal));
        assertEquals(
            Reason.NOT_INGESTIBLE,
            FoodUseRules.query(foods.seeds, held("item:minecraft/melon_seeds", 1), room, normal));
    }

    @Test
    public void mushroomStewCompletesOnceAndOnlySurvivalReturnsTheBowl() {
        HeldStack stew = held("item:minecraft/mushroom_stew", 1);
        State state = new State(1, 1, 6, new LongTermNutritionRules.State(1, 2, 3, 144000, ResistanceTier.HEAVY));
        for (boolean creative : new boolean[] { false, true }) {
            Context mode = new Context(false, false, false, false, false, false, creative);
            Session session = FoodUseRules.begin(foods.mushroomStew, stew, state, mode)
                .getSession();
            assertNotNull(session);
            for (int tick = 0; tick < 32; tick++) assertEquals(Reason.ALLOWED, session.advance(stew, state, mode));
            Completion result = session.finish(stew, state, mode)
                .getCompletion();
            assertNotNull(result);
            assertEquals(3, result.getSatiation());
            assertEquals(5, result.getNutrition());
            assertEquals(creative ? 0 : 1, result.getConsumedCount());
            assertEquals(creative ? null : "item:minecraft/bowl", result.getReturnedItemId());
            LongTermNutritionRules.State nutrients = result.getIntake()
                .getState();
            assertEquals(1, nutrients.getProtein());
            assertEquals(2, nutrients.getEssentialFat());
            assertEquals(3, nutrients.getPhytonutrients());
            assertEquals(144000, nutrients.getInsulinResistance());
            assertNull(
                session.finish(stew, state, mode)
                    .getCompletion());
        }
    }

    @Test
    public void mushroomStewRejectsStacksAndRechecksCapacityBeforeReturningTheBowl() {
        String id = "item:minecraft/mushroom_stew";
        HeldStack stew = held(id, 1);
        LongTermNutritionRules.State deficient = new LongTermNutritionRules.State(0, 0, 0, 0, ResistanceTier.NONE);
        State room = new State(6, 0, 6, deficient);
        State blocked = new State(6, 1, 6, deficient);
        Context noPlants = new Context(false, false, false, false, true, false, false);
        assertEquals(Reason.INVALID_STACK, FoodUseRules.query(foods.mushroomStew, held(id, 2), room, normal));
        assertEquals(Reason.PLANT_CURSE, FoodUseRules.query(foods.mushroomStew, stew, room, noPlants));
        assertEquals(Reason.CAPACITY, FoodUseRules.query(foods.mushroomStew, stew, blocked, noPlants));
        Session session = FoodUseRules.begin(foods.mushroomStew, stew, room, normal)
            .getSession();
        assertNotNull(session);
        for (int tick = 0; tick < 31; tick++) assertEquals(Reason.ALLOWED, session.advance(stew, room, normal));
        assertNull(
            session.finish(stew, room, normal)
                .getCompletion());
        assertEquals(Reason.ALLOWED, session.advance(stew, room, normal));
        assertNull(
            session.finish(stew, blocked, normal)
                .getCompletion());
        assertNull(
            session.finish(stew, room, normal)
                .getCompletion());
    }

    @Test
    public void eachHostItemHasItsOwnLimitAndRequiresTheCorrectStack() {
        RepresentativeFoodProfiles limited = new RepresentativeFoodProfiles(4, 2, 3, 5, 16);
        State state = new State(1, 2, 6, new LongTermNutritionRules.State(1, 1, 1, 0, ResistanceTier.NONE));
        HeldStack apples = held("item:minecraft/apple", 4);
        HeldStack bread = held("item:minecraft/bread", 3);
        assertEquals(Reason.ALLOWED, FoodUseRules.query(limited.apple, apples, state, normal));
        assertEquals(Reason.INVALID_STACK, FoodUseRules.query(limited.bread, bread, state, normal));
        assertEquals(Reason.NOT_INGESTIBLE, FoodUseRules.query(limited.apple, bread, state, normal));
        assertEquals(
            Reason.ALLOWED,
            FoodUseRules.query(limited.cookedBeef, held("item:minecraft/cooked_beef", 3), state, normal));
        assertEquals(
            Reason.INVALID_STACK,
            FoodUseRules.query(limited.cookedBeef, held("item:minecraft/cooked_beef", 4), state, normal));
        assertEquals(Reason.NOT_INGESTIBLE, FoodUseRules.query(limited.cookedBeef, bread, state, normal));
        assertEquals(
            Reason.ALLOWED,
            FoodUseRules.query(limited.seeds, held("item:minecraft/wheat_seeds", 5), state, normal));
        assertEquals(
            Reason.INVALID_STACK,
            FoodUseRules.query(limited.seeds, held("item:minecraft/wheat_seeds", 6), state, normal));
    }

    private Completion eat(FoodUseDefinition food, int satiation, int nutrition, int resistance, ResistanceTier tier) {
        State state = new State(
            satiation,
            nutrition,
            6,
            new LongTermNutritionRules.State(1000, 1000, 1000, resistance, tier));
        return eat(food, state);
    }

    private Completion eat(FoodUseDefinition food, State state) {
        HeldStack held = held(food.getItemId(), 1);
        Session session = FoodUseRules.begin(food, held, state, normal)
            .getSession();
        assertNotNull(session);
        for (int i = 0; i < 32; i++) assertEquals(Reason.ALLOWED, session.advance(held, state, normal));
        Completion result = session.finish(held, state, normal)
            .getCompletion();
        assertNotNull(result);
        assertEquals(1, result.getConsumedCount());
        assertNull(result.getReturnedItemId());
        return result;
    }

    private static HeldStack held(String id, int count) {
        return new HeldStack("actor", 0, "one", 0, id, "unmodified", count);
    }
}
