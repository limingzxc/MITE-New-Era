package com.github.limingzxc.mitenewera.item.repair;

/**
 * Read-only REPAIR-001 / DIFF-P-024 material quotations. The host supplies current ItemStack facts
 * and must revalidate them before committing a plan; this class never edits an item, anvil, inventory
 * or experience. DIFF-P-026 anvil wear depends on the item category and is not quoted here.
 */
public final class RepairQuoteRules {

    public enum Reason {
        READY,
        NO_TARGET,
        NO_MATERIAL,
        TARGET_NOT_DAMAGEABLE,
        TARGET_NOT_DAMAGED,
        TARGET_STACKED,
        MATERIAL_MISMATCH,
        STATION_MATERIAL_LOW,
        QUALITY_UNSUPPORTED,
        SKILL_MISSING
    }

    private RepairQuoteRules() {}

    /**
     * Immutable quoted input values. The target must be damageable; a repair ingredient may be an
     * ordinary nondamageable item represented by maxDamage=0/damage=0. For chainmail, repairCost is
     * the non-chainmail cost required by DIFF-P-024, not an already-adjusted chainmail cost.
     */
    public static final class ItemFacts {

        private final String itemId;
        private final String subtype;
        private final String material;
        private final float materialDurabilityFactor;
        private final int count;
        private final int maxDamage;
        private final int damage;
        private final int repairCost;
        private final int quality;
        private final boolean damageable;
        private final boolean artifact;
        private final boolean enchanted;
        private final boolean chainmail;

        public ItemFacts(String itemId, String subtype, String material, float materialDurabilityFactor, int count,
            int maxDamage, int damage, int repairCost, int quality, boolean damageable, boolean artifact,
            boolean enchanted, boolean chainmail) {
            if (itemId == null || itemId.isEmpty()
                || subtype == null
                || subtype.trim()
                    .isEmpty()
                || material == null
                || material.isEmpty()
                || !Float.isFinite(materialDurabilityFactor)
                || materialDurabilityFactor <= 0f
                || count < 1
                || maxDamage < 0
                || damageable && maxDamage < 1
                || damage < 0
                || damageable && damage > maxDamage
                || !damageable && damage != 0
                || repairCost < 0
                || damageable && repairCost < 1
                || quality < 0
                || quality > 7) throw new IllegalArgumentException("Invalid item facts");
            this.itemId = itemId;
            this.subtype = subtype;
            this.material = material;
            this.materialDurabilityFactor = materialDurabilityFactor;
            this.count = count;
            this.maxDamage = maxDamage;
            this.damage = damage;
            this.repairCost = repairCost;
            this.quality = quality;
            this.damageable = damageable;
            this.artifact = artifact;
            this.enchanted = enchanted;
            this.chainmail = chainmail;
        }

        public String getItemId() {
            return itemId;
        }

        public String getSubtype() {
            return subtype;
        }

        public String getMaterial() {
            return material;
        }

        public float getMaterialDurabilityFactor() {
            return materialDurabilityFactor;
        }

        public int getCount() {
            return count;
        }

        public int getMaxDamage() {
            return maxDamage;
        }

        public int getDamage() {
            return damage;
        }

        public int getRepairCost() {
            return repairCost;
        }

        public int getQuality() {
            return quality;
        }

        public boolean isDamageable() {
            return damageable;
        }

        public boolean isArtifact() {
            return artifact;
        }

        public boolean isEnchanted() {
            return enchanted;
        }

        public boolean isChainmail() {
            return chainmail;
        }
    }

    public static final class Context {

        private final float anvilDurabilityFactor;
        private final int maximumQuality;
        private final boolean skillsEnabled;
        private final boolean hasRepairSkill;
        private final boolean repairMaterialMatches;

        public Context(float anvilDurabilityFactor, int maximumQuality, boolean skillsEnabled, boolean hasRepairSkill,
            boolean repairMaterialMatches) {
            if (!Float.isFinite(anvilDurabilityFactor) || anvilDurabilityFactor <= 0f
                || maximumQuality < 0
                || maximumQuality > 7) throw new IllegalArgumentException("Invalid repair context");
            this.anvilDurabilityFactor = anvilDurabilityFactor;
            this.maximumQuality = maximumQuality;
            this.skillsEnabled = skillsEnabled;
            this.hasRepairSkill = hasRepairSkill;
            this.repairMaterialMatches = repairMaterialMatches;
        }

        public float getAnvilDurabilityFactor() {
            return anvilDurabilityFactor;
        }

        public int getMaximumQuality() {
            return maximumQuality;
        }

        public boolean isSkillsEnabled() {
            return skillsEnabled;
        }

        public boolean hasRepairSkill() {
            return hasRepairSkill;
        }

        /** The host resolves the actual repairItem contract, including per-item overrides. */
        public boolean isRepairMaterialMatches() {
            return repairMaterialMatches;
        }
    }

    /**
     * Quotes material repair. Material compatibility and the required skill are explicit host facts.
     * First unit repairs min(damage, maxDamage/repairCost), using twice that numerator for chainmail.
     * A batch repeats only while the next unit repairs exactly that first amount. A smaller final
     * remainder is left for a later quote. A quote is never permission to consume the inputs.
     */
    public static Quote quoteMaterial(ItemFacts target, ItemFacts material, Context context) {
        if (context == null) throw new IllegalArgumentException("Context is required");
        if (target == null) return rejected(Reason.NO_TARGET);
        if (material == null) return rejected(Reason.NO_MATERIAL);
        if (target.getCount() != 1) return rejected(Reason.TARGET_STACKED);
        if (!target.isDamageable()) return rejected(Reason.TARGET_NOT_DAMAGEABLE);
        if (target.getDamage() == 0) return rejected(Reason.TARGET_NOT_DAMAGED);
        if (!context.repairMaterialMatches) return rejected(Reason.MATERIAL_MISMATCH);
        if (target.getQuality() > context.getMaximumQuality()) return rejected(Reason.QUALITY_UNSUPPORTED);
        if (context.isSkillsEnabled() && !context.hasRepairSkill()) return rejected(Reason.SKILL_MISSING);
        if (context.getAnvilDurabilityFactor() < target.getMaterialDurabilityFactor())
            return rejected(Reason.STATION_MATERIAL_LOW);
        int firstRepair = firstRepairAmount(target);
        // Equivalent to subtract/recompute while the recomputed amount equals the first one. The
        // quotient is at least one and units*firstRepair never exceeds the original damage.
        int units = Math.min(target.getDamage() / firstRepair, material.getCount());
        int restored = units * firstRepair;
        int resultDamage = target.getDamage() - restored;
        return new Quote(Reason.READY, target, material, units, restored, resultDamage);
    }

    private static int firstRepairAmount(ItemFacts target) {
        long numerator = (long) target.getMaxDamage() * (target.isChainmail() ? 2L : 1L);
        long perUnit = numerator / target.getRepairCost();
        if (perUnit < 1L) throw new ArithmeticException("Repair amount is zero");
        // Clamp to the finite target damage before narrowing, so a valid doubled numerator is not
        // rejected merely because a hypothetical full unit exceeds the signed int range.
        return (int) Math.min(target.getDamage(), perUnit);
    }

    private static Quote rejected(Reason reason) {
        return new Quote(reason, null, null, 0, 0, 0);
    }

    public static final class Quote {

        private final Reason reason;
        private final ItemFacts target;
        private final ItemFacts material;
        private final int consumedMaterial;
        private final int restoredDamage;
        private final int resultDamage;

        private Quote(Reason reason, ItemFacts target, ItemFacts material, int consumedMaterial, int restoredDamage,
            int resultDamage) {
            this.reason = reason;
            this.target = target;
            this.material = material;
            this.consumedMaterial = consumedMaterial;
            this.restoredDamage = restoredDamage;
            this.resultDamage = resultDamage;
        }

        public Reason getReason() {
            return reason;
        }

        public boolean canStart() {
            return reason == Reason.READY;
        }

        public ItemFacts getTarget() {
            return target;
        }

        public ItemFacts getMaterial() {
            return material;
        }

        public int getConsumedMaterial() {
            return consumedMaterial;
        }

        public int getRestoredDamage() {
            return restoredDamage;
        }

        public int getResultDamage() {
            return resultDamage;
        }

    }
}
