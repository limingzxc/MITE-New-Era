package com.github.limingzxc.mitenewera.core;

import javax.annotation.Nonnull;

import com.gtnewhorizon.gtnhmixins.builders.IMixins;
import com.gtnewhorizon.gtnhmixins.builders.MixinBuilder;

/**
 * Central A01 patch inventory. Each entry has an explicit phase and side so a
 * client-only target is never loaded by the dedicated server class loader.
 */
public enum Mixins implements IMixins {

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

    G03_COW_HIDE(new MixinBuilder("G03-COW-HIDE ordinary cow leather").addCommonMixins("entity.MixinEntityCow_Hide")
        .setPhase(Phase.EARLY)),

    B01_PROGRESSION_BRIDGE(new MixinBuilder("B01 opt-in progression bridge")
        .addCommonMixins(
            "player.MixinEntityPlayer_ProgressionBridge",
            "player.MixinEntityLivingBase_ProgressionCapacity")
        .setPhase(Phase.EARLY)),

    A03_PLAYER_STATE_CLONE(new MixinBuilder("A03 independent player state through real Forge cloning")
        .addCommonMixins("player.MixinEntityPlayer_StateClone", "player.EntityExtendedPropertiesAccess")
        .setPhase(Phase.EARLY)),

    A03_PLAYER_STATE_NBT_GUARD(new MixinBuilder("A03 reject corrupt owned player state before host loading or saving")
        .addCommonMixins("player.MixinEntity_PlayerStatePersistenceGuard")
        .setPhase(Phase.EARLY)),

    /** B07 opt-in FoodStats bridge; the runtime property keeps vanilla worlds unchanged until review. */
    B07_FOOD_STATS_METABOLISM(new MixinBuilder("B07 opt-in server FoodStats metabolism bridge")
        .addCommonMixins("player.MixinFoodStats_Metabolism")
        .setPhase(Phase.EARLY)),

    B04_ORDINARY_FOOD_USE(new MixinBuilder("B04-09 opt-in apple and bread use")
        .addCommonMixins(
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
