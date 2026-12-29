package com.github.limingzxc.mitenewera.core;

import javax.annotation.Nonnull;

import com.gtnewhorizon.gtnhmixins.builders.IMixins;
import com.gtnewhorizon.gtnhmixins.builders.MixinBuilder;

/**
 * Central A01 patch inventory. Each entry has an explicit phase and side so a
 * client-only target is never loaded by the dedicated server class loader.
 */
public enum Mixins implements IMixins {

    ORDINARY_WORLD(new MixinBuilder("R196 ordinary survival and early deposits")
        .addCommonMixins(
            "world.MixinGameRules_Ordinary",
            "world.MixinMinecraftServer_Difficulty",
            "world.MixinMapGenVillage_Progress",
            "world.MixinBiomeDecorator_EarlyDeposits")
        .addClientMixins("client.MixinGuiOptions_Difficulty", "client.MixinGuiIngameForge_Health")
        .setPhase(Phase.EARLY)),

    F01_SLEEP(new MixinBuilder("F01 rest and interrupted sleep")
        .addCommonMixins("world.MixinWorldServer_Sleep", "player.MixinPlayer_Rest")
        .setPhase(Phase.EARLY)),

    E02_EARLY_COMBAT(new MixinBuilder("E01-E03 early melee, defense, effects and respawn")
        .addCommonMixins(
            "player.MixinLiving_Combat",
            "player.MixinPlayer_Combat",
            "player.MixinPlayerMP_Grace",
            "entity.MixinMob_BloodMoon",
            "entity.MixinPotion_EarlyEffects")
        .setPhase(Phase.EARLY)),

    F02_WHEAT(new MixinBuilder("F02 field moisture, wheat, hoe and water bowls")
        .addCommonMixins(
            "block.MixinBlockCrops_Wheat",
            "block.MixinBlockFarmland_Moisture",
            "item.MixinItem_BowlWater",
            "item.MixinItemStack_Placement")
        .addClientMixins("client.MixinBlock_FarmIcons")
        .setPhase(Phase.EARLY)),

    C03_EARLY_HARVEST(new MixinBuilder("C03/C06 natural materials and timed mining")
        .addCommonMixins(
            "block.MixinBlock_HarvestSpeed",
            "player.MixinItemInWorldManager_EarlyHarvest",
            "block.MixinFoliage_Forage",
            "block.MixinBlock_EarlyOre",
            "block.MixinBlockOre_CoalAward")
        .setPhase(Phase.EARLY)),

    D03_HEAT_FURNACES(new MixinBuilder("D03/D04 heat checks and hopper rewards")
        .addCommonMixins("inventory.MixinTileEntityHopper_HeatOutput", "inventory.MixinTileEntityFurnace_HeatPolicy")
        .setPhase(Phase.EARLY)),

    D02_TIMED_CRAFTING(new MixinBuilder("D02/D05 early survival crafting")
        .addCommonMixins(
            "inventory.MixinContainer_TimedCrafting",
            "inventory.MixinCraftingManager_EarlyPolicy",
            "inventory.MixinInventoryCrafting_Revision")
        .addClientMixins("client.MixinContainer_CraftProperties", "client.MixinGuiContainer_CraftPreview")
        .setPhase(Phase.EARLY)),

    /** Removable server startup probe used to prove the early loader is active. */
    A01_SERVER_STARTUP_PROBE(new MixinBuilder("A01 removable server startup probe")
        .addServerMixins("server.MixinMinecraftServer_A01StartupProbe")
        .setPhase(Phase.EARLY)),

    /** Removable client startup probe used to prove side filtering is active. */
    A01_CLIENT_STARTUP_PROBE(
        new MixinBuilder("A01 removable client startup probe").addClientMixins("client.MixinMinecraft_A01StartupProbe")
            .setPhase(Phase.EARLY)),

    /**
     * A02 transport sample: only explicitly marked items write an NBT-backed
     * auxiliary short. All other stacks retain the vanilla getItemDamage path.
     */
    A02_MARKED_STACK_TRANSPORT_AUX(new MixinBuilder("A02 marked-stack transport auxiliary sample")
        .addCommonMixins("network.MixinPacketBuffer_MarkedStackTransportAux")
        .setPhase(Phase.EARLY)),

    C01_PROTECTED_ANVIL_INPUTS(new MixinBuilder("C01 protected items reject vanilla anvil operations")
        .addCommonMixins("inventory.MixinContainerRepair_ProtectedItems")
        .setPhase(Phase.EARLY)),

    C02_FURNACE_OUTPUT_PICKUP(new MixinBuilder("C02 native furnace output partial pickup")
        .addCommonMixins("inventory.MixinContainer_FurnaceOutputPickup")
        .setPhase(Phase.EARLY)),

    C01_GRAVEL_ITEM_METADATA(new MixinBuilder("C01 gravel item subtype through pickup and placement")
        .addCommonMixins("item.MixinItem_GravelMetadata", "block.MixinBlock_GravelItemMetadata")
        .setPhase(Phase.EARLY)),

    C04_GRAVEL_HARVEST(new MixinBuilder("C04 layered gravel harvest").addCommonMixins("block.MixinBlock_GravelHarvest")
        .setPhase(Phase.EARLY)),

    G03_COW_HIDE(new MixinBuilder("G03 early hunting")
        .addCommonMixins("entity.MixinEntityCow_Hide", "entity.MixinEntitySheep_Hunt")
        .setPhase(Phase.EARLY)),

    B01_PROGRESSION_BRIDGE(new MixinBuilder("B01 progression bridge")
        .addCommonMixins(
            "entity.MixinEntityXPOrb_Ownership",
            "player.MixinEntityLivingBase_DeathAward",
            "player.MixinEntityPlayer_ProgressionBridge",
            "player.MixinEntityLivingBase_ProgressionCapacity")
        .setPhase(Phase.EARLY)),

    A03_PLAYER_STATE_CLONE(new MixinBuilder("A03 independent player state through real Forge cloning")
        .addCommonMixins("player.MixinEntityPlayer_StateClone", "player.EntityExtendedPropertiesAccess")
        .setPhase(Phase.EARLY)),

    A03_PLAYER_STATE_NBT_GUARD(new MixinBuilder("A03 reject corrupt owned player state before host loading or saving")
        .addCommonMixins("player.MixinEntity_PlayerStatePersistenceGuard")
        .setPhase(Phase.EARLY)),

    B07_FOOD_STATS_METABOLISM(
        new MixinBuilder("B07 server FoodStats metabolism bridge").addCommonMixins("player.MixinFoodStats_Metabolism")
            .setPhase(Phase.EARLY)),

    B04_ORDINARY_FOOD_USE(new MixinBuilder("B04 early food intake")
        .addCommonMixins(
            "item.MixinItem_SeedFood",
            "item.MixinItemSoup_ReturnBowl",
            "item.MixinItemFood_OrdinaryUse",
            "player.MixinEntityPlayer_OrdinaryUse",
            "player.MixinNetHandlerPlayServer_OrdinaryUse")
        .setPhase(Phase.EARLY)),

    B06_GROUND_MOVEMENT(new MixinBuilder("B06-10 accepted server ground movement costs")
        .addCommonMixins("player.MixinNetHandlerPlayServer_GroundMovement", "player.MixinEntityPlayer_GroundMovement")
        .setPhase(Phase.EARLY)),

    B06_EMPTY_FOOD_MOVEMENT(new MixinBuilder("B06-09 empty-food movement slowdown and sprint gate")
        .addCommonMixins("player.MixinEntityPlayer_EmptyFoodMovement", "player.MixinEntityLivingBase_SprintEnergy")
        .addClientMixins("client.MixinEntityPlayerSP_SprintEnergy")
        .setPhase(Phase.EARLY));

    private final MixinBuilder builder;

    Mixins(MixinBuilder builder) {
        this.builder = builder;
    }

    @Nonnull
    @Override
    public MixinBuilder getBuilder() {
        return builder;
    }
}
