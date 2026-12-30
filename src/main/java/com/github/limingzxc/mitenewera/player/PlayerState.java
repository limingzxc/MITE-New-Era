package com.github.limingzxc.mitenewera.player;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraftforge.common.IExtendedEntityProperties;

import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules;
import com.github.limingzxc.mitenewera.player.progression.DeathExperience;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/** One attached owner for player state introduced by the lifecycle foundation. */
public final class PlayerState implements IExtendedEntityProperties {

    public static final String PROPERTY_KEY = "mitenewera.player_state";
    public static final String NBT_KEY = "mitenewera.player_state";
    public static final String MOVEMENT_BRIDGE_KEY = "movementFoodBridge";
    public static final int CURRENT_SCHEMA_VERSION = 2;
    public static final int INITIAL_CAPACITY = 6;
    public static final int NUTRIENT_CAPACITY = LongTermNutritionRules.NUTRIENT_CAPACITY;

    private static final String DEATH_KEY = "mitenewera.death_experience";

    private Entity owner;
    // Local entity lifetime only. A save, clone or provisional sprint gate cannot confirm a network snapshot.
    private boolean clientSnapshotReceived;
    private DeathExperience death;
    // Only a server snapshot can opt the local client into the food bridge. Never persisted or cloned.
    private boolean serverFoodEnergy;
    private long lastFoodHint = Long.MIN_VALUE;

    public boolean allowFoodHint(long tick) {
        if (lastFoodHint != Long.MIN_VALUE && tick >= lastFoodHint && tick - lastFoodHint < 40) return false;
        lastFoodHint = tick;
        return true;
    }

    private int rawXp;
    private int satiation = INITIAL_CAPACITY;
    private int nutrition = INITIAL_CAPACITY;
    private float hunger;
    private float nutritionOnlyHunger;
    private float healProgress;
    private float starveProgress;
    private int protein = NUTRIENT_CAPACITY;
    private int essentialFat = NUTRIENT_CAPACITY;
    private int phytonutrients = NUTRIENT_CAPACITY;
    private int insulinResistance;
    private int resistanceTier;
    private long lastSkillLearningDay;
    private final Set<String> skillIds = new LinkedHashSet<String>();
    private RuntimeException rejectedPersistentLoad;

    public enum CloneKind {
        DIMENSION_CHANGE,
        DEATH
    }

    @Override
    public void init(Entity entity, World world) {
        owner = entity;
    }

    @Override
    public void saveNBTData(NBTTagCompound compound) {
        compound.setTag(NBT_KEY, toNBT());
        // This old-entity record never belongs in a live client snapshot or a new clone.
        if (death == null) {
            compound.removeTag(DEATH_KEY);
        } else {
            NBTTagCompound record = new NBTTagCompound();
            record.setString("owner", death.owner());
            record.setInteger("xp", death.deathXp());
            record.setBoolean("settled", death.settled());
            compound.setTag(DEATH_KEY, record);
        }
    }

    @Override
    public void loadNBTData(NBTTagCompound compound) {
        requirePersistenceSafe();
        try {
            DeathExperience loadedDeath = null;
            if (compound.hasKey(DEATH_KEY)) {
                requireTag(compound, DEATH_KEY, 10);
                NBTTagCompound record = compound.getCompoundTag(DEATH_KEY);
                requireTag(record, "owner", 8);
                requireTag(record, "xp", 3);
                requireTag(record, "settled", 1);
                if (record.getInteger("xp") < ProgressionRules.MIN_RAW_XP || (record.getByte("settled") & ~1) != 0) {
                    throw new IllegalArgumentException("Invalid player death experience");
                }
                loadedDeath = new DeathExperience(
                    record.getString("owner"),
                    record.getInteger("xp"),
                    record.getBoolean("settled"));
            } else if (!compound.hasKey(NBT_KEY)) return;
            requireTag(compound, NBT_KEY, 10);
            readFromNBT(compound.getCompoundTag(NBT_KEY));
            death = loadedDeath;
        } catch (RuntimeException failure) {
            rejectedPersistentLoad = failure;
            throw failure;
        }
    }

    /** Validate before Entity mutates any host fields or Forge can swallow an IEEP exception. */
    public void preflightEntityLoad(NBTTagCompound compound) {
        requirePersistenceSafe();
        try {
            createNewPlayer().loadNBTData(compound);
        } catch (RuntimeException failure) {
            rejectedPersistentLoad = failure;
            requirePersistenceSafe();
        }
    }

    /** A failed persistent load quarantines this owner for its lifetime; recover using a new entity. */
    public void requirePersistenceSafe() {
        if (rejectedPersistentLoad != null) {
            throw new IllegalStateException(
                "MNE rejected corrupt player state; this entity cannot load, project, clone or save state",
                rejectedPersistentLoad);
        }
    }

    /** Clone failure must quarantine the destination too, even when its caller catches the exception. */
    public void preflightCloneSource(PlayerState source) {
        if (source == null) throw new IllegalArgumentException("Clone source is required");
        requirePersistenceSafe();
        try {
            source.requirePersistenceSafe();
        } catch (RuntimeException failure) {
            rejectedPersistentLoad = failure;
            requirePersistenceSafe();
        }
    }

    public Entity getOwner() {
        return owner;
    }

    public int getRawXp() {
        requirePersistenceSafe();
        return rawXp;
    }

    public void recordDeath(String username) {
        requirePersistenceSafe();
        if (death == null) death = new DeathExperience(username, rawXp);
    }

    public DeathExperience getDeath() {
        requirePersistenceSafe();
        return death;
    }

    /** Computes before committing; rejected XP changes cannot partly alter food or experience. */
    public ProgressionRules.ExperienceChange changeExperience(int delta, boolean creative, float health) {
        requirePersistenceSafe();
        ProgressionRules.ExperienceChange change = ProgressionRules
            .changeExperience(rawXp, delta, creative, health, satiation, nutrition);
        rawXp = change.getRawXp();
        satiation = change.getSatiation();
        nutrition = change.getNutrition();
        return change;
    }

    public int getSatiation() {
        return satiation;
    }

    public int getNutrition() {
        return nutrition;
    }

    public boolean usesServerFoodEnergy() {
        return serverFoodEnergy;
    }

    public void applySnapshot(NBTTagCompound snapshot) {
        applyClientSnapshot(snapshot);
    }

    /** Uses the distinct S+N energy predicate, not the satiation-only hungry predicate. */
    public boolean hasFoodEnergy() {
        requirePersistenceSafe();
        return FoodMetabolismRules.hasFoodEnergy(satiation, nutrition);
    }

    public float getHunger() {
        return hunger;
    }

    public float getNutritionOnlyHunger() {
        return nutritionOnlyHunger;
    }

    public float getHealProgress() {
        return healProgress;
    }

    public float getStarveProgress() {
        return starveProgress;
    }

    public int getProtein() {
        return protein;
    }

    public int getEssentialFat() {
        return essentialFat;
    }

    public int getPhytonutrients() {
        return phytonutrients;
    }

    public int getInsulinResistance() {
        return insulinResistance;
    }

    public int getResistanceTier() {
        return resistanceTier;
    }

    /** Immutable projection of this owner, including the persisted hysteresis tier. */
    public LongTermNutritionRules.State getLongTermNutritionState() {
        requirePersistenceSafe();
        return nutritionState(protein, essentialFat, phytonutrients, insulinResistance, resistanceTier);
    }

    /** Explicit FoodStats phase; no tick subscriber calls this until the full metabolism path is integrated. */
    public LongTermNutritionRules.Update advanceNutritionUpdate(boolean creative) {
        LongTermNutritionRules.Update result = LongTermNutritionRules
            .advanceUpdate(getLongTermNutritionState(), creative);
        commitNutrition(result.getState());
        return result;
    }

    /** Called once by a future successful intake commit; effect requests are returned, never silently applied. */
    public LongTermNutritionRules.IntakeResult applyNutritionIntake(LongTermNutritionRules.Intake intake) {
        LongTermNutritionRules.IntakeResult result = LongTermNutritionRules
            .applyIntake(getLongTermNutritionState(), intake);
        commitNutrition(result.getState());
        return result;
    }

    public long getLastSkillLearningDay() {
        return lastSkillLearningDay;
    }

    public Set<String> getSkillIds() {
        return Collections.unmodifiableSet(skillIds);
    }

    /** Level-zero new-player defaults; leaves vanilla state untouched. */
    public static PlayerState createNewPlayer() {
        return new PlayerState();
    }

    public NBTTagCompound toNBT() {
        requirePersistenceSafe();
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("schemaVersion", CURRENT_SCHEMA_VERSION);
        tag.setInteger("rawXp", rawXp);
        tag.setInteger("satiation", satiation);
        tag.setInteger("nutrition", nutrition);
        tag.setFloat("hunger", hunger);
        tag.setFloat("nutritionOnlyHunger", nutritionOnlyHunger);
        tag.setFloat("healProgress", healProgress);
        tag.setFloat("starveProgress", starveProgress);
        tag.setInteger("protein", protein);
        tag.setInteger("essentialFat", essentialFat);
        tag.setInteger("phytonutrients", phytonutrients);
        tag.setInteger("insulinResistance", insulinResistance);
        tag.setInteger("resistanceTier", resistanceTier);
        tag.setLong("lastSkillLearningDay", lastSkillLearningDay);
        NBTTagList skills = new NBTTagList();
        for (String skillId : skillIds) {
            NBTTagCompound skill = new NBTTagCompound();
            skill.setString("id", skillId);
            skills.appendTag(skill);
        }
        tag.setTag("skillIds", skills);
        return tag;
    }

    public boolean hasClientSnapshot() {
        return clientSnapshotReceived;
    }

    public void applyClientSnapshot(NBTTagCompound tag) {
        readFromNBT(tag);
        serverFoodEnergy = tag.getBoolean(MOVEMENT_BRIDGE_KEY);
        clientSnapshotReceived = true;
    }

    public void readFromNBT(NBTTagCompound tag) {
        requirePersistenceSafe();
        if (tag == null) throw new IllegalArgumentException("Player state is missing");
        int schemaVersion = tag.getInteger("schemaVersion");
        if (schemaVersion != 1 && schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported player-state schema version: " + schemaVersion);
        }
        // Validate the entire envelope before writing any live state. Missing or
        // wrongly typed fields must not silently reset existing progress to zero.
        requireTag(tag, "schemaVersion", 3);
        // Schema 1 never owned XP. Its explicit migration starts at zero and
        // deliberately does not infer MITE XP from vanilla's unrelated fields.
        int loadedRawXp = 0;
        if (schemaVersion >= 2) {
            requireTag(tag, "rawXp", 3);
            loadedRawXp = tag.getInteger("rawXp");
            if (loadedRawXp < ProgressionRules.MIN_RAW_XP) {
                throw new IllegalArgumentException("Player-state raw XP is below the supported minimum");
            }
        }
        for (String key : new String[] { "satiation", "nutrition", "protein", "essentialFat", "phytonutrients",
            "insulinResistance", "resistanceTier" }) {
            requireTag(tag, key, 3);
        }
        for (String key : new String[] { "hunger", "nutritionOnlyHunger", "healProgress", "starveProgress" }) {
            requireTag(tag, key, 5);
            if (!Float.isFinite(tag.getFloat(key))) {
                throw new IllegalArgumentException("Non-finite player-state field: " + key);
            }
        }
        requireTag(tag, "lastSkillLearningDay", 4);
        requireTag(tag, "skillIds", 9);
        NBTTagList skills = tag.getTagList("skillIds", 10);
        if (((NBTTagList) tag.getTag("skillIds")).tagCount() != skills.tagCount()) {
            throw new IllegalArgumentException("Invalid player-state skill list");
        }
        Set<String> loadedSkills = new LinkedHashSet<String>();
        for (int index = 0; index < skills.tagCount(); index++) {
            NBTTagCompound skill = skills.getCompoundTagAt(index);
            requireTag(skill, "id", 8);
            String skillId = skill.getString("id");
            if (skillId.isEmpty()) throw new IllegalArgumentException("Empty player-state skill id");
            loadedSkills.add(skillId);
        }
        // Validate range and historical tier together before changing even unrelated XP or food fields.
        LongTermNutritionRules.State loadedNutrition = nutritionState(
            tag.getInteger("protein"),
            tag.getInteger("essentialFat"),
            tag.getInteger("phytonutrients"),
            tag.getInteger("insulinResistance"),
            tag.getInteger("resistanceTier"));
        rawXp = loadedRawXp;
        satiation = tag.getInteger("satiation");
        nutrition = tag.getInteger("nutrition");
        hunger = tag.getFloat("hunger");
        nutritionOnlyHunger = tag.getFloat("nutritionOnlyHunger");
        healProgress = tag.getFloat("healProgress");
        starveProgress = tag.getFloat("starveProgress");
        commitNutrition(loadedNutrition);
        lastSkillLearningDay = tag.getLong("lastSkillLearningDay");
        skillIds.clear();
        skillIds.addAll(loadedSkills);
    }

    private static void requireTag(NBTTagCompound tag, String key, int type) {
        if (!tag.hasKey(key, type)) throw new IllegalArgumentException("Missing or invalid player-state field: " + key);
    }

    /** Dimension changes preserve everything. Death copies only contract fields. */
    public void copyForClone(PlayerState source, CloneKind kind) {
        copyForClone(source, kind, false);
    }

    public void copyForClone(PlayerState source, CloneKind kind, boolean keepInventory) {
        if (source == null || kind == null) throw new IllegalArgumentException("Clone source and kind are required");
        preflightCloneSource(source);
        death = null;
        if (kind == CloneKind.DIMENSION_CHANGE) {
            readFromNBT(source.toNBT());
            return;
        }
        // A direct Forge clone or an older save may have no committed death record.
        rawXp = ProgressionRules
            .respawnExperience(source.death == null ? source.rawXp : source.death.deathXp(), keepInventory);
        satiation = INITIAL_CAPACITY;
        nutrition = INITIAL_CAPACITY;
        hunger = 0;
        nutritionOnlyHunger = 0;
        healProgress = 0;
        starveProgress = 0;
        protein = source.protein;
        essentialFat = source.essentialFat;
        phytonutrients = source.phytonutrients;
        insulinResistance = source.insulinResistance;
        resistanceTier = source.resistanceTier;
        lastSkillLearningDay = source.lastSkillLearningDay;
        setSkillIds(source.skillIds);
    }

    public void setFoodState(int satiation, int nutrition, float hunger, float nutritionOnlyHunger, float healProgress,
        float starveProgress) {
        requirePersistenceSafe();
        if (!Float.isFinite(hunger) || !Float.isFinite(nutritionOnlyHunger)
            || !Float.isFinite(healProgress)
            || !Float.isFinite(starveProgress)) {
            throw new IllegalArgumentException("Food progress values must be finite");
        }
        boolean previousFoodEnergy = hasFoodEnergy();
        this.satiation = satiation;
        this.nutrition = nutrition;
        this.hunger = hunger;
        this.nutritionOnlyHunger = nutritionOnlyHunger;
        this.healProgress = healProgress;
        this.starveProgress = starveProgress;
        PlayerStateModule.syncIfFoodEnergyChanged(this, previousFoodEnergy);
    }

    public void setLongTermNutrition(int protein, int essentialFat, int phytonutrients) {
        requirePersistenceSafe();
        commitNutrition(nutritionState(protein, essentialFat, phytonutrients, insulinResistance, resistanceTier));
    }

    public void setInsulinResistance(int value, int tier) {
        requirePersistenceSafe();
        commitNutrition(nutritionState(protein, essentialFat, phytonutrients, value, tier));
    }

    private static LongTermNutritionRules.State nutritionState(int protein, int essentialFat, int phytonutrients,
        int resistance, int tier) {
        LongTermNutritionRules.ResistanceTier[] tiers = LongTermNutritionRules.ResistanceTier.values();
        if (tier < 0 || tier >= tiers.length)
            throw new IllegalArgumentException("Invalid stored resistance tier: " + tier);
        return new LongTermNutritionRules.State(protein, essentialFat, phytonutrients, resistance, tiers[tier]);
    }

    private void commitNutrition(LongTermNutritionRules.State state) {
        protein = state.getProtein();
        essentialFat = state.getEssentialFat();
        phytonutrients = state.getPhytonutrients();
        insulinResistance = state.getInsulinResistance();
        resistanceTier = state.getResistanceTier()
            .ordinal();
    }

    public void setLastSkillLearningDay(long day) {
        requirePersistenceSafe();
        lastSkillLearningDay = day;
    }

    public void setSkillIds(Iterable<String> ids) {
        requirePersistenceSafe();
        // Stage before replacing: callers may pass our own read-only view, and
        // a failed source iterator must not erase already learned skills.
        Set<String> replacement = new LinkedHashSet<String>();
        for (String id : ids) if (id != null && !id.isEmpty()) replacement.add(id);
        skillIds.clear();
        skillIds.addAll(replacement);
    }
}
