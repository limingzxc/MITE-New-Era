package com.github.limingzxc.mitenewera.harvest;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import com.github.limingzxc.mitenewera.player.action.ActionCostRules;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/**
 * GATHER-004/005, SURV-022/023 and DIFF-P-003/004 calculations for a future authoritative adapter.
 * Plans are read-only: they do not break blocks, debit hunger or damage items. The server adapter owns commit and
 * duplicate-update handling.
 */
public final class HarvestRules {

    static final float INSTANT_RELATIVE_HARDNESS = 0.0029296875f;

    private HarvestRules() {}

    public enum Admission {
        OPEN,
        AIR,
        UNBREAKABLE,
        NO_FOOD_ENERGY,
        WRONG_TOOL_KIND,
        HARVEST_LEVEL_LOW,
        NO_STRENGTH
    }

    public enum CompletionStatus {
        READY,
        DENIED,
        STALE_STATE,
        INCOMPLETE,
        ALREADY_COMMITTED
    }

    /** Block facts must come from the current metadata, not from the material's default hardness/level. */
    public static final class Target {

        private final String blockId;
        private final int metadata;
        private final String materialId;
        private final float hardness;
        private final int minimumHarvestLevel;
        private final boolean requiresTool;
        private final boolean portable;
        private final boolean web;
        private final boolean air;

        public Target(String blockId, String materialId, float hardness, int minimumHarvestLevel, boolean requiresTool,
            boolean portable, boolean web, boolean air) {
            this(blockId, -1, materialId, hardness, minimumHarvestLevel, requiresTool, portable, web, air);
        }

        /** Metadata-aware constructor used by server resolvers so a material profile cannot drift across variants. */
        public Target(String blockId, int metadata, String materialId, float hardness, int minimumHarvestLevel,
            boolean requiresTool, boolean portable, boolean web, boolean air) {
            this.blockId = identifier(blockId);
            if (metadata < -1 || metadata > 15) throw new IllegalArgumentException("Block metadata must be in [-1,15]");
            this.metadata = metadata;
            this.materialId = identifier(materialId);
            if (!Float.isFinite(hardness) || minimumHarvestLevel < 0) {
                throw new IllegalArgumentException("Finite hardness and nonnegative block harvest level are required");
            }
            this.hardness = hardness;
            this.minimumHarvestLevel = minimumHarvestLevel;
            this.requiresTool = requiresTool;
            this.portable = portable;
            this.web = web;
            this.air = air;
        }

        public float getHardness() {
            return hardness;
        }

        public String getBlockId() {
            return blockId;
        }

        public int getMetadata() {
            return metadata;
        }

        public int getMinimumHarvestLevel() {
            return minimumHarvestLevel;
        }

        public boolean isAir() {
            return air;
        }

        public boolean requiresTool() {
            return requiresTool;
        }

        public boolean isWeb() {
            return web;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Target)) return false;
            Target that = (Target) other;
            return metadata == that.metadata && Float.floatToIntBits(hardness) == Float.floatToIntBits(that.hardness)
                && minimumHarvestLevel == that.minimumHarvestLevel
                && requiresTool == that.requiresTool
                && portable == that.portable
                && web == that.web
                && air == that.air
                && blockId.equals(that.blockId)
                && materialId.equals(that.materialId);
        }

        @Override
        public int hashCode() {
            int result = blockId.hashCode();
            result = 31 * result + metadata;
            result = 31 * result + materialId.hashCode();
            result = 31 * result + Float.floatToIntBits(hardness);
            result = 31 * result + minimumHarvestLevel;
            result = 31 * result + (requiresTool ? 1 : 0);
            result = 31 * result + (portable ? 1 : 0);
            result = 31 * result + (web ? 1 : 0);
            return 31 * result + (air ? 1 : 0);
        }
    }

    /**
     * Explicit effective sets encode the tool category. A material name alone never implies effectiveness.
     * Special cases (for example axe/sandstone slab) must be resolved into the block set by content.
     */
    public static final class Tool {

        private final Set<String> effectiveMaterials;
        private final Set<String> effectiveBlocks;
        private final int harvestLevel;
        private final float baseEfficiency;
        private final float materialEfficiency;
        private final float blockDecayRate;
        private final boolean damageable;

        public Tool(Set<String> effectiveMaterials, Set<String> effectiveBlocks, int materialMinimumHarvestLevel,
            boolean metal, float baseEfficiency, float materialEfficiency, float blockDecayRate, boolean damageable) {
            this.effectiveMaterials = identifiers(effectiveMaterials);
            this.effectiveBlocks = identifiers(effectiveBlocks);
            if (materialMinimumHarvestLevel < 0 || !Float.isFinite(baseEfficiency)
                || baseEfficiency < 0.0f
                || !Float.isFinite(materialEfficiency)
                || materialEfficiency <= 0.0f
                || !Float.isFinite(blockDecayRate)
                || blockDecayRate < 0.0f) {
                throw new IllegalArgumentException("Tool values must be finite and within their nonnegative domain");
            }
            harvestLevel = materialMinimumHarvestLevel == 0 ? 0
                : metal ? materialMinimumHarvestLevel : materialMinimumHarvestLevel - 1;
            this.baseEfficiency = baseEfficiency;
            this.materialEfficiency = materialEfficiency;
            this.blockDecayRate = blockDecayRate;
            this.damageable = damageable;
        }

        public int getHarvestLevel() {
            return harvestLevel;
        }

        public boolean matchesKind(Target target) {
            return effectiveMaterials.contains(target.materialId) || effectiveBlocks.contains(target.blockId);
        }

        public boolean isEffective(Target target) {
            return matchesKind(target) && harvestLevel >= target.minimumHarvestLevel;
        }

        public float getStrength(Target target) {
            return isEffective(target) ? finiteResult(baseEfficiency * materialEfficiency) : 0.0f;
        }
    }

    /** -1 means absent for potion amplifiers. Efficiency is bounded to the R196 enchantment's five levels. */
    public static final class Modifiers {

        private final int efficiencyLevel;
        private final int hasteAmplifier;
        private final int fatigueAmplifier;
        private final boolean headUnderwater;
        private final boolean aquaAffinity;
        private final boolean onGround;
        private final boolean foodEnergy;
        private final int level;

        public Modifiers(int efficiencyLevel, int hasteAmplifier, int fatigueAmplifier, boolean headUnderwater,
            boolean aquaAffinity, boolean onGround, boolean foodEnergy, int level) {
            if (efficiencyLevel < 0 || efficiencyLevel > 5
                || hasteAmplifier < -1
                || hasteAmplifier > 255
                || fatigueAmplifier < -1
                || fatigueAmplifier > 255
                || level < ProgressionRules.MIN_LEVEL
                || level > ProgressionRules.MAX_LEVEL) {
                throw new IllegalArgumentException("Modifiers exceed the supported R196 rule domain");
            }
            this.efficiencyLevel = efficiencyLevel;
            this.hasteAmplifier = hasteAmplifier;
            this.fatigueAmplifier = fatigueAmplifier;
            this.headUnderwater = headUnderwater;
            this.aquaAffinity = aquaAffinity;
            this.onGround = onGround;
            this.foodEnergy = foodEnergy;
            this.level = level;
        }
    }

    /** Pure calculation deliberately retains the no-energy /5, independently of survival action admission. */
    public static float calculateStrength(Target target, Tool tool, Modifiers modifiers) {
        required(target, modifiers);
        if (target.air) return 0.0f;
        if (target.hardness == 0.0f) return 1.0f;
        float minimum = target.portable ? target.hardness * 4.0f : 0.0f;
        float strength;
        boolean effective = tool != null && tool.isEffective(target);
        if (target.portable) {
            strength = minimum;
        } else {
            strength = tool == null ? 0.0f : tool.getStrength(target);
            if (strength < 1.0f) {
                strength = target.requiresTool ? 0.0f : 1.0f;
            } else if (modifiers.efficiencyLevel > 0) {
                strength += modifiers.efficiencyLevel * modifiers.efficiencyLevel + 1;
            }
        }
        if (target.web && !effective) strength *= 0.2f;
        if (modifiers.hasteAmplifier >= 0) strength *= 1.0f + 0.2f * (modifiers.hasteAmplifier + 1);
        if (modifiers.fatigueAmplifier >= 0) strength *= 1.0f - 0.2f * (modifiers.fatigueAmplifier + 1);
        if (modifiers.headUnderwater && !modifiers.aquaAffinity) strength /= 5.0f;
        if (!modifiers.onGround) strength /= 5.0f;
        if (!modifiers.foodEnergy) strength /= 5.0f;
        strength *= 1.0f + 0.02f * modifiers.level;
        return finiteResult(Math.max(strength, minimum));
    }

    /**
     * Progress is zero for air, negative hardness or nonpositive strength, and one for instant branches.
     * The reciprocal then /512 retains the source's float32 evaluation order.
     */
    public static float calculateProgress(Target target, float strength) {
        if (target == null || !Float.isFinite(strength)) {
            throw new IllegalArgumentException("A target and finite strength are required");
        }
        return target.air ? 0f : calculateProgress(target.hardness, strength);
    }

    static float calculateProgress(float hardness, float strength) {
        if (hardness < 0.0f) return 0.0f;
        if (hardness == 0.0f) return 1.0f;
        if (strength <= 0.0f) return 0.0f;
        float relativeHardness = hardness / strength;
        return relativeHardness < INSTANT_RELATIVE_HARDNESS ? 1.0f : 1.0f / relativeHardness / 512.0f;
    }

    /**
     * Survival admission is stricter than calculation. Distance, permissions and world identity remain host checks.
     * Creative block-breaking semantics are outside this survival preview.
     */
    public static Preview previewSurvival(Target target, Tool tool, Modifiers modifiers) {
        float strength = calculateStrength(target, tool, modifiers);
        float progress = calculateProgress(target, strength);
        Admission admission = Admission.OPEN;
        if (target.air) admission = Admission.AIR;
        else if (target.hardness < 0.0f) admission = Admission.UNBREAKABLE;
        else if (target.hardness > 0.0f && !modifiers.foodEnergy) admission = Admission.NO_FOOD_ENERGY;
        else if (target.hardness > 0.0f && !target.portable && target.requiresTool) {
            if (tool == null || !tool.matchesKind(target)) admission = Admission.WRONG_TOOL_KIND;
            else if (!tool.isEffective(target)) admission = Admission.HARVEST_LEVEL_LOW;
        }
        if (admission == Admission.OPEN && progress <= 0.0f) admission = Admission.NO_STRENGTH;
        return new Preview(target, tool, admission, strength, progress);
    }

    /**
     * Plans the qualifying same-target/same-tool update and delegates its hunger amount to B06.
     * The server adapter must deduplicate repeated requests within one world tick and apply a plan in server order.
     */
    public static UpdatePlan planSurvivalUpdate(Preview current, boolean sameTarget, boolean sameTool,
        boolean validDamageBlockPath, boolean repeatedProgressUpdate, boolean oneHitValidBranch,
        int highestEnduranceLevel) {
        return planSurvivalUpdate(
            current,
            sameTarget,
            sameTool,
            validDamageBlockPath,
            repeatedProgressUpdate,
            oneHitValidBranch,
            highestEnduranceLevel,
            false);
    }

    public static UpdatePlan planSurvivalUpdate(Preview current, boolean sameTarget, boolean sameTool,
        boolean validDamageBlockPath, boolean repeatedProgressUpdate, boolean oneHitValidBranch,
        int highestEnduranceLevel, boolean creative) {
        if (current == null || highestEnduranceLevel < 0 || highestEnduranceLevel > 5) {
            throw new IllegalArgumentException("A current preview and Endurance level in [0,5] are required");
        }
        boolean advance = current.isAllowed() && sameTarget
            && sameTool
            && validDamageBlockPath
            && (repeatedProgressUpdate || oneHitValidBranch);
        float hunger = advance ? ActionCostRules.validMiningUpdateCost(
            sameTarget,
            sameTool,
            validDamageBlockPath,
            repeatedProgressUpdate,
            oneHitValidBranch,
            creative,
            highestEnduranceLevel) : 0.0f;
        return new UpdatePlan(advance ? current.progress : 0.0f, hunger);
    }

    static CompletionPlan alreadyCommittedCompletion() {
        return new CompletionPlan(CompletionStatus.ALREADY_COMMITTED, 0);
    }

    static UpdatePlan noProgressUpdate() {
        return new UpdatePlan(0.0f, 0.0f);
    }

    /**
     * Revalidated completion produces an internal damage request for the unified ItemDamage service.
     * Hunger is never charged again here. Repeated plans do not confer permission to commit twice.
     */
    public static CompletionPlan planCompletion(Preview current, boolean sameTargetVersion, boolean sameToolVersion,
        boolean accumulatedProgressComplete, boolean creative) {
        if (current == null) throw new IllegalArgumentException("A current preview is required");
        CompletionStatus status = CompletionStatus.READY;
        if (!sameTargetVersion || !sameToolVersion) status = CompletionStatus.STALE_STATE;
        else if (!current.isAllowed()) status = CompletionStatus.DENIED;
        else if (!accumulatedProgressComplete) status = CompletionStatus.INCOMPLETE;
        int damage = 0;
        if (status == CompletionStatus.READY && !creative
            && !current.target.portable
            && current.target.hardness > 0.0f
            && current.tool != null
            && current.tool.damageable
            && current.tool.getStrength(current.target) > 1.0f) {
            float rate = current.tool.blockDecayRate;
            float byHardness = finiteResult(current.target.hardness * 100.0f * rate);
            float minimum = finiteResult(100.0f * rate / 20.0f);
            if (byHardness >= Integer.MAX_VALUE || minimum >= Integer.MAX_VALUE) {
                throw new ArithmeticException("Harvest damage exceeds the supported signed int domain");
            }
            damage = Math.max(Math.max((int) byHardness, (int) minimum), 1);
        }
        return new CompletionPlan(status, damage);
    }

    public static final class Preview {

        private final Target target;
        private final Tool tool;
        private final Admission admission;
        private final float strength;
        private final float progress;

        private Preview(Target target, Tool tool, Admission admission, float strength, float progress) {
            this.target = target;
            this.tool = tool;
            this.admission = admission;
            this.strength = strength;
            this.progress = progress;
        }

        public Admission getAdmission() {
            return admission;
        }

        public boolean isAllowed() {
            return admission == Admission.OPEN;
        }

        public float getStrength() {
            return strength;
        }

        public float getCalculatedProgress() {
            return progress;
        }
    }

    public static final class UpdatePlan {

        private final float progress;
        private final float hunger;

        private UpdatePlan(float progress, float hunger) {
            this.progress = progress;
            this.hunger = hunger;
        }

        public float getProgress() {
            return progress;
        }

        public float getHunger() {
            return hunger;
        }
    }

    public static final class CompletionPlan {

        private final CompletionStatus status;
        private final int requestedItemDamage;

        private CompletionPlan(CompletionStatus status, int requestedItemDamage) {
            this.status = status;
            this.requestedItemDamage = requestedItemDamage;
        }

        public CompletionStatus getStatus() {
            return status;
        }

        public int getRequestedItemDamage() {
            return requestedItemDamage;
        }

        public float getHunger() {
            return 0.0f;
        }
    }

    private static void required(Target target, Modifiers modifiers) {
        if (target == null || modifiers == null)
            throw new IllegalArgumentException("Target and modifiers are required");
    }

    private static float finiteResult(float value) {
        if (!Float.isFinite(value))
            throw new ArithmeticException("Harvest calculation exceeds the finite float domain");
        return value;
    }

    private static String identifier(String value) {
        if (value == null || value.trim()
            .isEmpty() || !value.equals(value.trim())) {
            throw new IllegalArgumentException("An explicit nonblank content identifier is required");
        }
        return value;
    }

    private static Set<String> identifiers(Set<String> values) {
        if (values == null) throw new IllegalArgumentException("Effective content sets must be explicit");
        Set<String> copy = new HashSet<>();
        for (String value : values) copy.add(identifier(value));
        return Collections.unmodifiableSet(copy);
    }
}
