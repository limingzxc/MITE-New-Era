package com.github.limingzxc.mitenewera.player.food;

import java.util.Arrays;
import java.util.Collections;

import com.github.limingzxc.mitenewera.content.ContentCatalog;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Evidence;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;
import com.github.limingzxc.mitenewera.content.R196MinimalContent;
import com.github.limingzxc.mitenewera.player.food.FoodUseRules.FoodUseDefinition;

/** B04-02-D01. Explicit host identities, without activating the unresolved R196 item definitions. */
final class RepresentativeFoodProfiles {

    static final String BOWL = "item:minecraft/bowl";

    final FoodUseDefinition apple;
    final FoodUseDefinition bread;
    final FoodUseDefinition cookedBeef;
    final FoodUseDefinition seeds;
    final FoodUseDefinition mushroomStew;

    RepresentativeFoodProfiles(int appleLimit, int breadLimit, int cookedBeefLimit, int seedLimit, int bowlLimit) {
        ContentCatalog source = R196MinimalContent.create();
        ContentCatalog foods = new ContentCatalog(
            source.getContentVersion() + "/host-food-v4",
            Collections.emptyList(),
            Collections.emptyList(),
            Arrays.asList(
                source.requireActiveFood("food:red_apple"),
                source.requireActiveFood("food:bread"),
                source.requireActiveFood("food:cooked_beef"),
                source.requireActiveFood("food:seeds"),
                source.requireActiveFood("food:mushroom_stew")),
            Arrays.asList(
                hostFood("item:minecraft/apple", appleLimit, "food:red_apple", source),
                hostFood("item:minecraft/bread", breadLimit, "food:bread", source),
                hostFood("item:minecraft/cooked_beef", cookedBeefLimit, "food:cooked_beef", source),
                hostFood("item:minecraft/wheat_seeds", seedLimit, "food:seeds", source),
                hostFood("item:minecraft/mushroom_stew", 1, "food:mushroom_stew", source),
                hostBowl(bowlLimit)));
        apple = new FoodUseDefinition(foods, "item:minecraft/apple", false, false, true, false, false, null);
        bread = new FoodUseDefinition(foods, "item:minecraft/bread", false, false, true, false, false, null);
        // B04-03-D01: trial mapping as ordinary animal food without a returned container.
        cookedBeef = new FoodUseDefinition(foods, "item:minecraft/cooked_beef", false, true, false, false, false, null);
        // B04-05-D01: only wheat seeds use the SURV-018 seed supplement in this trial.
        seeds = new FoodUseDefinition(foods, "item:minecraft/wheat_seeds", false, false, true, false, true, null);
        // B04-07-D01: the trial treats a single host stew as plant food and returns its bowl in the same slot.
        mushroomStew = new FoodUseDefinition(
            foods,
            "item:minecraft/mushroom_stew",
            false,
            false,
            true,
            false,
            false,
            BOWL);
    }

    private static ItemDefinition hostBowl(int limit) {
        Evidence mapping = new Evidence(
            Availability.ACTIVE,
            ContentCatalog.RULESET_SCOPE,
            Collections.singletonList("docs/reference/mite-r196-2026-12-11/docs/porting/02-玩家生存与战斗契约.md"),
            Collections.singletonList("SURV-011"),
            Collections.emptyList(),
            Collections.singletonList("B04-07-D01: return a host bowl only for a consumed single mushroom stew"));
        return new ItemDefinition(BOWL, mapping, limit, Collections.emptyList(), null);
    }

    private static ItemDefinition hostFood(String id, int limit, String foodId, ContentCatalog source) {
        Evidence profile = source.requireActiveFood(foodId)
            .getEvidence();
        Evidence mapping = new Evidence(
            Availability.ACTIVE,
            ContentCatalog.RULESET_SCOPE,
            profile.getSourceRefs(),
            profile.getRuleRefs(),
            Collections.emptyList(),
            Collections.singletonList("B04-02-D01: existing host item, host stack limit, no material mapping"));
        return new ItemDefinition(id, mapping, limit, Collections.emptyList(), foodId);
    }
}
