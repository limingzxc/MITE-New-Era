package com.github.limingzxc.mitenewera.player.food;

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

/** Two host-only bindings. The unresolved C01 item candidates remain unavailable to other consumers. */
enum OrdinaryFood {

    RED_APPLE("red_apple"),
    BREAD("bread");

    private final FoodDefinition food;
    private final String itemId;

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
            Collections.singletonList("B04-09: host stack limit, no material binding, no container"));
        ItemDefinition item = new ItemDefinition(itemId, evidence, hostLimit, Collections.emptyList(), food.getId());
        ContentCatalog binding = new ContentCatalog(
            R196MinimalContent.VERSION + "/B04-09",
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.singletonList(food),
            Collections.singletonList(item));
        return new FoodUseDefinition(binding, itemId, false, false, true, false, false, null);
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
