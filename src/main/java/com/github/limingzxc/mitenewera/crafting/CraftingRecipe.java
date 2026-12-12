package com.github.limingzxc.mitenewera.crafting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Explicit, resolved static recipe data. Constructing a recipe does not register it with Minecraft. */
public final class CraftingRecipe {

    public static final int WILDCARD_SUBTYPE = 32767;

    private final String id;
    private final int matchOrder;
    private final List<String> sources;
    private final int width;
    private final int height;
    private final List<Ingredient> ingredients;
    private final boolean shaped;
    private final String outputId;
    private final int outputCount;
    private final float unmodifiedDifficulty;
    private final Integer maximumQuality;
    private final Float requiredBenchDurability;
    private final int[] storedSkillsets;
    private final boolean xpExempt;
    private final boolean forbidden;

    /**
     * Null maximumQuality explicitly means an unqualified output; null bench requirement means none;
     * null storedSkillsets means verified absent (DIFF-P-099), never unknown. Shaped cells include null
     * spaces and retain their declared width. Shapeless ingredients must all be nonnull.
     */
    public CraftingRecipe(String id, int matchOrder, List<String> sources, int width, int height,
        List<Ingredient> ingredients, boolean shaped, String outputId, int outputCount, float unmodifiedDifficulty,
        Integer maximumQuality, Float requiredBenchDurability, int[] storedSkillsets, boolean xpExempt,
        boolean forbidden) {
        this.id = identifier(id, "recipe");
        if (matchOrder < 0) throw new IllegalArgumentException("Negative match order");
        this.matchOrder = matchOrder;
        if (sources == null || sources.isEmpty()) throw new IllegalArgumentException("Recipe evidence is required");
        List<String> copiedSources = new ArrayList<String>();
        for (String source : sources) {
            if (source == null || source.trim()
                .isEmpty()) throw new IllegalArgumentException("Empty recipe evidence");
            copiedSources.add(source);
        }
        this.sources = Collections.unmodifiableList(copiedSources);
        if (width < 1 || width > 3
            || height < 1
            || height > 3
            || ingredients == null
            || ingredients.isEmpty()
            || shaped && ingredients.size() != width * height
            || !shaped && ingredients.size() > width * height)
            throw new IllegalArgumentException("Invalid recipe dimensions");
        boolean any = false;
        for (Ingredient ingredient : ingredients) {
            if (!shaped && ingredient == null) throw new IllegalArgumentException("Shapeless empty ingredient");
            any |= ingredient != null;
        }
        if (!any) throw new IllegalArgumentException("Empty recipe");
        this.width = width;
        this.height = height;
        this.ingredients = Collections.unmodifiableList(new ArrayList<Ingredient>(ingredients));
        this.shaped = shaped;
        this.outputId = identifier(outputId, "item");
        if (outputCount < 1) throw new IllegalArgumentException("Output count must be positive");
        this.outputCount = outputCount;
        nonnegative(unmodifiedDifficulty, "difficulty");
        this.unmodifiedDifficulty = unmodifiedDifficulty;
        if (maximumQuality != null) quality(maximumQuality);
        this.maximumQuality = maximumQuality;
        if (requiredBenchDurability != null) {
            nonnegative(requiredBenchDurability, "bench durability");
            if (requiredBenchDurability == 0f) throw new IllegalArgumentException("Bench durability must be positive");
        }
        this.requiredBenchDurability = requiredBenchDurability;
        if (storedSkillsets != null) {
            if (storedSkillsets.length == 0) throw new IllegalArgumentException("Use null for no skill requirement");
            for (int skillset : storedSkillsets) {
                if (skillset <= 0) throw new IllegalArgumentException("Skillset masks must be positive");
            }
        }
        this.storedSkillsets = storedSkillsets == null ? null : storedSkillsets.clone();
        this.xpExempt = xpExempt;
        this.forbidden = forbidden;
    }

    public String getId() {
        return id;
    }

    public int getMatchOrder() {
        return matchOrder;
    }

    public List<String> getSources() {
        return sources;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public List<Ingredient> getIngredients() {
        return ingredients;
    }

    public boolean isShaped() {
        return shaped;
    }

    public String getOutputId() {
        return outputId;
    }

    public int getOutputCount() {
        return outputCount;
    }

    public float getUnmodifiedDifficulty() {
        return unmodifiedDifficulty;
    }

    public Integer getMaximumQuality() {
        return maximumQuality;
    }

    public Float getRequiredBenchDurability() {
        return requiredBenchDurability;
    }

    public int[] getStoredSkillsets() {
        return storedSkillsets == null ? null : storedSkillsets.clone();
    }

    public boolean isXpExempt() {
        return xpExempt;
    }

    public boolean isForbidden() {
        return forbidden;
    }

    static void quality(int ordinal) {
        if (ordinal < 0 || ordinal > 7) throw new IllegalArgumentException("Quality ordinal must be in [0,7]");
    }

    static void nonnegative(float value, String field) {
        if (!Float.isFinite(value) || value < 0f) throw new IllegalArgumentException("Invalid " + field);
    }

    static String identifier(String value, String kind) {
        if (value == null || !value.matches(kind + ":[a-z0-9][a-z0-9_./-]*")) {
            throw new IllegalArgumentException("Invalid " + kind + " ID");
        }
        return value;
    }

    /** One item/subtype predicate in a static matcher; consumption and container returns are separate rules. */
    public static final class Ingredient {

        private final String itemId;
        private final int subtype;

        public Ingredient(String itemId, int subtype) {
            this.itemId = identifier(itemId, "item");
            if (subtype < 0 || subtype > WILDCARD_SUBTYPE) throw new IllegalArgumentException("Invalid subtype");
            this.subtype = subtype;
        }

        public String getItemId() {
            return itemId;
        }

        public int getSubtype() {
            return subtype;
        }

        boolean matches(Stack stack) {
            return stack != null && itemId.equals(stack.itemId)
                && (subtype == WILDCARD_SUBTYPE || subtype == stack.subtype);
        }
    }

    /** Only the value fields consulted by this static matcher; other NBT policies need another matcher. */
    public static final class Stack {

        private final String itemId;
        private final int subtype;
        private final int count;
        private final int damage;

        public Stack(String itemId, int subtype, int count, int damage) {
            this.itemId = identifier(itemId, "item");
            if (subtype < 0 || subtype >= WILDCARD_SUBTYPE || count < 1 || damage < 0) {
                throw new IllegalArgumentException("Invalid occupied stack");
            }
            this.subtype = subtype;
            this.count = count;
            this.damage = damage;
        }

        public String getItemId() {
            return itemId;
        }

        public int getSubtype() {
            return subtype;
        }

        public int getCount() {
            return count;
        }

        public int getDamage() {
            return damage;
        }
    }
}
