package com.github.limingzxc.mitenewera.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Immutable, evidence-scoped definitions. Active means usable by this definition schema, not
 * registered, obtainable or consumable in Minecraft. Instances, recipes and transactions live elsewhere.
 */
public final class ContentCatalog {

    public static final int SCHEMA_VERSION = 1;
    public static final String RULESET_SCOPE = "R196-definition-core";

    public enum Availability {
        ACTIVE,
        INACTIVE,
        UNRESOLVED
    }

    /** Sources and rule IDs describe this definition's fields, never a claim of complete item behavior. */
    public static final class Evidence {

        private final Availability availability;
        private final String rulesetScope;
        private final List<String> sourceRefs;
        private final List<String> ruleRefs;
        private final List<String> unresolvedFields;
        private final List<String> projectDecisions;

        public Evidence(Availability availability, String rulesetScope, List<String> sourceRefs, List<String> ruleRefs,
            List<String> unresolvedFields, List<String> projectDecisions) {
            if (availability == null) throw new IllegalArgumentException("Availability is required");
            this.availability = availability;
            this.rulesetScope = text(rulesetScope, "rulesetScope");
            this.sourceRefs = strings(sourceRefs, "sourceRefs", true);
            this.ruleRefs = strings(ruleRefs, "ruleRefs", true);
            this.unresolvedFields = strings(unresolvedFields, "unresolvedFields", false);
            this.projectDecisions = strings(projectDecisions, "projectDecisions", false);
            if ((availability == Availability.UNRESOLVED) != !this.unresolvedFields.isEmpty()) {
                throw new IllegalArgumentException("Only unresolved definitions must declare their missing fields");
            }
        }

        public Availability getAvailability() {
            return availability;
        }

        public String getRulesetScope() {
            return rulesetScope;
        }

        public List<String> getSourceRefs() {
            return sourceRefs;
        }

        public List<String> getRuleRefs() {
            return ruleRefs;
        }

        public List<String> getUnresolvedFields() {
            return unresolvedFields;
        }

        public List<String> getProjectDecisions() {
            return projectDecisions;
        }
    }

    public abstract static class Definition {

        private final String id;
        private final Evidence evidence;

        private Definition(String id, String kind, Evidence evidence) {
            this.id = identifier(id, kind);
            if (evidence == null) throw new IllegalArgumentException("Evidence is required: " + id);
            if (!RULESET_SCOPE.equals(evidence.rulesetScope)) {
                throw new IllegalArgumentException("Wrong ruleset scope: " + id);
            }
            this.evidence = evidence;
        }

        public final String getId() {
            return id;
        }

        public final Evidence getEvidence() {
            return evidence;
        }
    }

    public static final class QualityDefinition extends Definition {

        private final int ordinal;
        private final float durabilityMultiplier;
        private final int craftingDifficultyMultiplier;

        public QualityDefinition(String id, Evidence evidence, int ordinal, float durabilityMultiplier,
            int craftingDifficultyMultiplier) {
            super(id, "quality", evidence);
            complete(evidence);
            if (ordinal < 0 || ordinal > 7) throw new IllegalArgumentException("Quality ordinal must be in [0,7]");
            positive(durabilityMultiplier, "durabilityMultiplier");
            if (craftingDifficultyMultiplier < 1) {
                throw new IllegalArgumentException("Crafting difficulty multiplier must be positive");
            }
            this.ordinal = ordinal;
            this.durabilityMultiplier = durabilityMultiplier;
            this.craftingDifficultyMultiplier = craftingDifficultyMultiplier;
        }

        public int getOrdinal() {
            return ordinal;
        }

        public float getDurabilityMultiplier() {
            return durabilityMultiplier;
        }

        public int getCraftingDifficultyMultiplier() {
            return craftingDifficultyMultiplier;
        }
    }

    public static final class MaterialDefinition extends Definition {

        private final float durabilityFactor;
        private final boolean metal;
        private final int minimumHarvestLevel;
        private final float harvestEfficiencyFactor;
        private final float toolDamageBonus;
        private final int enchantability;
        private final String maximumQualityId;

        public MaterialDefinition(String id, Evidence evidence, float durabilityFactor, boolean metal,
            int minimumHarvestLevel, float harvestEfficiencyFactor, float toolDamageBonus, int enchantability,
            String maximumQualityId) {
            super(id, "material", evidence);
            complete(evidence);
            positive(durabilityFactor, "durabilityFactor");
            positive(harvestEfficiencyFactor, "harvestEfficiencyFactor");
            if (minimumHarvestLevel < 0 || enchantability < 0
                || !Float.isFinite(toolDamageBonus)
                || toolDamageBonus < 0) {
                throw new IllegalArgumentException(
                    "Material level, enchantability and damage bonus must be nonnegative");
            }
            this.durabilityFactor = durabilityFactor;
            this.metal = metal;
            this.minimumHarvestLevel = minimumHarvestLevel;
            this.harvestEfficiencyFactor = harvestEfficiencyFactor;
            this.toolDamageBonus = toolDamageBonus;
            this.enchantability = enchantability;
            this.maximumQualityId = identifier(maximumQualityId, "quality");
        }

        public float getDurabilityFactor() {
            return durabilityFactor;
        }

        public boolean isMetal() {
            return metal;
        }

        public int getMinimumHarvestLevel() {
            return minimumHarvestLevel;
        }

        /** EQUIP-002: material minimum and the derived tool level are different values. */
        public int getToolHarvestLevel() {
            return minimumHarvestLevel == 0 ? 0 : metal ? minimumHarvestLevel : minimumHarvestLevel - 1;
        }

        public float getHarvestEfficiencyFactor() {
            return harvestEfficiencyFactor;
        }

        public float getToolDamageBonus() {
            return toolDamageBonus;
        }

        public int getEnchantability() {
            return enchantability;
        }

        public String getMaximumQualityId() {
            return maximumQualityId;
        }
    }

    /** Nominal registration values, not capacity-clipped intake or long-term nutrient point amounts. */
    public static final class FoodDefinition extends Definition {

        private final int nominalSatiation;
        private final int nominalNutrition;
        private final int sugarContentUnits;
        private final boolean protein;
        private final boolean essentialFat;
        private final boolean phytonutrients;

        public FoodDefinition(String id, Evidence evidence, int nominalSatiation, int nominalNutrition,
            int sugarContentUnits, boolean protein, boolean essentialFat, boolean phytonutrients) {
            super(id, "food", evidence);
            complete(evidence);
            if (nominalSatiation < 0 || nominalNutrition < 0 || sugarContentUnits < 0) {
                throw new IllegalArgumentException("Nominal food registration values must be nonnegative");
            }
            this.nominalSatiation = nominalSatiation;
            this.nominalNutrition = nominalNutrition;
            this.sugarContentUnits = sugarContentUnits;
            this.protein = protein;
            this.essentialFat = essentialFat;
            this.phytonutrients = phytonutrients;
        }

        public int getNominalSatiation() {
            return nominalSatiation;
        }

        public int getNominalNutrition() {
            return nominalNutrition;
        }

        public int getSugarContentUnits() {
            return sugarContentUnits;
        }

        public boolean hasProtein() {
            return protein;
        }

        public boolean hasEssentialFat() {
            return essentialFat;
        }

        public boolean hasPhytonutrients() {
            return phytonutrients;
        }
    }

    /** The minimal schema covers stack count, material references and an optional nominal food profile. */
    public static final class ItemDefinition extends Definition {

        private final Integer stackLimit;
        private final List<String> materialIds;
        private final String foodId;

        public ItemDefinition(String id, Evidence evidence, Integer stackLimit, List<String> materialIds,
            String foodId) {
            super(id, "item", evidence);
            missing(evidence, "stackLimit", stackLimit == null);
            missing(evidence, "materialIds", materialIds == null);
            for (String field : evidence.unresolvedFields) {
                if (!field.equals("stackLimit") && !field.equals("materialIds")) {
                    throw new IllegalArgumentException("Unknown unresolved item field: " + field);
                }
            }
            if (stackLimit != null && stackLimit < 1)
                throw new IllegalArgumentException("Stack limit must be positive");
            this.stackLimit = stackLimit;
            this.materialIds = materialIds == null ? null : strings(materialIds, "materialIds", false);
            if (this.materialIds != null) {
                for (String materialId : this.materialIds) identifier(materialId, "material");
            }
            this.foodId = foodId == null ? null : identifier(foodId, "food");
        }

        public OptionalInt getKnownStackLimit() {
            return stackLimit == null ? OptionalInt.empty() : OptionalInt.of(stackLimit);
        }

        public List<String> getMaterialIds() {
            if (materialIds == null) throw new IllegalStateException("Material references are unresolved: " + getId());
            return materialIds;
        }

        /** Null explicitly means this minimal definition does not claim a food profile. */
        public String getFoodId() {
            return foodId;
        }
    }

    private final String contentVersion;
    private final Map<String, QualityDefinition> qualities;
    private final Map<String, MaterialDefinition> materials;
    private final Map<String, FoodDefinition> foods;
    private final Map<String, ItemDefinition> items;

    public ContentCatalog(String contentVersion, List<QualityDefinition> qualities, List<MaterialDefinition> materials,
        List<FoodDefinition> foods, List<ItemDefinition> items) {
        this.contentVersion = text(contentVersion, "contentVersion");
        this.qualities = index(qualities);
        this.materials = index(materials);
        this.foods = index(foods);
        this.items = index(items);
        Set<Integer> ordinals = new LinkedHashSet<Integer>();
        for (QualityDefinition quality : this.qualities.values()) {
            if (!ordinals.add(quality.ordinal)) throw new IllegalArgumentException("Duplicate quality ordinal");
        }
        for (MaterialDefinition material : this.materials.values()) {
            reference(material, material.maximumQualityId, this.qualities);
        }
        for (ItemDefinition item : this.items.values()) {
            if (item.materialIds != null) {
                for (String materialId : item.materialIds) reference(item, materialId, this.materials);
            }
            if (item.foodId != null) reference(item, item.foodId, this.foods);
        }
    }

    public String getContentVersion() {
        return contentVersion;
    }

    public Map<String, QualityDefinition> getQualities() {
        return qualities;
    }

    public Map<String, MaterialDefinition> getMaterials() {
        return materials;
    }

    public Map<String, FoodDefinition> getFoods() {
        return foods;
    }

    /**
     * Includes explicit candidates. A gameplay adapter must use requireActiveItem, then validate its own wider schema.
     */
    public Map<String, ItemDefinition> getItems() {
        return items;
    }

    public ItemDefinition requireActiveItem(String id) {
        return active(id, items);
    }

    public FoodDefinition requireActiveFood(String id) {
        return active(id, foods);
    }

    public MaterialDefinition requireActiveMaterial(String id) {
        return active(id, materials);
    }

    public QualityDefinition requireActiveQuality(String id) {
        return active(id, qualities);
    }

    private static <T extends Definition> Map<String, T> index(List<T> definitions) {
        if (definitions == null) throw new IllegalArgumentException("Definition list is required");
        Map<String, T> result = new LinkedHashMap<String, T>();
        for (T definition : definitions) {
            if (definition == null) throw new IllegalArgumentException("Null definition");
            if (result.put(definition.getId(), definition) != null) {
                throw new IllegalArgumentException("Duplicate definition: " + definition.getId());
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static <T extends Definition> T active(String id, Map<String, T> definitions) {
        T definition = definitions.get(id);
        if (definition == null || definition.getEvidence().availability != Availability.ACTIVE) {
            throw new IllegalArgumentException("Definition is absent or unavailable: " + id);
        }
        return definition;
    }

    private static void reference(Definition owner, String targetId, Map<String, ? extends Definition> definitions) {
        Definition target = definitions.get(targetId);
        if (target == null) throw new IllegalArgumentException(owner.getId() + " references missing " + targetId);
        if (owner.getEvidence().availability == Availability.ACTIVE
            && target.getEvidence().availability != Availability.ACTIVE) {
            throw new IllegalArgumentException(owner.getId() + " references unavailable " + targetId);
        }
    }

    private static void complete(Evidence evidence) {
        if (!evidence.unresolvedFields.isEmpty()) {
            throw new IllegalArgumentException("This schema requires explicit values for all fields");
        }
    }

    private static void missing(Evidence evidence, String field, boolean absent) {
        if (absent != evidence.unresolvedFields.contains(field)) {
            throw new IllegalArgumentException("Missing field must be declared exactly: " + field);
        }
    }

    private static void positive(float value, String name) {
        if (!Float.isFinite(value) || value <= 0)
            throw new IllegalArgumentException(name + " must be finite and positive");
    }

    private static String identifier(String value, String kind) {
        if (value == null || !value.matches(kind + ":[a-z0-9][a-z0-9_./-]*")) {
            throw new IllegalArgumentException("Expected a stable " + kind + " ID: " + value);
        }
        return value;
    }

    private static String text(String value, String name) {
        if (value == null || value.isEmpty() || !value.equals(value.trim())) {
            throw new IllegalArgumentException(name + " must be nonempty and have no surrounding whitespace");
        }
        return value;
    }

    private static List<String> strings(List<String> values, String name, boolean nonempty) {
        if (values == null || (nonempty && values.isEmpty())) {
            throw new IllegalArgumentException(name + " must be explicitly provided");
        }
        Set<String> unique = new LinkedHashSet<String>();
        for (String value : values) {
            if (!unique.add(text(value, name))) throw new IllegalArgumentException("Duplicate " + name + ": " + value);
        }
        return Collections.unmodifiableList(new ArrayList<String>(unique));
    }
}
