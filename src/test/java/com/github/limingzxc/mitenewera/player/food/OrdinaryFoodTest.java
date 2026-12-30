package com.github.limingzxc.mitenewera.player.food;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.limingzxc.mitenewera.content.R196MinimalContent;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Completion;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Context;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.FoodUseDefinition;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.HeldStack;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Reason;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Session;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.State;

public class OrdinaryFoodTest {

    private static final Context NORMAL = new Context(false, false, false, false, false, false, false);

    @Test
    public void appleRestoresEnergyWithOneSupplementAndNoProgressReset() {
        PlayerState owner = empty();
        assertFalse(owner.hasFoodEnergy());
        Completion meal = eat(OrdinaryFood.RED_APPLE, owner);
        assertEquals(1, meal.getConsumedCount());
        assertNull(meal.getReturnedItemId());
        assertTrue(owner.hasFoodEnergy());
        assertEquals(2, owner.getSatiation());
        assertEquals(1, owner.getNutrition());
        assertEquals(4800, owner.getInsulinResistance());
        assertEquals(0, owner.getResistanceTier());
        assertEquals(8003, owner.getPhytonutrients());
        assertEquals(1, owner.getProtein());
        assertEquals(2, owner.getEssentialFat());
        assertEquals(1.25f, owner.getHunger(), 0);
        assertEquals(.75f, owner.getNutritionOnlyHunger(), 0);
        assertEquals(.5f, owner.getHealProgress(), 0);
        assertEquals(.25f, owner.getStarveProgress(), 0);
        PlayerState restored = PlayerState.createNewPlayer();
        restored.readFromNBT(owner.toNBT());
        assertEquals(owner.toNBT(), restored.toNBT());
    }

    @Test
    public void breadUsesCurrentCapacityAndHasNoSugarOrNutrientTags() {
        for (int xp : new int[] { 0, 200 }) {
            PlayerState owner = empty();
            owner.changeExperience(xp, false, 6);
            eat(OrdinaryFood.BREAD, owner);
            assertEquals(xp == 0 ? 6 : 8, owner.getSatiation());
            assertEquals(2, owner.getNutrition());
            assertEquals(0, owner.getInsulinResistance());
            assertEquals(1, owner.getProtein());
            assertEquals(2, owner.getEssentialFat());
            assertEquals(3, owner.getPhytonutrients());
        }
    }

    @Test
    public void crossingResistanceThresholdOnlyPenalizesTheNextEligibleApple() {
        PlayerState owner = empty();
        owner.setInsulinResistance(95000, 1);
        eat(OrdinaryFood.RED_APPLE, owner);
        assertEquals(2, owner.getSatiation());
        assertEquals(99800, owner.getInsulinResistance());
        assertEquals(2, owner.getResistanceTier());
        eat(OrdinaryFood.RED_APPLE, owner);
        assertEquals(3, owner.getSatiation());
        assertEquals(2, owner.getNutrition());
        assertEquals(104600, owner.getInsulinResistance());
        assertEquals(16003, owner.getPhytonutrients());
    }

    @Test
    public void fullStoresOnlyAdmitTheRelevantDeficiency() {
        PlayerState owner = PlayerState.createNewPlayer();
        owner.setLongTermNutrition(0, 0, 0);
        FoodUseDefinition bread = OrdinaryFood.BREAD.bind(64);
        assertEquals(
            Reason.CAPACITY,
            FoodUseRules.query(bread, held(bread), OrdinaryFood.current(owner, false), NORMAL));
        eat(OrdinaryFood.RED_APPLE, owner);
        assertEquals(6, owner.getSatiation());
        assertEquals(6, owner.getNutrition());
        assertEquals(8000, owner.getPhytonutrients());
        FoodUseDefinition apple = OrdinaryFood.RED_APPLE.bind(64);
        assertEquals(
            Reason.CAPACITY,
            FoodUseRules.query(apple, held(apple), OrdinaryFood.current(owner, false), NORMAL));
    }

    @Test
    public void finalTickPreflightChecksLiveCapacityAndDoesNotCommit() {
        PlayerState owner = empty();
        FoodUseDefinition apple = OrdinaryFood.RED_APPLE.bind(64);
        HeldStack stack = held(apple);
        State current = OrdinaryFood.current(owner, false);
        Session session = FoodUseRules.begin(apple, stack, current, NORMAL)
            .getSession();
        for (int tick = 0; tick < 31; tick++) assertEquals(Reason.ALLOWED, session.advance(stack, current, NORMAL));
        assertFalse(session.canFinish(stack, current, NORMAL));
        assertEquals(Reason.ALLOWED, session.advance(stack, current, NORMAL));
        assertTrue(session.canFinish(stack, current, NORMAL));
        assertFalse(owner.hasFoodEnergy());
        owner.setFoodState(6, 6, 0, 0, 0, 0);
        assertFalse(session.canFinish(stack, OrdinaryFood.current(owner, false), NORMAL));
        assertEquals(Reason.INTERRUPTED, session.interrupt());
        assertFalse(session.canFinish(stack, current, NORMAL));
        assertNull(
            session.finish(stack, current, NORMAL)
                .getCompletion());
        assertEquals(0, owner.getInsulinResistance());
    }

    @Test
    public void hostLimitDoesNotActivateUnresolvedItemsOrAuthorizeInvalidFoodState() {
        PlayerState owner = empty();
        for (OrdinaryFood food : OrdinaryFood.values()) {
            FoodUseDefinition single = food.bind(1);
            assertEquals(
                Reason.INVALID_STACK,
                FoodUseRules.query(single, held(single), OrdinaryFood.current(owner, false), NORMAL));
            assertThrows(IllegalArgumentException.class, () -> food.bind(0));
        }
        for (String id : new String[] { "item:red_apple", "item:bread" }) {
            assertThrows(
                IllegalArgumentException.class,
                () -> R196MinimalContent.create()
                    .requireActiveItem(id));
        }
        owner.setFoodState(7, 0, 0, 0, 0, 0);
        assertNull(OrdinaryFood.current(owner, false));
        owner.setFoodState(0, -1, 0, 0, 0, 0);
        assertNull(OrdinaryFood.current(owner, false));
    }

    private static PlayerState empty() {
        PlayerState owner = PlayerState.createNewPlayer();
        owner.setFoodState(0, 0, 1.25f, .75f, .5f, .25f);
        owner.setLongTermNutrition(1, 2, 3);
        return owner;
    }

    private static HeldStack held(FoodUseDefinition food) {
        return new HeldStack("actor", 0, "stack", 0, food.getItemId(), "aux0", 2);
    }

    private static Completion eat(OrdinaryFood food, PlayerState owner) {
        FoodUseDefinition definition = food.bind(64);
        HeldStack stack = held(definition);
        State current = OrdinaryFood.current(owner, false);
        Session session = FoodUseRules.begin(definition, stack, current, NORMAL)
            .getSession();
        for (int tick = 0; tick < 32; tick++) assertEquals(Reason.ALLOWED, session.advance(stack, current, NORMAL));
        Completion result = session.finish(stack, current, NORMAL)
            .getCompletion();
        OrdinaryFood.apply(owner, result);
        assertNull(
            session.finish(stack, current, NORMAL)
                .getCompletion());
        return result;
    }
}
