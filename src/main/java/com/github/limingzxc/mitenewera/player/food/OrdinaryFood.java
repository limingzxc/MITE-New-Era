package com.github.limingzxc.mitenewera.player.food;

import java.util.Arrays;
import java.util.Collections;

import com.github.limingzxc.mitenewera.content.ContentCatalog;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Evidence;
import com.github.limingzxc.mitenewera.content.ContentCatalog.FoodDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;
import com.github.limingzxc.mitenewera.content.R196MinimalContent;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.Completion;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.FoodUseDefinition;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.State;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/** Explicit item profiles. No unlisted food inherits a guessed nutrition value. */
enum OrdinaryFood {

    RED_APPLE("red_apple"),
    BREAD("bread"),
    DOUGH("dough", 6, 2, false, false, false, 0),
    SEEDS("seeds", 1, 0, false, true, false, 0),
    BEEF("beef", 5, 5, true, false, false, 0),
    STEAK("cooked_beef", 10, 10, true, false, false, 0),
    PORK("pork", 4, 4, true, false, false, 0),
    COOKED_PORK("cooked_pork", 8, 8, true, false, false, 0),
    CHICKEN("chicken", 3, 3, true, false, false, 0),
    COOKED_CHICKEN("cooked_chicken", 6, 6, true, false, false, 0),
    LAMB("lamb", 3, 3, true, false, false, 0),
    COOKED_LAMB("cooked_lamb", 6, 6, true, false, false, 0),
    STEW("mushroom_stew", 2, 4, false, false, false, 0),
    ORANGE("orange", 2, 1, false, false, true, 1000),
    BANANA("banana", 2, 1, false, false, true, 1000);

    private final FoodDefinition food;
    private final String itemId;

    FoodDefinition definition() {
        return food;
    }

    OrdinaryFood(String name, int satiation, int nutrition, boolean protein, boolean fat, boolean plants, int sugar) {
        Evidence evidence = new Evidence(
            Availability.ACTIVE,
            ContentCatalog.RULESET_SCOPE,
            Collections.singletonList("R196 mite-evaluated.json/items/" + name),
            Collections.singletonList("SURV-009/010/011"),
            Collections.emptyList(),
            Collections.singletonList("B04-10: nominal food points and sugar units"));
        food = new FoodDefinition("food:" + name, evidence, satiation, nutrition, sugar, protein, fat, plants);
        itemId = "item:host_" + name;
    }

    OrdinaryFood(String name) {
        food = R196MinimalContent.create()
            .requireActiveFood("food:" + name);
        itemId = "item:host_" + name;
    }

    FoodUseDefinition bind(int hostLimit) {
        Evidence evidence = new Evidence(
            Availability.ACTIVE,
            ContentCatalog.RULESET_SCOPE,
            food.getEvidence()
                .getSourceRefs(),
            Collections.singletonList("SURV-009/010/011"),
            Collections.emptyList(),
            Collections.singletonList("B04: host stack limit, ordinary food binding"));
        ItemDefinition item = new ItemDefinition(itemId, evidence, hostLimit, Collections.emptyList(), food.getId());
        ContentCatalog binding = new ContentCatalog(
            R196MinimalContent.VERSION + "/B04-10",
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.singletonList(food),
            this == STEW
                ? Arrays.asList(item, new ItemDefinition("item:bowl", evidence, 16, Collections.emptyList(), null))
                : Collections.singletonList(item));
        return new FoodUseDefinition(
            binding,
            itemId,
            false,
            food.hasProtein(),
            !food.hasProtein(),
            false,
            this == SEEDS,
            this == STEW ? "item:bowl" : null);
    }

    static FoodUseRules.State current(PlayerState owner, boolean creative) {
        int capacity = ProgressionRules.capacityForLevel(ProgressionRules.levelForRawXp(owner.getRawXp(), creative));
        if (owner.getSatiation() > capacity || owner.getNutrition() < 0 || owner.getNutrition() > capacity) return null;
        return new FoodUseRules.State(
            owner.getSatiation(),
            owner.getNutrition(),
            capacity,
            owner.getLongTermNutritionState());
    }

    // All values have already been calculated and validated by Session.finish. Publish S/N last:
    // setFoodState itself sends the B06 snapshot on an energy transition.
    static void apply(PlayerState owner, Completion completed) {
        State next = completed.getIntake()
            .getState();
        owner.setLongTermNutrition(next.getProtein(), next.getEssentialFat(), next.getPhytonutrients());
        owner.setInsulinResistance(
            next.getInsulinResistance(),
            next.getResistanceTier()
                .ordinal());
        owner.setFoodState(
            completed.getSatiation(),
            completed.getNutrition(),
            owner.getHunger(),
            owner.getNutritionOnlyHunger(),
            owner.getHealProgress(),
            owner.getStarveProgress());
    }
}
