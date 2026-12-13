package com.github.limingzxc.mitenewera.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

import com.github.limingzxc.mitenewera.content.ContentCatalog.Availability;
import com.github.limingzxc.mitenewera.content.ContentCatalog.Evidence;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;

public class R196GravelMaterialContentTest {

    private static final String[] NAMES = { "silver_nugget", "mithril_nugget", "adamantium_nugget", "flint_fragment",
        "obsidian_fragment", "emerald_shard", "diamond_shard", "quartz_shard" };
    private static final String[] MATERIALS = { "silver", "mithril", "adamantium", "flint", "obsidian", "emerald",
        "diamond", "quartz" };
    private static final String[] SOURCE_SYMBOLS = { "silverNugget", "mithrilNugget", "adamantiumNugget", "chipFlint",
        "shardObsidian", "shardEmerald", "shardDiamond", "shardNetherQuartz" };

    @Test
    public void allEightIdentitiesHaveIndependentSourceAndStackExpectations() {
        Map<String, ItemDefinition> bundle = R196GravelMaterialContent.create();
        Map<String, ItemDefinition> selected = R196ContentItems.gravelRegistrationDefinitions(bundle);
        assertEquals(Arrays.asList(NAMES), new ArrayList<String>(selected.keySet()));
        for (int index = 0; index < NAMES.length; index++) {
            String name = NAMES[index];
            ItemDefinition definition = selected.get(name);
            assertSame(bundle.get(name), definition);
            assertEquals("item:" + name, definition.getId());
            assertEquals(
                64,
                definition.getKnownStackLimit()
                    .getAsInt());
            assertEquals(Collections.singletonList("material:" + MATERIALS[index]), definition.getMaterialIds());
            assertEquals(
                Availability.ACTIVE,
                definition.getEvidence()
                    .getAvailability());
            assertTrue(
                definition.getEvidence()
                    .getSourceRefs()
                    .toString()
                    .contains(SOURCE_SYMBOLS[index]));
            assertTrue(
                definition.getEvidence()
                    .getSourceRefs()
                    .toString()
                    .contains(index < 3 ? "ItemNugget" : "ItemShard"));
            assertTrue(
                definition.getEvidence()
                    .getSourceRefs()
                    .contains("docs/reference/C01-04-gravel-material-source.md"));
            assertEquals(null, definition.getFoodId());
        }
        assertFalse(selected.containsKey("glass_shard"));
        assertFalse(selected.containsKey("copper_pickaxe"));
        assertFalse(selected.containsKey("red_apple"));
        assertFalse(selected.containsKey("bread"));
    }

    @Test
    public void extraActiveCandidatesCannotExpandTheRegistrationAllowlist() {
        Map<String, ItemDefinition> definitions = mutable();
        definitions.put("glass_shard", item("glass_shard", Availability.ACTIVE, 64, "material:glass", null));
        assertEquals(
            Arrays.asList(NAMES),
            new ArrayList<String>(
                R196ContentItems.gravelRegistrationDefinitions(definitions)
                    .keySet()));
    }

    @Test
    public void eachRequiredIdentityMustExistAndBeActive() {
        reject(() -> R196ContentItems.gravelRegistrationDefinitions(null));
        for (String name : NAMES) {
            Map<String, ItemDefinition> missing = mutable();
            missing.remove(name);
            reject(() -> R196ContentItems.gravelRegistrationDefinitions(missing));
            ItemDefinition source = R196GravelMaterialContent.create()
                .get(name);
            Map<String, ItemDefinition> inactive = mutable();
            inactive.put(
                name,
                item(
                    name,
                    Availability.INACTIVE,
                    64,
                    source.getMaterialIds()
                        .get(0),
                    null));
            reject(() -> R196ContentItems.gravelRegistrationDefinitions(inactive));
        }
    }

    @Test
    public void eachIdentityRejectsMissingFieldsAndMismatchedPersistedId() {
        for (String name : NAMES) {
            Map<String, ItemDefinition> unresolved = mutable();
            unresolved.put(
                name,
                new ItemDefinition(
                    "item:" + name,
                    evidence(Availability.UNRESOLVED, "stackLimit", "materialIds"),
                    null,
                    null,
                    null));
            reject(() -> R196ContentItems.gravelRegistrationDefinitions(unresolved));
            Map<String, ItemDefinition> mismatched = mutable();
            mismatched.put(
                name,
                item(
                    "different_item",
                    Availability.ACTIVE,
                    64,
                    R196GravelMaterialContent.create()
                        .get(name)
                        .getMaterialIds()
                        .get(0),
                    null));
            reject(() -> R196ContentItems.gravelRegistrationDefinitions(mismatched));
        }
    }

    @Test
    public void eachMaterialRejectsFoodsAndWrongOrMultipleSubstances() {
        for (String name : NAMES) {
            String material = R196GravelMaterialContent.create()
                .get(name)
                .getMaterialIds()
                .get(0);
            Map<String, ItemDefinition> food = mutable();
            food.put(name, item(name, Availability.ACTIVE, 64, material, "food:red_apple"));
            reject(() -> R196ContentItems.gravelRegistrationDefinitions(food));
            Map<String, ItemDefinition> wrong = mutable();
            wrong.put(name, item(name, Availability.ACTIVE, 64, "material:wood", null));
            reject(() -> R196ContentItems.gravelRegistrationDefinitions(wrong));
            Map<String, ItemDefinition> multiple = mutable();
            multiple.put(
                name,
                new ItemDefinition(
                    "item:" + name,
                    evidence(Availability.ACTIVE),
                    64,
                    Arrays.asList(material, "material:wood"),
                    null));
            reject(() -> R196ContentItems.gravelRegistrationDefinitions(multiple));
        }
    }

    @Test
    public void eachNewMaterialMustKeepItsSourcedStack64() {
        for (String name : NAMES) {
            String material = R196GravelMaterialContent.create()
                .get(name)
                .getMaterialIds()
                .get(0);
            for (int limit : new int[] { 1, 8, 16, 63, 65 }) {
                Map<String, ItemDefinition> changed = mutable();
                changed.put(name, item(name, Availability.ACTIVE, limit, material, null));
                reject(() -> R196ContentItems.gravelRegistrationDefinitions(changed));
            }
        }
    }

    @Test(expected = UnsupportedOperationException.class)
    public void sourcedBundleCannotBeMutated() {
        R196GravelMaterialContent.create()
            .clear();
    }

    @Test(expected = UnsupportedOperationException.class)
    public void validatedRegistrationPlanCannotBeMutated() {
        R196ContentItems.gravelRegistrationDefinitions(R196GravelMaterialContent.create())
            .clear();
    }

    private static Map<String, ItemDefinition> mutable() {
        return new LinkedHashMap<String, ItemDefinition>(R196GravelMaterialContent.create());
    }

    private static ItemDefinition item(String name, Availability availability, int limit, String material,
        String food) {
        return new ItemDefinition(
            "item:" + name,
            evidence(availability),
            limit,
            Collections.singletonList(material),
            food);
    }

    private static Evidence evidence(Availability availability, String... missing) {
        return new Evidence(
            availability,
            ContentCatalog.RULESET_SCOPE,
            Collections.singletonList("C01-04-test-fixture"),
            Collections.singletonList("DIFF-P-031"),
            Arrays.asList(missing),
            Collections.singletonList("C01-04 ordinary item-only preflight test"));
    }

    private static void reject(Runnable operation) {
        try {
            operation.run();
            fail("Expected invalid gravel material registration plan to be rejected");
        } catch (IllegalArgumentException expected) {
            // Expected rejection, without creating/registering a host Item.
        }
    }
}
