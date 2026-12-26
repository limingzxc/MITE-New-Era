package com.github.limingzxc.mitenewera.harvest;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RegistryNamespaced;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.ActionCostRules;
import com.github.limingzxc.mitenewera.player.metabolism.FoodMetabolismRules;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/**
 * Forge bridge for the read-only harvest rules. Server sessions derive block facts
 * from the live server world and commits costs through the shared hunger path.
 * Actual block removal, drops and unified item damage remain owned by the
 * ItemInWorldManager integration.
 */
public final class HarvestHostAdapter {

    private HarvestHostAdapter() {}

    /** Project mapping for timber. Forge 1.7.10 permits bare hands on wood by default. */
    static boolean requiresAxe(Block block) {
        return block == Blocks.log || block == Blocks.log2 || block == Blocks.planks;
    }

    static boolean requiresTool(Block block) {
        return requiresAxe(block) || !block.getMaterial()
            .isToolNotRequired();
    }

    /**
     * BreakSpeed already includes efficiency, potions, water and ground. For an admitted tool or a hand-diggable
     * block, ForgeHooks.blockStrength will divide by hardness and 30 once after the event.
     */
    public static float forgeBreakSpeed(float hardness, float modifiedStrength, int rawXp) {
        int level = ProgressionRules.levelForRawXp(rawXp, false);
        float strength = modifiedStrength * (1f + .02f * level);
        if (!(hardness > 0) || !Float.isFinite(hardness) || !Float.isFinite(strength)) return 0f;
        return HarvestRules.calculateProgress(hardness, strength) * hardness * 30f;
    }

    /** Resolver maps an observed registered block/meta pair to the documented project rule facts. */
    public interface TargetResolver {

        HarvestRules.Target resolve(BlockFacts facts);
    }

    /** Tool stats must be resolved from the current held stack, never supplied as admission facts. */
    public interface ToolResolver {

        HarvestRules.Tool resolve(ItemStack liveStack, HarvestRules.Target target);
    }

    /** The only legal resolver input. Its block, metadata and physical facts are captured from the live world. */
    public static final class BlockFacts {

        private final String blockId;
        private final int metadata;
        private final float hardness;
        private final boolean air;
        private final boolean requiresTool;
        private final boolean web;
        private final String harvestTool;
        private final int blockHarvestLevel;

        private BlockFacts(String blockId, int metadata, float hardness, boolean air, boolean requiresTool, boolean web,
            String harvestTool, int blockHarvestLevel) {
            this.blockId = blockId;
            this.metadata = metadata;
            this.hardness = hardness;
            this.air = air;
            this.requiresTool = requiresTool;
            this.web = web;
            this.harvestTool = harvestTool;
            this.blockHarvestLevel = blockHarvestLevel;
        }

        public String getBlockId() {
            return blockId;
        }

        public int getMetadata() {
            return metadata;
        }

        public float getHardness() {
            return hardness;
        }

        public boolean isAir() {
            return air;
        }

        public boolean isRequiresTool() {
            return requiresTool;
        }

        public boolean isWeb() {
            return web;
        }

        public String getHarvestTool() {
            return harvestTool;
        }

        public int getBlockHarvestLevel() {
            return blockHarvestLevel;
        }
    }

    public static final class BlockVersion {

        private final int blockId;
        private final int metadata;

        BlockVersion(int blockId, int metadata) {
            this.blockId = blockId;
            this.metadata = metadata;
        }

        public int getBlockId() {
            return blockId;
        }

        public int getMetadata() {
            return metadata;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof BlockVersion)) return false;
            BlockVersion that = (BlockVersion) other;
            return blockId == that.blockId && metadata == that.metadata;
        }

        @Override
        public int hashCode() {
            return 31 * blockId + metadata;
        }
    }

    /** One server-world session, tied to the opening player, coordinates and held-stack snapshot. */
    public static final class Session {

        private final WorldServer world;
        private final EntityPlayerMP player;
        private final int x;
        private final int y;
        private final int z;
        private final TargetResolver targetResolver;
        private final ToolResolver toolResolver;
        private final BlockVersion initialVersion;
        private final HarvestRules.Target initialTarget;
        private final ItemStack initialStack;
        private boolean hasCommittedUpdate;
        private long lastCommittedWorldTick;
        private boolean completionCommitted;

        private Session(WorldServer world, EntityPlayerMP player, int x, int y, int z, TargetResolver targetResolver,
            ToolResolver toolResolver, BlockVersion initialVersion, HarvestRules.Target initialTarget,
            ItemStack initialStack) {
            this.world = world;
            this.player = player;
            this.x = x;
            this.y = y;
            this.z = z;
            this.targetResolver = targetResolver;
            this.toolResolver = toolResolver;
            this.initialVersion = initialVersion;
            this.initialTarget = initialTarget;
            this.initialStack = initialStack;
        }

        public synchronized HarvestRules.Preview preview() {
            requireLiveSession();
            ResolvedState current = resolveCurrent();
            return HarvestRules.previewSurvival(current.target, current.tool, current.modifiers);
        }

        /**
         * Applies one qualifying cost once for this session. The caller must provide
         * only the ItemInWorldManager damage-progress branch facts and Endurance level.
         */
        public synchronized HarvestRules.UpdatePlan update(boolean validDamagePath, boolean repeatedProgress,
            boolean oneHitValid, int highestEnduranceLevel, float globalHungerRate) {
            requireLiveSession();
            ResolvedState current = resolveCurrent();
            boolean sameTarget = initialVersion.equals(current.version) && initialTarget.equals(current.target);
            boolean sameTool = sameStack(initialStack, player.getHeldItem());
            PlayerState state = authoritativeState();
            boolean creative = player.capabilities != null && player.capabilities.isCreativeMode;
            HarvestRules.Preview currentPreview = HarvestRules
                .previewSurvival(current.target, current.tool, current.modifiers);
            long worldTick = world.getTotalWorldTime();
            if (completionCommitted || (hasCommittedUpdate && lastCommittedWorldTick == worldTick)) {
                return HarvestRules.noProgressUpdate();
            }
            HarvestRules.UpdatePlan plan = HarvestRules.planSurvivalUpdate(
                currentPreview,
                sameTarget,
                sameTool,
                validDamagePath,
                repeatedProgress,
                oneHitValid,
                highestEnduranceLevel,
                creative);
            boolean qualifyingCost = sameTarget && sameTool
                && currentPreview.isAllowed()
                && validDamagePath
                && (repeatedProgress || oneHitValid);
            if (qualifyingCost) {
                float requestedCost = ActionCostRules.validMiningUpdateCost(
                    true,
                    true,
                    true,
                    repeatedProgress,
                    oneHitValid,
                    false,
                    highestEnduranceLevel);
                boolean exempt = creative || (player.capabilities != null && player.capabilities.disableDamage);
                float resultingHunger = ActionCostRules
                    .applyHungerCost(state.getHunger(), requestedCost, globalHungerRate, exempt);
                state.setFoodState(
                    state.getSatiation(),
                    state.getNutrition(),
                    resultingHunger,
                    state.getNutritionOnlyHunger(),
                    state.getHealProgress(),
                    state.getStarveProgress());
                hasCommittedUpdate = true;
                lastCommittedWorldTick = worldTick;
            }
            return plan;
        }

        /** Completion emits at most one request; block/tool identity and current player state are re-resolved. */
        public synchronized HarvestRules.CompletionPlan complete(boolean accumulatedProgressComplete) {
            requireLiveSession();
            if (completionCommitted) return HarvestRules.alreadyCommittedCompletion();
            ResolvedState current = resolveCurrent();
            boolean sameTarget = initialVersion.equals(current.version) && initialTarget.equals(current.target);
            boolean sameTool = sameStack(initialStack, player.getHeldItem());
            boolean creative = player.capabilities != null && player.capabilities.isCreativeMode;
            HarvestRules.CompletionPlan plan = HarvestRules.planCompletion(
                HarvestRules.previewSurvival(current.target, current.tool, current.modifiers),
                sameTarget,
                sameTool,
                accumulatedProgressComplete,
                creative);
            if (plan.getStatus() == HarvestRules.CompletionStatus.READY) completionCommitted = true;
            return plan;
        }

        public synchronized boolean isUpdateCommitted() {
            return hasCommittedUpdate;
        }

        public synchronized long getLastCommittedWorldTick() {
            return lastCommittedWorldTick;
        }

        public synchronized boolean isCompletionCommitted() {
            return completionCommitted;
        }

        private ResolvedState resolveCurrent() {
            if (!world.blockExists(x, y, z)) throw new IllegalStateException("Mining target is no longer loaded");
            Block block = world.getBlock(x, y, z);
            int metadata = world.getBlockMetadata(x, y, z);
            float hardness = block.getBlockHardness(world, x, y, z);
            String registryName = ((RegistryNamespaced) Block.blockRegistry).getNameForObject(block);
            if (registryName == null) throw new IllegalStateException("Live block is not registered");
            String blockName = "block:" + registryName;
            BlockFacts facts = new BlockFacts(
                blockName,
                metadata,
                hardness,
                world.isAirBlock(x, y, z),
                requiresTool(block),
                blockName.equals("block:minecraft:web"),
                block.getHarvestTool(metadata),
                block.getHarvestLevel(metadata));
            HarvestRules.Target target = targetResolver.resolve(facts);
            validateResolvedTarget(facts, target);
            ItemStack stack = player.getHeldItem();
            HarvestRules.Tool tool = toolResolver.resolve(stack == null ? null : stack.copy(), target);
            if (stack == null && tool != null) {
                throw new IllegalArgumentException("A missing held stack cannot resolve to a mining tool");
            }
            return new ResolvedState(version(block, metadata), target, tool, liveModifiers());
        }

        private HarvestRules.Modifiers liveModifiers() {
            int haste = potionAmplifier(Potion.digSpeed);
            int fatigue = potionAmplifier(Potion.digSlowdown);
            PlayerState state = authoritativeState();
            boolean creative = player.capabilities != null && player.capabilities.isCreativeMode;
            int level = ProgressionRules.levelForRawXp(state.getRawXp(), creative);
            return new HarvestRules.Modifiers(
                EnchantmentHelper.getEfficiencyModifier(player),
                haste,
                fatigue,
                player.isInsideOfMaterial(Material.water),
                EnchantmentHelper.getAquaAffinityModifier(player),
                player.onGround,
                FoodMetabolismRules.hasFoodEnergy(state.getSatiation(), state.getNutrition()),
                level);
        }

        private int potionAmplifier(Potion potion) {
            if (!player.isPotionActive(potion)) return -1;
            PotionEffect effect = player.getActivePotionEffect(potion);
            return effect == null ? -1 : effect.getAmplifier();
        }

        private PlayerState authoritativeState() {
            PlayerState state = PlayerStateModule.get(player);
            if (state == null || state.getOwner() != player) {
                throw new IllegalStateException("The player has no state owned by this live entity");
            }
            return state;
        }

        private void requireLiveSession() {
            if (world.isRemote || !world.blockExists(x, y, z)
                || player.worldObj != world
                || player.getServerForPlayer() != world
                || !player.isEntityAlive()
                || player.isDead
                || world.func_73046_m() != player.mcServer
                || MinecraftServer.getServer() != player.mcServer) {
                throw new IllegalStateException("The mining session is detached from its live server player/world");
            }
            authoritativeState();
        }
    }

    public static Session open(World world, EntityPlayer player, int x, int y, int z, TargetResolver targetResolver,
        ToolResolver toolResolver) {
        if (!(world instanceof WorldServer) || !(player instanceof EntityPlayerMP)
            || targetResolver == null
            || toolResolver == null) {
            throw new IllegalArgumentException(
                "A server world, server player and both explicit resolvers are required");
        }
        WorldServer serverWorld = (WorldServer) world;
        EntityPlayerMP serverPlayer = (EntityPlayerMP) player;
        if (serverPlayer.worldObj != serverWorld || serverPlayer.getServerForPlayer() != serverWorld
            || serverWorld.func_73046_m() != serverPlayer.mcServer
            || MinecraftServer.getServer() != serverPlayer.mcServer
            || !serverPlayer.isEntityAlive()) {
            throw new IllegalArgumentException("Player and world must belong to the same live server");
        }
        if (!serverWorld.blockExists(x, y, z)) {
            throw new IllegalArgumentException("The target block must be loaded in the server world");
        }
        PlayerState state = PlayerStateModule.get(serverPlayer);
        if (state == null || state.getOwner() != serverPlayer) {
            throw new IllegalStateException("The player has no authoritative state");
        }
        Block block = world.getBlock(x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        float hardness = block.getBlockHardness(world, x, y, z);
        String registryName = ((RegistryNamespaced) Block.blockRegistry).getNameForObject(block);
        if (registryName == null) throw new IllegalStateException("Live block is not registered");
        String blockName = "block:" + registryName;
        BlockFacts facts = new BlockFacts(
            blockName,
            metadata,
            hardness,
            world.isAirBlock(x, y, z),
            requiresTool(block),
            blockName.equals("block:minecraft:web"),
            block.getHarvestTool(metadata),
            block.getHarvestLevel(metadata));
        HarvestRules.Target target = targetResolver.resolve(facts);
        validateResolvedTarget(facts, target);
        ItemStack held = serverPlayer.getHeldItem();
        return new Session(
            serverWorld,
            serverPlayer,
            x,
            y,
            z,
            targetResolver,
            toolResolver,
            version(block, metadata),
            target,
            held == null ? null : held.copy());
    }

    private static BlockVersion version(Block block, int metadata) {
        return new BlockVersion(Block.getIdFromBlock(block), metadata);
    }

    private static boolean sameStack(ItemStack initial, ItemStack current) {
        return ItemStack.areItemStacksEqual(initial, current);
    }

    private static void validateResolvedTarget(BlockFacts facts, HarvestRules.Target target) {
        if (target == null || !facts.blockId.equals(target.getBlockId())
            || facts.metadata != target.getMetadata()
            || Float.floatToIntBits(facts.hardness) != Float.floatToIntBits(target.getHardness())
            || facts.air != target.isAir()
            || facts.requiresTool != target.requiresTool()
            || facts.web != target.isWeb()
            || target.getMinimumHarvestLevel() != (facts.requiresTool ? Math.max(0, facts.blockHarvestLevel) : 0)) {
            throw new IllegalArgumentException("Resolver returned Target facts that do not match the live block/meta");
        }
    }

    private static final class ResolvedState {

        private final BlockVersion version;
        private final HarvestRules.Target target;
        private final HarvestRules.Tool tool;
        private final HarvestRules.Modifiers modifiers;

        private ResolvedState(BlockVersion version, HarvestRules.Target target, HarvestRules.Tool tool,
            HarvestRules.Modifiers modifiers) {
            this.version = version;
            this.target = target;
            this.tool = tool;
            this.modifiers = modifiers;
        }
    }
}
