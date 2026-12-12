package com.github.limingzxc.mitenewera.item.repair;

import java.util.Objects;

/** DIFF-P-009 work-grid merge quotations only; no anvil, stack, tag or inventory mutation. */
public final class SameItemRepairRules {

    private SameItemRepairRules() {}

    public enum Reason {
        READY,
        NO_FIRST_INPUT,
        NO_SECOND_INPUT,
        STACKED_INPUT,
        NON_REPAIRABLE_INPUT,
        IDENTITY_MISMATCH,
        QUALITY_MISMATCH,
        DURABILITY_MISMATCH,
        UNDAMAGED_INPUT,
        ENCHANTED_INPUT,
        DYE_MISMATCH,
        QUALITY_UNSUPPORTED,
        SKILL_MISSING
    }

    /**
     * Only modeled fields, not an ItemStack or NBT copy. dyeColor is the resolved final RGB, including
     * a dyeable item's default color; null means this item does not use dye. Fully worn damage=max is
     * supported as an explicit input domain without claiming such a stack is obtainable in the host.
     */
    public static final class ItemFacts {

        private final String itemId;
        private final int subtype;
        private final int count;
        private final int quality;
        private final boolean artifact;
        private final boolean repairable;
        private final int maxDamage;
        private final int damage;
        private final boolean enchanted;
        private final Integer dyeColor;

        public ItemFacts(String itemId, int subtype, int count, int quality, boolean artifact, boolean repairable,
            int maxDamage, int damage, boolean enchanted, Integer dyeColor) {
            if (itemId == null || itemId.trim()
                .isEmpty()
                || subtype < 0
                || subtype > 32767
                || count < 1
                || quality < 0
                || quality > 7
                || maxDamage < 0
                || repairable && maxDamage == 0
                || damage < 0
                || damage > maxDamage
                || dyeColor != null && (dyeColor < 0 || dyeColor > 0xFFFFFF)) {
                throw new IllegalArgumentException("Invalid same-item repair facts");
            }
            this.itemId = itemId;
            this.subtype = subtype;
            this.count = count;
            this.quality = quality;
            this.artifact = artifact;
            this.repairable = repairable;
            this.maxDamage = maxDamage;
            this.damage = damage;
            this.enchanted = enchanted;
            this.dyeColor = dyeColor;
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

        public int getQuality() {
            return quality;
        }

        public boolean isArtifact() {
            return artifact;
        }

        public boolean isRepairable() {
            return repairable;
        }

        public int getMaxDamage() {
            return maxDamage;
        }

        public int getDamage() {
            return damage;
        }

        public boolean isEnchanted() {
            return enchanted;
        }

        public Integer getDyeColor() {
            return dyeColor;
        }
    }

    /** Capability and additional identity comparison are resolved host facts, not client authority. */
    public static final class Context {

        private final float lowestProductionDifficulty;
        private final int maximumQuality;
        private final boolean skillsEnabled;
        private final boolean hasRepairSkill;
        private final boolean additionalIdentityMatches;

        public Context(float lowestProductionDifficulty, int maximumQuality, boolean skillsEnabled,
            boolean hasRepairSkill, boolean additionalIdentityMatches) {
            if (!Float.isFinite(lowestProductionDifficulty) || lowestProductionDifficulty < 0f
                || maximumQuality < 0
                || maximumQuality > 7) {
                throw new IllegalArgumentException("Invalid same-item repair context");
            }
            this.lowestProductionDifficulty = lowestProductionDifficulty;
            this.maximumQuality = maximumQuality;
            this.skillsEnabled = skillsEnabled;
            this.hasRepairSkill = hasRepairSkill;
            this.additionalIdentityMatches = additionalIdentityMatches;
        }
    }

    /**
     * Quotes the dynamic work-grid branch. The future adapter must resolve the proper identity/tag
     * comparison and revalidate both inputs before committing. This API does not compare arbitrary
     * tags or authorize copying them; its output retains only the explicit facts shown here.
     */
    public static Quote quote(ItemFacts first, ItemFacts second, Context context) {
        if (context == null) throw new IllegalArgumentException("Context is required");
        if (first == null) return rejected(Reason.NO_FIRST_INPUT);
        if (second == null) return rejected(Reason.NO_SECOND_INPUT);
        if (first.count != 1 || second.count != 1) return rejected(Reason.STACKED_INPUT);
        if (!first.repairable || !second.repairable) return rejected(Reason.NON_REPAIRABLE_INPUT);
        if (!first.itemId.equals(second.itemId) || first.subtype != second.subtype
            || first.artifact != second.artifact
            || !context.additionalIdentityMatches) return rejected(Reason.IDENTITY_MISMATCH);
        if (first.quality != second.quality) return rejected(Reason.QUALITY_MISMATCH);
        if (first.maxDamage != second.maxDamage) return rejected(Reason.DURABILITY_MISMATCH);
        if (first.damage == 0 || second.damage == 0) return rejected(Reason.UNDAMAGED_INPUT);
        if (first.enchanted || second.enchanted) return rejected(Reason.ENCHANTED_INPUT);
        if (!Objects.equals(first.dyeColor, second.dyeColor)) return rejected(Reason.DYE_MISMATCH);
        if (first.quality > context.maximumQuality) return rejected(Reason.QUALITY_UNSUPPORTED);
        if (context.skillsEnabled && !context.hasRepairSkill) return rejected(Reason.SKILL_MISSING);

        long remaining = (long) first.maxDamage - first.damage + second.maxDamage - second.damage;
        int resultDamage = first.maxDamage - (int) Math.min(first.maxDamage, remaining);
        ItemFacts output = new ItemFacts(
            first.itemId,
            first.subtype,
            1,
            first.quality,
            first.artifact,
            true,
            first.maxDamage,
            resultDamage,
            false,
            first.dyeColor);
        return new Quote(Reason.READY, new Terms(output, context.lowestProductionDifficulty / 2f));
    }

    private static Quote rejected(Reason reason) {
        return new Quote(reason, null);
    }

    /** Immutable description only; consuming two inputs and producing this item remains a host transaction. */
    public static final class Terms {

        private final ItemFacts output;
        private final float difficulty;

        private Terms(ItemFacts output, float difficulty) {
            this.output = output;
            this.difficulty = difficulty;
        }

        public ItemFacts getOutput() {
            return output;
        }

        public float getUnmodifiedDifficulty() {
            return difficulty;
        }

        public boolean isManufacturingXpExempt() {
            return true;
        }

        public int getConsumedFirstCount() {
            return 1;
        }

        public int getConsumedSecondCount() {
            return 1;
        }
    }

    public static final class Quote {

        private final Reason reason;
        private final Terms terms;

        private Quote(Reason reason, Terms terms) {
            this.reason = reason;
            this.terms = terms;
        }

        public boolean canStart() {
            return reason == Reason.READY;
        }

        public Reason getReason() {
            return reason;
        }

        /** Rejected quotes have no output or consumption terms. Even READY is not a commit permission. */
        public Terms getTerms() {
            return terms;
        }
    }
}
