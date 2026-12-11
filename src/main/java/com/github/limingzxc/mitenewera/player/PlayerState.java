package com.github.limingzxc.mitenewera.player;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraftforge.common.IExtendedEntityProperties;

/** One attached owner for player state introduced by the lifecycle foundation. */
public final class PlayerState implements IExtendedEntityProperties {

    public static final String PROPERTY_KEY = "mitenewera.player_state";
    public static final String NBT_KEY = "mitenewera.player_state";
    public static final int CURRENT_SCHEMA_VERSION = 1;
    public static final int INITIAL_CAPACITY = 6;
    public static final int NUTRIENT_CAPACITY = 160000;

    private Entity owner;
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
    }

    @Override
    public void loadNBTData(NBTTagCompound compound) {
        if (compound.hasKey(NBT_KEY, 10)) {
            readFromNBT(compound.getCompoundTag(NBT_KEY));
        }
    }

    public Entity getOwner() {
        return owner;
    }

    public int getSatiation() {
        return satiation;
    }

    public int getNutrition() {
        return nutrition;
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
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("schemaVersion", CURRENT_SCHEMA_VERSION);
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

    public void readFromNBT(NBTTagCompound tag) {
        int schemaVersion = tag.getInteger("schemaVersion");
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported player-state schema version: " + schemaVersion);
        }
        satiation = tag.getInteger("satiation");
        nutrition = tag.getInteger("nutrition");
        hunger = tag.getFloat("hunger");
        nutritionOnlyHunger = tag.getFloat("nutritionOnlyHunger");
        healProgress = tag.getFloat("healProgress");
        starveProgress = tag.getFloat("starveProgress");
        protein = tag.getInteger("protein");
        essentialFat = tag.getInteger("essentialFat");
        phytonutrients = tag.getInteger("phytonutrients");
        insulinResistance = tag.getInteger("insulinResistance");
        resistanceTier = tag.getInteger("resistanceTier");
        lastSkillLearningDay = tag.getLong("lastSkillLearningDay");
        skillIds.clear();
        NBTTagList skills = tag.getTagList("skillIds", 10);
        for (int index = 0; index < skills.tagCount(); index++) {
            String skillId = skills.getCompoundTagAt(index)
                .getString("id");
            if (!skillId.isEmpty()) skillIds.add(skillId);
        }
    }

    /** Dimension changes preserve everything. Death copies only contract fields. */
    public void copyForClone(PlayerState source, CloneKind kind) {
        if (kind == CloneKind.DIMENSION_CHANGE) {
            readFromNBT(source.toNBT());
            return;
        }
        protein = source.protein;
        essentialFat = source.essentialFat;
        phytonutrients = source.phytonutrients;
        insulinResistance = source.insulinResistance;
        resistanceTier = source.resistanceTier;
        lastSkillLearningDay = source.lastSkillLearningDay;
        skillIds.clear();
        skillIds.addAll(source.skillIds);
    }

    public void setFoodState(int satiation, int nutrition, float hunger, float nutritionOnlyHunger, float healProgress,
        float starveProgress) {
        this.satiation = satiation;
        this.nutrition = nutrition;
        this.hunger = hunger;
        this.nutritionOnlyHunger = nutritionOnlyHunger;
        this.healProgress = healProgress;
        this.starveProgress = starveProgress;
    }

    public void setLongTermNutrition(int protein, int essentialFat, int phytonutrients) {
        this.protein = protein;
        this.essentialFat = essentialFat;
        this.phytonutrients = phytonutrients;
    }

    public void setInsulinResistance(int value, int tier) {
        insulinResistance = value;
        resistanceTier = tier;
    }

    public void setLastSkillLearningDay(long day) {
        lastSkillLearningDay = day;
    }

    public void setSkillIds(Iterable<String> ids) {
        skillIds.clear();
        for (String id : ids) if (id != null && !id.isEmpty()) skillIds.add(id);
    }
}
