package com.github.limingzxc.mitenewera.player.metabolism;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;
import net.minecraft.world.EnumDifficulty;

import com.github.limingzxc.mitenewera.core.LaunchMode;
import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules.HungerStep;
import com.github.limingzxc.mitenewera.player.metabolism.FoodRecoveryRules.RecoveryStep;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.Update;
import com.github.limingzxc.mitenewera.world.weather.BiomeClimate;
import com.github.limingzxc.mitenewera.world.weather.WorldClimate;

/**
 * Server-side adapter for the custom food stores. The mixin owns the vanilla
 * private fields and delegates one complete update here; this class owns no
 * second copy of food state. Explicit false selects the vanilla control path.
 */
public final class FoodStatsBridge {

    public static final String ENABLE_PROPERTY = "mitenewera.enableFoodStatsBridge";

    private FoodStatsBridge() {}

    public static boolean isEnabled() {
        return Boolean.parseBoolean(System.getProperty(ENABLE_PROPERTY, "true"));
    }

    /** Narrow field adapter implemented by the FoodStats mixin. */
    public interface Access {

        int mitenewera$getFoodLevel();

        void mitenewera$setFoodLevel(int value);

        float mitenewera$getSaturationLevel();

        void mitenewera$setSaturationLevel(float value);

        void mitenewera$setFoodTimer(int value);
    }

    /** Login and snapshot application must not advance metabolism or wait for another host food packet. */
    public static void projectVanillaFields(PlayerState state, Access fields) {
        fields.mitenewera$setFoodLevel(Math.max(0, state.getSatiation()));
        fields.mitenewera$setSaturationLevel(Math.max(0.0f, state.getNutrition()));
        fields.mitenewera$setFoodTimer(0);
    }

    /**
     * Performs the full server update in the documented order: nutrient
     * decay, hunger exchange, recovery/starvation, then one compatibility
     * projection. It returns the requests that were applied to the player so a
     * host fixture can assert that each request is emitted once.
     */
    public static TickResult update(EntityPlayer player, Access fields) {
        if (player == null || fields == null)
            throw new IllegalArgumentException("Player and FoodStats access are required");
        if (player.worldObj == null || player.worldObj.isRemote) {
            throw new IllegalArgumentException("FoodStats bridge is server-only");
        }

        PlayerState state = PlayerStateModule.getOrCreate(player);
        boolean creative = player.capabilities != null && player.capabilities.isCreativeMode;
        boolean exempt = creative || (player.capabilities != null && player.capabilities.disableDamage);
        boolean dead = player.isDead || player.getHealth() <= 0.0f;

        if (dead) {
            return new TickResult(
                state.getSatiation(),
                state.getNutrition(),
                0,
                0,
                state.getLongTermNutritionState()
                    .isMalnourished());
        }

        int beforeSatiation = state.getSatiation();
        int beforeNutrition = state.getNutrition();
        boolean beforeEnergy = state.hasFoodEnergy();
        boolean beforeMalnourished = state.getLongTermNutritionState()
            .isMalnourished();
        Update nutrition = state.advanceNutritionUpdate(creative);
        FoodMetabolismRules.Water water = readWaterLevel(player);
        FoodMetabolismRules.Rain rain = readRainExposure(player);
        boolean wet = rain != FoodMetabolismRules.Rain.NONE || water != FoodMetabolismRules.Water.NONE;
        boolean freezing = wet && WorldClimate.findLoaded(player.worldObj, floor(player.posX), floor(player.posZ))
            .filter(BiomeClimate::isFreezing)
            .isPresent();
        // SURV-014: keep heat suppression disabled until the desert river threshold is specified.
        float multiplier = FoodMetabolismRules
            .hungerMultiplier(rain, water, freezing, false, nutrition.isMalnourished());
        HungerStep hunger = FoodMetabolismRules.stepHunger(
            state.getSatiation(),
            state.getNutrition(),
            state.getHunger(),
            state.getNutritionOnlyHunger(),
            multiplier,
            1.0f,
            creative,
            player.capabilities != null && player.capabilities.disableDamage,
            false);

        int difficulty = player.worldObj.difficultySetting == EnumDifficulty.PEACEFUL ? 0
            : player.worldObj.difficultySetting == EnumDifficulty.EASY ? 1
                : player.worldObj.difficultySetting == EnumDifficulty.NORMAL ? 2 : 3;
        boolean naturalRegeneration = player.worldObj.getGameRules()
            .getGameRuleBooleanValue("naturalRegeneration");
        // R196 scales this phase by its Regeneration enchantment, not the vanilla potion effect.
        // The enchantment fact is not yet exposed by a verified host adapter, so do not substitute the potion.
        int regenerationEnchantmentLevel = 0;
        RecoveryStep recovery = FoodRecoveryRules.step(
            new FoodRecoveryRules.State(
                hunger.getNutrition(),
                hunger.getHunger(),
                hunger.getNutritionOnlyHunger(),
                state.getHealProgress(),
                state.getStarveProgress(),
                player.getHealth(),
                player.getMaxHealth()),
            new FoodRecoveryRules.Context(
                player.isPlayerSleeping(),
                false,
                nutrition.isMalnourished(),
                naturalRegeneration,
                regenerationEnchantmentLevel,
                difficulty,
                1.0f,
                exempt,
                false));

        state.setFoodState(
            hunger.getSatiation(),
            hunger.getNutrition(),
            recovery.getHunger(),
            recovery.getNutritionOnlyHunger(),
            recovery.getHealProgress(),
            recovery.getStarveProgress());
        projectVanillaFields(state, fields);

        // The immediate empty/available transition already publishes its own snapshot.
        if (LaunchMode.survival() && beforeEnergy == state.hasFoodEnergy()
            && player instanceof EntityPlayerMP
            && ((EntityPlayerMP) player).playerNetServerHandler != null
            && (beforeSatiation != state.getSatiation() || beforeNutrition != state.getNutrition()
                || beforeMalnourished != nutrition.isMalnourished()))
            PlayerStateNetwork.sendTo((EntityPlayerMP) player, state);

        if (recovery.getHealingRequest() > 0) {
            player.heal((float) recovery.getHealingRequest());
        }
        if (recovery.getStarvationDamageRequest() > 0) {
            player.attackEntityFrom(DamageSource.starve, (float) recovery.getStarvationDamageRequest());
        }
        return new TickResult(
            state.getSatiation(),
            state.getNutrition(),
            recovery.getHealingRequest(),
            recovery.getStarvationDamageRequest(),
            nutrition.isMalnourished());
    }

    private static int floor(double coordinate) {
        int integer = (int) coordinate;
        return coordinate < integer ? integer - 1 : integer;
    }

    /** Match the host's exposed-rain test without treating immersion as rain. */
    static FoodMetabolismRules.Rain readRainExposure(EntityPlayer player) {
        if (player == null || player.worldObj == null) throw new IllegalArgumentException("Player world is required");
        int x = floor(player.posX);
        int z = floor(player.posZ);
        boolean exposed = player.worldObj.canLightningStrikeAt(x, floor(player.posY), z)
            || player.worldObj.canLightningStrikeAt(x, floor(player.posY + player.height), z);
        if (!exposed) return FoodMetabolismRules.Rain.NONE;
        return player.worldObj.isThundering() ? FoodMetabolismRules.Rain.THUNDER : FoodMetabolismRules.Rain.ORDINARY;
    }

    static FoodMetabolismRules.Water readWaterLevel(EntityPlayer player) {
        if (player == null || player.worldObj == null) throw new IllegalArgumentException("Player world is required");
        int footY = floor(player.boundingBox.minY);
        int blockX = floor(player.posX);
        int blockZ = floor(player.posZ);
        boolean waterAtFeet = player.worldObj.getBlock(blockX, footY, blockZ)
            .getMaterial() == Material.water;
        boolean waterAboveFeet = player.worldObj.getBlock(blockX, footY + 1, blockZ)
            .getMaterial() == Material.water;
        if (waterAboveFeet) return FoodMetabolismRules.Water.ABOVE_FEET;
        return waterAtFeet ? FoodMetabolismRules.Water.FEET : FoodMetabolismRules.Water.NONE;
    }

    public static final class TickResult {

        private final int satiation;
        private final int nutrition;
        private final int healing;
        private final int starvationDamage;
        private final boolean malnourished;

        private TickResult(int satiation, int nutrition, int healing, int starvationDamage, boolean malnourished) {
            this.satiation = satiation;
            this.nutrition = nutrition;
            this.healing = healing;
            this.starvationDamage = starvationDamage;
            this.malnourished = malnourished;
        }

        public int getSatiation() {
            return satiation;
        }

        public int getNutrition() {
            return nutrition;
        }

        public int getHealingRequest() {
            return healing;
        }

        public int getStarvationDamageRequest() {
            return starvationDamage;
        }

        public boolean isMalnourished() {
            return malnourished;
        }
    }
}
