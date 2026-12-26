package com.github.limingzxc.mitenewera.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Evidence;
import com.github.limingzxc.mitenewera.content.ContentCatalog.FoodDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.MaterialDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.QualityDefinition;

public class ContentCatalogTest {

    @Test
    public void everyPublishedQualityMatchesItsIndependentRuleVector() {
        ContentCatalog catalog = R196MinimalContent.create();
        String[] names = { "wretched", "poor", "average", "fine", "excellent", "superb", "masterwork", "legendary" };
        float[] durability = { .5f, .75f, 1f, 1.5f, 2f, 2.5f, 3f, 3.5f };
        int[] difficulty = { 1, 1, 1, 2, 4, 8, 16, 32 };
        assertEquals(
            8,
            catalog.getQualities()
                .size());
        for (int index = 0; index < names.length; index++) {
            QualityDefinition quality = catalog.requireActiveQuality("quality:" + names[index]);
            assertEquals(index, quality.getOrdinal());
            assertEquals(durability[index], quality.getDurabilityMultiplier(), 0f);
            assertEquals(difficulty[index], quality.getCraftingDifficultyMultiplier());
        }
    }

    @Test
    public void woodFlintAndCopperKeepDistinctMaterialAndToolHarvestLevels() {
        ContentCatalog catalog = R196MinimalContent.create();
        assertEquals(
            3,
            catalog.getMaterials()
                .size());
        assertMaterial(catalog.requireActiveMaterial("material:wood"), .5f, false, 0, 0, 1f, 0f, 10, "quality:fine");
        assertMaterial(catalog.requireActiveMaterial("material:flint"), 1f, false, 2, 1, 1.25f, 1f, 0, "quality:fine");
        assertMaterial(
            catalog.requireActiveMaterial("material:copper"),
            4f,
            true,
            2,
            2,
            1.75f,
            3f,
            30,
            "quality:excellent");
    }

    @Test
    public void copperItemsHaveTheirActualStackLimitsWithoutInferringAnyToolDefinitions() {
        ContentCatalog catalog = R196MinimalContent.create();
        assertEquals(
            8,
            catalog.requireActiveItem("item:copper_ingot")
                .getKnownStackLimit()
                .getAsInt());
        assertEquals(
            64,
            catalog.requireActiveItem("item:copper_nugget")
                .getKnownStackLimit()
                .getAsInt());
        assertEquals(
            Collections.singletonList("material:copper"),
            catalog.requireActiveItem("item:copper_ingot")
                .getMaterialIds());
        reject(() -> catalog.requireActiveItem("item:copper_pickaxe"));
        reject(() -> catalog.requireActiveItem("item:diamond_pickaxe"));
    }

    @Test
    public void nominalFoodValuesDoNotTurnUnknownItemFieldsIntoZeroOrDefaults() {
        ContentCatalog catalog = R196MinimalContent.create();
        FoodDefinition apple = catalog.requireActiveFood("food:red_apple");
        assertEquals(2, apple.getNominalSatiation());
        assertEquals(1, apple.getNominalNutrition());
        assertEquals(1000, apple.getSugarContentUnits());
        assertFalse(apple.hasProtein());
        assertFalse(apple.hasEssentialFat());
        assertTrue(apple.hasPhytonutrients());
        FoodDefinition bread = catalog.requireActiveFood("food:bread");
        assertEquals(8, bread.getNominalSatiation());
        assertEquals(2, bread.getNominalNutrition());
        assertEquals(0, bread.getSugarContentUnits());
        assertFalse(bread.hasProtein());
        assertFalse(bread.hasEssentialFat());
        assertFalse(bread.hasPhytonutrients());
        FoodDefinition beef = catalog.requireActiveFood("food:cooked_beef");
        assertEquals(10, beef.getNominalSatiation());
        assertEquals(10, beef.getNominalNutrition());
        assertEquals(0, beef.getSugarContentUnits());
        assertTrue(beef.hasProtein());
        assertFalse(beef.hasEssentialFat());
        assertFalse(beef.hasPhytonutrients());
        FoodDefinition seeds = catalog.requireActiveFood("food:seeds");
        assertEquals(1, seeds.getNominalSatiation());
        assertEquals(0, seeds.getNominalNutrition());
        assertEquals(0, seeds.getSugarContentUnits());
        assertFalse(seeds.hasProtein());
        assertTrue(seeds.hasEssentialFat());
        assertFalse(seeds.hasPhytonutrients());
        FoodDefinition stew = catalog.requireActiveFood("food:mushroom_stew");
        assertEquals(2, stew.getNominalSatiation());
        assertEquals(4, stew.getNominalNutrition());
        assertEquals(0, stew.getSugarContentUnits());
        assertFalse(stew.hasProtein());
        assertFalse(stew.hasEssentialFat());
        assertFalse(stew.hasPhytonutrients());
        for (String name : Arrays.asList("red_apple", "bread", "cooked_beef", "seeds", "mushroom_stew")) {
            ItemDefinition candidate = catalog.getItems()
                .get("item:" + name);
            assertEquals(
                Availability.UNRESOLVED,
                candidate.getEvidence()
                    .getAvailability());
            assertEquals(
                Arrays.asList("stackLimit", "materialIds"),
                candidate.getEvidence()
                    .getUnresolvedFields());
            assertFalse(
                candidate.getKnownStackLimit()
                    .isPresent());
            assertEquals("food:" + name, candidate.getFoodId());
            reject(() -> catalog.requireActiveItem("item:" + name));
            try {
                candidate.getMaterialIds();
                fail("Unknown materials must not masquerade as an empty known list");
            } catch (IllegalStateException expected) {}
        }
    }

    @Test
    public void everyDefinitionRetainsSourcesRulesScopeAndActivationDecision() {
        ContentCatalog catalog = R196MinimalContent.create();
        List<ContentCatalog.Definition> all = new ArrayList<ContentCatalog.Definition>();
        all.addAll(
            catalog.getQualities()
                .values());
        all.addAll(
            catalog.getMaterials()
                .values());
        all.addAll(
            catalog.getFoods()
                .values());
        all.addAll(
            catalog.getItems()
                .values());
        assertEquals(23, all.size());
        for (ContentCatalog.Definition definition : all) {
            Evidence evidence = definition.getEvidence();
            assertEquals(ContentCatalog.RULESET_SCOPE, evidence.getRulesetScope());
            assertFalse(
                evidence.getSourceRefs()
                    .isEmpty());
            assertFalse(
                evidence.getRuleRefs()
                    .isEmpty());
            assertTrue(
                evidence.getProjectDecisions()
                    .get(0)
                    .startsWith("C01-01-D01:"));
        }
        assertEquals(R196MinimalContent.VERSION, catalog.getContentVersion());
        assertEquals(1, ContentCatalog.SCHEMA_VERSION);
    }

    @Test
    public void duplicateDefinitionIdsAreRejectedBeforePublishingTheCatalog() {
        ItemDefinition item = item("item:test", available(), 8, Collections.emptyList(), null);
        reject(
            () -> catalog(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Arrays.asList(item, item)));
    }

    @Test
    public void duplicateQualityOrdinalsAreRejectedEvenWhenIdsDiffer() {
        reject(
            () -> catalog(
                Arrays.asList(quality("quality:a", available()), quality("quality:b", available())),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList()));
    }

    @Test
    public void missingMaterialFoodAndQualityReferencesAreRejected() {
        reject(
            () -> catalog(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.singletonList(
                    item("item:test", available(), 8, Collections.singletonList("material:missing"), null))));
        reject(
            () -> catalog(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.singletonList(item("item:test", available(), 8, Collections.emptyList(), "food:missing"))));
        reject(
            () -> catalog(
                Collections.emptyList(),
                Collections.singletonList(material(available())),
                Collections.emptyList(),
                Collections.emptyList()));
    }

    @Test
    public void activeDefinitionsCannotReferenceInactiveDefinitions() {
        Evidence inactive = evidence(Availability.INACTIVE);
        reject(
            () -> catalog(
                Collections.singletonList(quality("quality:average", inactive)),
                Collections.singletonList(material(available())),
                Collections.emptyList(),
                Collections.emptyList()));
        reject(
            () -> catalog(
                Collections.singletonList(quality("quality:average", available())),
                Collections.singletonList(material(inactive)),
                Collections.emptyList(),
                Collections.singletonList(
                    item("item:test", available(), 8, Collections.singletonList("material:test"), null))));
        reject(
            () -> catalog(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.singletonList(food(inactive)),
                Collections.singletonList(item("item:test", available(), 8, Collections.emptyList(), "food:test"))));
    }

    @Test
    public void inactiveDefinitionsRemainInspectableButCannotBeRequiredForUse() {
        ContentCatalog catalog = catalog(
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.singletonList(
                item("item:disabled", evidence(Availability.INACTIVE), 8, Collections.emptyList(), null)));
        assertEquals(
            Availability.INACTIVE,
            catalog.getItems()
                .get("item:disabled")
                .getEvidence()
                .getAvailability());
        reject(() -> catalog.requireActiveItem("item:disabled"));
    }

    @Test
    public void unresolvedDefinitionsStillCannotContainDanglingKnownReferences() {
        reject(
            () -> catalog(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.singletonList(
                    item(
                        "item:candidate",
                        evidence(Availability.UNRESOLVED, "stackLimit"),
                        null,
                        Collections.singletonList("material:missing"),
                        null))));
    }

    @Test
    public void activeItemCannotOmitAFieldAndUnresolvedItemMustNameExactlyItsMissingFields() {
        reject(() -> item("item:test", available(), null, Collections.emptyList(), null));
        reject(() -> item("item:test", available(), 8, null, null));
        reject(
            () -> item("item:test", evidence(Availability.UNRESOLVED, "stackLimit"), 8, Collections.emptyList(), null));
        reject(
            () -> item(
                "item:test",
                evidence(Availability.UNRESOLVED, "inventedField"),
                8,
                Collections.emptyList(),
                null));
    }

    @Test
    public void evidenceRequiresExplicitAvailabilitySourcesRulesAndMissingFieldState() {
        reject(() -> new Evidence(null, ContentCatalog.RULESET_SCOPE, list("source"), list("rule"), list(), list()));
        reject(
            () -> new Evidence(
                Availability.ACTIVE,
                ContentCatalog.RULESET_SCOPE,
                list(),
                list("rule"),
                list(),
                list()));
        reject(
            () -> new Evidence(
                Availability.ACTIVE,
                ContentCatalog.RULESET_SCOPE,
                list("source"),
                list(),
                list(),
                list()));
        reject(
            () -> new Evidence(
                Availability.UNRESOLVED,
                ContentCatalog.RULESET_SCOPE,
                list("source"),
                list("rule"),
                list(),
                list()));
        reject(() -> evidence(Availability.ACTIVE, "stackLimit"));
        reject(() -> evidence(Availability.INACTIVE, "stackLimit"));
    }

    @Test
    public void foreignScopeWrongIdKindsAndMalformedIdsAreRejected() {
        Evidence foreign = new Evidence(
            Availability.ACTIVE,
            "different-rules",
            list("source"),
            list("rule"),
            list(),
            list());
        reject(() -> quality("quality:test", foreign));
        for (String id : Arrays.asList("item:test", "quality:Test", "quality:", "quality:has space", " quality:test")) {
            reject(() -> quality(id, available()));
        }
        reject(() -> item("item:test", available(), 8, list("quality:average"), null));
        reject(() -> item("item:test", available(), 8, list(), "item:food"));
    }

    @Test
    public void invalidQuantitiesAndNonfiniteMultipliersAreRejected() {
        for (int value : new int[] { 0, -1, Integer.MIN_VALUE }) {
            reject(() -> item("item:test", available(), value, list(), null));
        }
        for (float value : new float[] { 0f, -1f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY }) {
            reject(() -> new QualityDefinition("quality:test", available(), 2, value, 1));
            reject(
                () -> new MaterialDefinition(
                    "material:test",
                    available(),
                    value,
                    true,
                    2,
                    1f,
                    0f,
                    0,
                    "quality:average"));
        }
        reject(() -> new QualityDefinition("quality:test", available(), 8, 1f, 1));
        reject(() -> new QualityDefinition("quality:test", available(), 2, 1f, 0));
        reject(() -> new FoodDefinition("food:test", available(), -1, 0, 0, false, false, false));
        reject(() -> new FoodDefinition("food:test", available(), 0, -1, 0, false, false, false));
        reject(() -> new FoodDefinition("food:test", available(), 0, 0, -1, false, false, false));
    }

    @Test
    public void zeroFoodValuesAndKnownEmptyMaterialsRemainExplicitlyValid() {
        FoodDefinition water = new FoodDefinition("food:test", available(), 0, 0, 0, false, false, false);
        ContentCatalog catalog = catalog(
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.singletonList(water),
            Collections.singletonList(item("item:test", available(), 1, list(), "food:test")));
        assertEquals(
            0,
            catalog.requireActiveFood("food:test")
                .getNominalNutrition());
        assertTrue(
            catalog.requireActiveItem("item:test")
                .getMaterialIds()
                .isEmpty());
        assertEquals(
            1,
            catalog.requireActiveItem("item:test")
                .getKnownStackLimit()
                .getAsInt());
    }

    @Test
    public void definitionsAndCatalogDefensivelyCopyCallerOwnedCollections() {
        List<String> sources = new ArrayList<String>(list("source"));
        Evidence evidence = new Evidence(
            Availability.ACTIVE,
            ContentCatalog.RULESET_SCOPE,
            sources,
            list("rule"),
            list(),
            list());
        List<String> materialIds = new ArrayList<String>();
        ItemDefinition item = item("item:test", evidence, 8, materialIds, null);
        List<ItemDefinition> items = new ArrayList<ItemDefinition>(Collections.singletonList(item));
        ContentCatalog catalog = catalog(
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            items);
        sources.clear();
        materialIds.add("material:missing");
        items.clear();
        assertEquals(
            list("source"),
            item.getEvidence()
                .getSourceRefs());
        assertTrue(
            item.getMaterialIds()
                .isEmpty());
        assertEquals(
            1,
            catalog.getItems()
                .size());
        try {
            catalog.getItems()
                .clear();
            fail("Catalog must be immutable");
        } catch (UnsupportedOperationException expected) {}
        try {
            item.getEvidence()
                .getSourceRefs()
                .clear();
            fail("Evidence must be immutable");
        } catch (UnsupportedOperationException expected) {}
    }

    @Test
    public void nullEntriesDuplicateReferencesAndBlankProvenanceAreRejected() {
        reject(
            () -> catalog(
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.singletonList(null)));
        reject(() -> item("item:test", available(), 8, list("material:a", "material:a"), null));
        reject(
            () -> new Evidence(
                Availability.ACTIVE,
                ContentCatalog.RULESET_SCOPE,
                list(" source"),
                list("rule"),
                list(),
                list()));
        reject(
            () -> new Evidence(
                Availability.ACTIVE,
                ContentCatalog.RULESET_SCOPE,
                list("source", "source"),
                list("rule"),
                list(),
                list()));
        reject(
            () -> new ContentCatalog(
                " ",
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList()));
    }

    private static void assertMaterial(MaterialDefinition material, float durability, boolean metal, int minimum,
        int toolLevel, float efficiency, float damage, int enchantability, String quality) {
        assertEquals(durability, material.getDurabilityFactor(), 0f);
        assertEquals(metal, material.isMetal());
        assertEquals(minimum, material.getMinimumHarvestLevel());
        assertEquals(toolLevel, material.getToolHarvestLevel());
        assertEquals(efficiency, material.getHarvestEfficiencyFactor(), 0f);
        assertEquals(damage, material.getToolDamageBonus(), 0f);
        assertEquals(enchantability, material.getEnchantability());
        assertEquals(quality, material.getMaximumQualityId());
    }

    private static ContentCatalog catalog(List<QualityDefinition> qualities, List<MaterialDefinition> materials,
        List<FoodDefinition> foods, List<ItemDefinition> items) {
        return new ContentCatalog("test-version", qualities, materials, foods, items);
    }

    private static QualityDefinition quality(String id, Evidence evidence) {
        return new QualityDefinition(id, evidence, 2, 1f, 1);
    }

    private static MaterialDefinition material(Evidence evidence) {
        return new MaterialDefinition("material:test", evidence, 4f, true, 2, 1.75f, 3f, 30, "quality:average");
    }

    private static FoodDefinition food(Evidence evidence) {
        return new FoodDefinition("food:test", evidence, 2, 1, 1000, false, false, true);
    }

    private static ItemDefinition item(String id, Evidence evidence, Integer stackLimit, List<String> materialIds,
        String foodId) {
        return new ItemDefinition(id, evidence, stackLimit, materialIds, foodId);
    }

    private static Evidence available() {
        return evidence(Availability.ACTIVE);
    }

    private static Evidence evidence(Availability availability, String... missing) {
        return new Evidence(
            availability,
            ContentCatalog.RULESET_SCOPE,
            list("source"),
            list("rule"),
            Arrays.asList(missing),
            list());
    }

    private static List<String> list(String... values) {
        return Arrays.asList(values);
    }

    private static void reject(Runnable action) {
        try {
            action.run();
            fail("Expected explicit definition rejection");
        } catch (IllegalArgumentException expected) {}
    }
}
