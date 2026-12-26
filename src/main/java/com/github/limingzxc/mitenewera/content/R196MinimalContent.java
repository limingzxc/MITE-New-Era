package com.github.limingzxc.mitenewera.content;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Evidence;
import com.github.limingzxc.mitenewera.content.ContentCatalog.FoodDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.MaterialDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.QualityDefinition;

/** A small, directly sourced definition bundle; loading it performs no game registrations. */
public final class R196MinimalContent {

    public static final String VERSION = "r196-definition-core-2026-12-14-r3";
    private static final String REFERENCE = "docs/reference/mite-r196-2026-12-11/docs/";
    private static final String EQUIPMENT = REFERENCE + "03-采集制造与装备.md";
    private static final String MATERIALS = REFERENCE + "规则图谱/材料与品质数值.md";
    private static final String FOOD = REFERENCE + "规则图谱/食物与冶炼内容.md";
    private static final String PRODUCTION = REFERENCE + "differences/02-采集生产方块与自动化差异.md";

    private R196MinimalContent() {}

    public static ContentCatalog create() {
        String[] names = { "wretched", "poor", "average", "fine", "excellent", "superb", "masterwork", "legendary" };
        float[] durability = { .5f, .75f, 1f, 1.5f, 2f, 2.5f, 3f, 3.5f };
        int[] crafting = { 1, 1, 1, 2, 4, 8, 16, 32 };
        List<QualityDefinition> qualities = new ArrayList<QualityDefinition>();
        for (int index = 0; index < names.length; index++) {
            qualities.add(
                new QualityDefinition(
                    "quality:" + names[index],
                    evidence(Availability.ACTIVE, EQUIPMENT, "EQUIP-003"),
                    index,
                    durability[index],
                    crafting[index]));
        }
        List<MaterialDefinition> materials = Arrays.asList(
            new MaterialDefinition(
                "material:wood",
                evidence(Availability.ACTIVE, MATERIALS, "EQUIP-002"),
                .5f,
                false,
                0,
                1f,
                0f,
                10,
                "quality:fine"),
            new MaterialDefinition(
                "material:flint",
                evidence(Availability.ACTIVE, MATERIALS, "EQUIP-002"),
                1f,
                false,
                2,
                1.25f,
                1f,
                0,
                "quality:fine"),
            new MaterialDefinition(
                "material:copper",
                evidence(Availability.ACTIVE, MATERIALS, "EQUIP-002"),
                4f,
                true,
                2,
                1.75f,
                3f,
                30,
                "quality:excellent"));
        List<FoodDefinition> foods = Arrays.asList(
            new FoodDefinition(
                "food:red_apple",
                evidence(Availability.ACTIVE, FOOD, "SURV-011"),
                2,
                1,
                1000,
                false,
                false,
                true),
            new FoodDefinition(
                "food:bread",
                evidence(Availability.ACTIVE, FOOD, "SURV-011"),
                8,
                2,
                0,
                false,
                false,
                false),
            new FoodDefinition(
                "food:cooked_beef",
                evidence(Availability.ACTIVE, FOOD, "SURV-011"),
                10,
                10,
                0,
                true,
                false,
                false),
            new FoodDefinition(
                "food:seeds",
                evidence(Availability.ACTIVE, FOOD, "SURV-018"),
                1,
                0,
                0,
                false,
                true,
                false),
            new FoodDefinition(
                "food:mushroom_stew",
                evidence(Availability.ACTIVE, FOOD, "SURV-011"),
                2,
                4,
                0,
                false,
                false,
                false));
        List<ItemDefinition> items = Arrays.asList(
            new ItemDefinition(
                "item:copper_ingot",
                evidence(Availability.ACTIVE, PRODUCTION, "DIFF-P-051"),
                8,
                Collections.singletonList("material:copper"),
                null),
            new ItemDefinition(
                "item:copper_nugget",
                evidence(Availability.ACTIVE, PRODUCTION, "DIFF-P-051"),
                64,
                Collections.singletonList("material:copper"),
                null),
            foodCandidate("red_apple"),
            foodCandidate("bread"),
            foodCandidate("cooked_beef"),
            foodCandidate("seeds"),
            foodCandidate("mushroom_stew"));
        return new ContentCatalog(VERSION, qualities, materials, foods, items);
    }

    private static ItemDefinition foodCandidate(String name) {
        return new ItemDefinition(
            "item:" + name,
            evidence(Availability.UNRESOLVED, FOOD, "SURV-011", "stackLimit", "materialIds"),
            null,
            null,
            "food:" + name);
    }

    private static Evidence evidence(Availability availability, String source, String rule, String... missing) {
        return new Evidence(
            availability,
            ContentCatalog.RULESET_SCOPE,
            Collections.singletonList(source),
            Collections.singletonList(rule),
            Arrays.asList(missing),
            Collections.singletonList("C01-01-D01: project IDs and definition-only activation; no game registrations"));
    }
}
