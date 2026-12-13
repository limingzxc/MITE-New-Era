package com.github.limingzxc.mitenewera.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import org.junit.Test;

import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Evidence;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;

public class R196ContentItemsTest {

    @Test
    public void onlyTheTwoSourcedCopperMaterialsAreSelected() {
        ContentCatalog catalog = R196MinimalContent.create();
        Map<String, ItemDefinition> selected = R196ContentItems.registrationDefinitions(catalog);
        assertEquals(Arrays.asList("copper_ingot", "copper_nugget"), new ArrayList<String>(selected.keySet()));
        assertSame(catalog.requireActiveItem("item:copper_ingot"), selected.get("copper_ingot"));
        assertSame(catalog.requireActiveItem("item:copper_nugget"), selected.get("copper_nugget"));
        assertEquals(
            8,
            selected.get("copper_ingot")
                .getKnownStackLimit()
                .getAsInt());
        assertEquals(
            64,
            selected.get("copper_nugget")
                .getKnownStackLimit()
                .getAsInt());
        assertFalse(selected.containsKey("red_apple"));
        assertFalse(selected.containsKey("bread"));
    }

    @Test
    public void limitsComeFromTheSuppliedDefinitions() {
        ContentCatalog catalog = withItems(
            material("copper_ingot", Availability.ACTIVE, 4, "material:copper", null),
            material("copper_nugget", Availability.ACTIVE, 32, "material:copper", null));
        Map<String, ItemDefinition> selected = R196ContentItems.registrationDefinitions(catalog);
        assertEquals(
            4,
            selected.get("copper_ingot")
                .getKnownStackLimit()
                .getAsInt());
        assertEquals(
            32,
            selected.get("copper_nugget")
                .getKnownStackLimit()
                .getAsInt());
    }

    @Test
    public void missingOrInactiveSelectedDefinitionsRejectTheWholePlan() {
        ItemDefinition ingot = material("copper_ingot", Availability.ACTIVE, 8, "material:copper", null);
        reject(() -> R196ContentItems.registrationDefinitions(withItems(ingot)));
        ItemDefinition inactive = material("copper_nugget", Availability.INACTIVE, 64, "material:copper", null);
        reject(() -> R196ContentItems.registrationDefinitions(withItems(ingot, inactive)));
    }

    @Test
    public void unresolvedSelectedDefinitionIsNotActivated() {
        ItemDefinition unresolved = new ItemDefinition(
            "item:copper_ingot",
            evidence(Availability.UNRESOLVED, "stackLimit", "materialIds"),
            null,
            null,
            null);
        ItemDefinition nugget = material("copper_nugget", Availability.ACTIVE, 64, "material:copper", null);
        reject(() -> R196ContentItems.registrationDefinitions(withItems(unresolved, nugget)));
    }

    @Test
    public void materialsAndFoodProfilesMustMatchTheNarrowHostAdapter() {
        ItemDefinition nugget = material("copper_nugget", Availability.ACTIVE, 64, "material:copper", null);
        ItemDefinition wood = material("copper_ingot", Availability.ACTIVE, 8, "material:wood", null);
        ItemDefinition food = material("copper_ingot", Availability.ACTIVE, 8, "material:copper", "food:red_apple");
        reject(() -> R196ContentItems.registrationDefinitions(withItems(wood, nugget)));
        reject(() -> R196ContentItems.registrationDefinitions(withItems(food, nugget)));
    }

    @Test
    public void limitsOutsideTheOrdinaryHostRangeAreRejected() {
        ItemDefinition ingot = material("copper_ingot", Availability.ACTIVE, 65, "material:copper", null);
        ItemDefinition nugget = material("copper_nugget", Availability.ACTIVE, 64, "material:copper", null);
        reject(() -> R196ContentItems.registrationDefinitions(withItems(ingot, nugget)));
        reject(() -> R196ContentItems.registrationDefinitions(null));
    }

    @Test(expected = UnsupportedOperationException.class)
    public void validatedPlanCannotBeChangedBeforeRegistration() {
        R196ContentItems.registrationDefinitions(R196MinimalContent.create())
            .clear();
    }

    @Test(expected = IllegalStateException.class)
    public void accessingAnItemBeforeRegistrationFailsExplicitly() {
        R196ContentItems.copperIngot();
    }

    private static ContentCatalog withItems(ItemDefinition... items) {
        ContentCatalog base = R196MinimalContent.create();
        return new ContentCatalog(
            "C01-03-test",
            new ArrayList<ContentCatalog.QualityDefinition>(
                base.getQualities()
                    .values()),
            new ArrayList<ContentCatalog.MaterialDefinition>(
                base.getMaterials()
                    .values()),
            new ArrayList<ContentCatalog.FoodDefinition>(
                base.getFoods()
                    .values()),
            Arrays.asList(items));
    }

    private static ItemDefinition material(String name, Availability availability, int stackLimit, String materialId,
        String foodId) {
        return new ItemDefinition(
            "item:" + name,
            evidence(availability),
            stackLimit,
            Collections.singletonList(materialId),
            foodId);
    }

    private static Evidence evidence(Availability availability, String... missing) {
        return new Evidence(
            availability,
            ContentCatalog.RULESET_SCOPE,
            Collections.singletonList("C01-03-test-fixture"),
            Collections.singletonList("DIFF-P-051"),
            Arrays.asList(missing),
            Collections.singletonList("C01-03 host adapter validation fixture"));
    }

    private static void reject(Runnable operation) {
        try {
            operation.run();
            fail("Expected invalid registration plan to be rejected");
        } catch (IllegalArgumentException expected) {
            // Expected definition/preflight rejection.
        }
    }
}
