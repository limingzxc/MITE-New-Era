package com.github.limingzxc.mitenewera.item.damage;

import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraftforge.event.entity.player.PlayerDestroyItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.minecraftforge.event.world.BlockEvent;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.item.HighDurabilityDamageNbt;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.Result;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules.SourceFacts;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;

/** Dedicated-server fixture. The mining cell must be empty and is cleaned even on failure. */
public final class CopperWearHostCheck implements HostRuleCheck {

    private static final int X = 8;
    private static final int Y = 248;
    private static final int Z = 8;

    @Override
    public String id() {
        return "C07-02-copper-wear";
    }

    @Override
    public void verify(HostTestContext context) throws InterruptedException {
        require(context.getWorld() instanceof WorldServer && CopperWear.onServerThread(), "Missing server binding");
        WorldServer world = (WorldServer) context.getWorld();
        Item item = GameRegistry.findItem(MiteNewEra.MODID, "copper_pickaxe");
        require(item instanceof CopperPickaxeItem, "Creative copper item must be registered");
        CopperPickaxeItem copper = (CopperPickaxeItem) item;
        ProbePlayer player = new ProbePlayer(world);
        checkUse(world, player, copper);
        checkRejection(player, copper);
        checkEnchantment(player, copper);
        checkEquipment(world, player, copper);
        checkBreakAndPickup(world, player, copper);
        checkVanilla(world, player);
        checkMining(world, copper, false);
    }

    /** Separate stable delivery ID for one-click admission, cancellation, fee and durability. */
    public static final class InstantMiningCheck implements HostRuleCheck {

        @Override
        public String id() {
            return "C03-07-copper-instant-mining";
        }

        @Override
        public void verify(HostTestContext context) {
            require(
                context.getWorld() instanceof WorldServer && CopperWear.onServerThread(),
                "Missing copper instant server binding");
            WorldServer world = (WorldServer) context.getWorld();
            Item item = GameRegistry.findItem(MiteNewEra.MODID, "copper_pickaxe");
            require(item instanceof CopperPickaxeItem, "Creative copper item must be registered");
            checkMining(world, (CopperPickaxeItem) item, true);
        }
    }

    /** C07-03. Exercise the real completion callback even with item entity drops disabled. */
    public static final class OreWearCheck implements HostRuleCheck {

        @Override
        public String id() {
            return "C07-03-ore-wear";
        }

        @Override
        public void verify(HostTestContext context) {
            WorldServer world = (WorldServer) context.getWorld();
            AxisAlignedBB cell = AxisAlignedBB.getBoundingBox(X, Y, Z, X + 1, Y + 1, Z + 1);
            require(
                world.isAirBlock(X, Y, Z) && drops(world).isEmpty()
                    && world.getEntitiesWithinAABB(EntityXPOrb.class, cell)
                        .isEmpty(),
                "Ore wear cell occupied");
            ProbePlayer player = new ProbePlayer(world);
            player.setPosition(X + 2.5, Y, Z + .5);
            player.onGround = true;
            ItemStack pick = new ItemStack(GameRegistry.findItem(MiteNewEra.MODID, CopperPickaxeItem.REGISTRY_NAME));
            player.setCurrentItemOrArmor(0, pick);
            ItemInWorldManager manager = player.theItemInWorldManager;
            PlayerState state = PlayerStateModule.getOrCreate(player);
            state.setFoodState(1, 1, 0, 0, 0, 0);
            String originalDrops = world.getGameRules()
                .getGameRuleStringValue("doTileDrops");
            try {
                world.getGameRules()
                    .setOrCreateGameRule("doTileDrops", "false");
                require(world.setBlock(X, Y, Z, Blocks.coal_ore), "Missing first target");
                manager.onBlockClicked(X, Y, Z, 1);
                require(world.setBlock(X, Y, Z, Blocks.gold_ore), "Missing replacement target");
                require(
                    !manager.tryHarvestBlock(X, Y, Z) && world.getBlock(X, Y, Z) == Blocks.gold_ore
                        && pick.getItemDamage() == 0,
                    "Different ore with identical metadata inherited a dig");
                manager.cancelDestroyingBlock(X, Y, Z);
                world.setBlockToAir(X, Y, Z);
                checkOre(player, Blocks.coal_ore, 1.2f, 120);
                checkOre(player, Blocks.gold_ore, 2.4f, 240);
                checkOre(player, GameRegistry.findBlock(MiteNewEra.MODID, "copper_ore"), 2.5f, 250);
                checkOre(player, GameRegistry.findBlock(MiteNewEra.MODID, "silver_ore"), 2.5f, 250);
                checkOre(player, Blocks.iron_ore, 3f, 300);
                checkOre(player, Blocks.lapis_ore, 3f, 300);
                checkOre(player, Blocks.quartz_ore, 3f, 300);
                for (Block block : new Block[] { Blocks.emerald_ore, Blocks.diamond_ore,
                    GameRegistry.findBlock(MiteNewEra.MODID, "mithril_ore"), Blocks.redstone_ore }) {
                    require(world.setBlock(X, Y, Z, block), "Missing rejected ore");
                    require(
                        block.getPlayerRelativeBlockHardness(player, world, X, Y, Z) == 0f
                            && !manager.tryHarvestBlock(X, Y, Z)
                            && world.getBlock(X, Y, Z) == block,
                        "Copper pick unlocked " + block);
                }
                require(
                    pick.getItemDamage() == 4000 && state.getHunger() == 0f && drops(world).isEmpty(),
                    "Unexpected cumulative wear, completion fee or item drop");
            } finally {
                world.setBlockToAir(X, Y, Z);
                world.getGameRules()
                    .setOrCreateGameRule("doTileDrops", originalDrops);
                for (Object orb : world.getEntitiesWithinAABB(EntityXPOrb.class, cell)) {
                    world.removePlayerEntityDangerously((EntityXPOrb) orb);
                }
            }
        }

        private static void checkOre(ProbePlayer player, Block block, float hardness, int wear) {
            WorldServer world = player.getServerForPlayer();
            ItemInWorldManager manager = player.theItemInWorldManager;
            ItemStack pick = player.getHeldItem();
            for (int meta = 0; meta < (block == Blocks.gold_ore ? 4 : 2); meta++) {
                int before = pick.getItemDamage();
                require(world.setBlock(X, Y, Z, block, meta, 2), "Cannot place " + block);
                float progress = block.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
                require(Math.abs(progress - 7f / (512 * hardness)) < 1e-7f, "Wrong copper speed for " + block);
                manager.onBlockClicked(X, Y, Z, 1);
                require(
                    manager.tryHarvestBlock(X, Y, Z) && world.isAirBlock(X, Y, Z)
                        && pick.getItemDamage() == before + wear,
                    "Wrong wear for " + block + " meta " + meta);
                require(
                    !manager.tryHarvestBlock(X, Y, Z) && pick.getItemDamage() == before + wear,
                    "Repeat completion billed " + block);
            }
        }
    }

    private static void checkUse(WorldServer world, ProbePlayer player, CopperPickaxeItem copper) {
        ItemStack held = copper.createStack(1, 7);
        player.setCurrentItemOrArmor(0, held);
        require(held.getMaxStackSize() == 1 && held.getMaxDamage() == 4800, "Average copper capacity");
        require(copper.getDigSpeed(held, Blocks.stone, 0) == 0, "Stone must remain locked");
        require(copper.onBlockStartBreak(held, 0, 256, 0, player), "Air must remain locked");
        // Use an empty position above the world. No existing block can be disturbed, even on failure.
        require(!player.theItemInWorldManager.tryHarvestBlock(0, 256, 0), "Cannot harvest air");
        require(player.blockPackets == 2, "Forge must restore the predicted block after cancellation");
        EntityCow cow = new EntityCow(world);
        float health = cow.getHealth();
        player.attackTargetEntityWithCurrentItem(cow);
        require(cow.getHealth() < health && held.getItemDamage() == 2, "One accepted melee hit costs two");
        player.attackTargetEntityWithCurrentItem(cow);
        require(held.getItemDamage() == 2, "Rejected hurt-resistance hit must not cost wear");
        player.capabilities.isCreativeMode = true;
        player.attackTargetEntityWithCurrentItem(new EntityCow(world));
        held.damageItem(20, player);
        player.capabilities.isCreativeMode = false;
        require(held.getItemDamage() == 2, "Creative melee and direct wear must both be free");
        held.damageItem(4, player);
        ItemStack restored = ItemStack.loadItemStackFromNBT(held.writeToNBT(new NBTTagCompound()));
        require(restored.getItemDamage() == 6 && copper.getTransportAux(restored) == 7, "NBT and aux round trip");
        require(
            restored.getTagCompound()
                .hasKey(HighDurabilityDamageNbt.REAL_DAMAGE_KEY, 3),
            "Damage must be int");
    }

    private static void checkRejection(ProbePlayer player, CopperPickaxeItem copper) throws InterruptedException {
        ItemStack held = new ItemStack(copper);
        player.setCurrentItemOrArmor(0, held);
        require(!held.attemptDamageItem(10, new Random(1L)), "Ownerless path must be blocked");
        held.damageItem(1, null);
        held.damageItem(-1, player);
        ItemStack detached = held.copy();
        detached.damageItem(10, player);
        player.inventory.setInventorySlotContents(10, held);
        held.damageItem(1, player);
        player.inventory.setInventorySlotContents(10, null);
        held.stackSize = 2;
        held.damageItem(1, player);
        held.stackSize = 1;
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread impostor = new Thread(() -> {
            try {
                held.damageItem(7, player);
            } catch (Throwable failure) {
                error.set(failure);
            }
        }, "Server thread");
        impostor.start();
        impostor.join();
        require(
            error.get() == null && held.getItemDamage() == 0 && detached.getItemDamage() == 0,
            "Reject detached, ambiguous, stacked, ownerless, negative and off-thread damage");

        CopperWear stale = request(held, player, 3);
        player.setCurrentItemOrArmor(0, detached);
        require(stale.commit() == null && detached.getItemDamage() == 0, "Equal replacement invalidates request");
        held.setItemDamage(4800);
        player.setCurrentItemOrArmor(0, held);
        held.damageItem(1, player);
        require(held.stackSize == 1 && held.getItemDamage() == 4800, "Reject invalid live maximum");
        held.getTagCompound()
            .setInteger(HighDurabilityDamageNbt.REAL_DAMAGE_KEY, -2);
        held.damageItem(1, player);
        require(
            held.getTagCompound()
                .getInteger(HighDurabilityDamageNbt.REAL_DAMAGE_KEY) == -2,
            "Never normalize a corrupt tag by charging wear");
        held.setItemDamage(1);
        held.getTagCompound()
            .setBoolean("Unbreakable", true);
        held.damageItem(1, player);
        require(held.getItemDamage() == 1, "Respect the host's unbreakable marker");
    }

    private static void checkEnchantment(ProbePlayer player, CopperPickaxeItem copper) {
        ItemStack stack = new ItemStack(copper);
        stack.addEnchantment(Enchantment.unbreaking, 5);
        player.setCurrentItemOrArmor(0, stack);
        CopperWear hit = request(stack, player, 2);
        int[] calls = { 0 };
        Result worn = hit.commit(() -> calls[0]++ == 0 ? 0.74f : 0.75f);
        require(
            calls[0] == 2 && worn.getResistedDamage() == 1 && stack.getItemDamage() == 1,
            "Read actual enchantment and draw once per point");
        require(hit.commit() == null, "No double commit");
        CopperWear resisted = request(stack, player, 1);
        require(
            !resisted.commit(() -> 0f)
                .lostDurability() && resisted.commit() == null,
            "A resisted hit cannot be replayed even when the stack is unchanged");
        Result changed = request(stack, player, 1).commit(() -> {
            player.setCurrentItemOrArmor(0, stack.copy());
            return 0.99f;
        });
        require(
            changed == null && player.getHeldItem()
                .getItemDamage() == 1 && stack.getItemDamage() == 1,
            "Recheck exact slot after randomness");
    }

    private static void checkEquipment(WorldServer world, ProbePlayer player, CopperPickaxeItem copper) {
        ItemStack stored = new ItemStack(copper);
        player.inventory.setInventorySlotContents(12, stored);
        stored.damageItem(4800, player);
        require(
            player.inventory.getStackInSlot(12) == null && stored.stackSize == 0
                && player.destroyed == 0
                && !CopperToolEvents.blocksPickup(player, System.nanoTime()),
            "Backpack removal has no hand effects");
        ItemStack worn = new ItemStack(copper);
        player.setCurrentItemOrArmor(2, worn);
        worn.damageItem(4800, player);
        require(worn.getItemDamage() == 4799 && player.getEquipmentInSlot(2) == worn, "Player worn protection");
        EntityCow mob = new EntityCow(world);
        ItemStack tool = new ItemStack(copper);
        ItemStack equipped = new ItemStack(copper);
        mob.setCurrentItemOrArmor(0, tool);
        mob.setCurrentItemOrArmor(3, equipped);
        tool.damageItem(4800, mob);
        equipped.damageItem(4800, mob);
        require(
            mob.getHeldItem() == null && tool.stackSize == 0 && equipped.getItemDamage() == 4799,
            "Mob hand is distinct from protected worn slots");
        SourceFacts acid = new SourceFacts(true, false, false, false);
        Result immune = CopperWear.prepare(equipped, 1, mob, acid, false, false)
            .commit();
        require(!immune.lostDurability() && mob.getEquipmentInSlot(3) == equipped, "Resolved immunity");
        Result broken = CopperWear.prepare(equipped, 1, mob, acid, true, false)
            .commit();
        require(
            broken.isDestroyed() && equipped.stackSize == 0 && mob.getEquipmentInSlot(3) == null,
            "Explicit damaging source clears the original mob slot");
    }

    private static void checkBreakAndPickup(WorldServer world, ProbePlayer player, CopperPickaxeItem copper) {
        ItemStack tool = new ItemStack(copper);
        tool.setItemDamage(4798);
        player.setCurrentItemOrArmor(0, tool);
        player.attackTargetEntityWithCurrentItem(new EntityCow(world));
        require(
            tool.stackSize == 0 && player.getHeldItem() == null
                && player.destroyed == 1
                && player.lastBroken.getItem() == copper,
            "Boundary break and exactly one Forge event");
        tool.damageItem(5, player);
        require(player.destroyed == 1, "Destroyed reference cannot be reused");

        EntityItem drop = new EntityItem(world, 0, 64, 0, new ItemStack(Items.stick));
        drop.onCollideWithPlayer(player);
        require(!drop.isDead && player.getHeldItem() == null, "Real collision blocked after hand break");
        ProbePlayer other = new ProbePlayer(world);
        drop.onCollideWithPlayer(other);
        require(
            drop.isDead && other.getHeldItem()
                .getItem() == Items.stick,
            "Other player can pick up");
        long start = System.nanoTime();
        CopperToolEvents.delayPickup(player, 1500, start);
        long deadline = start + TimeUnit.MILLISECONDS.toNanos(1500);
        require(
            CopperToolEvents.blocksPickup(player, deadline - 1) && !CopperToolEvents.blocksPickup(player, deadline),
            "Exact 1500ms pickup window");
        EntityItem after = new EntityItem(world, 0, 64, 0, new ItemStack(Items.stick));
        after.onCollideWithPlayer(player);
        require(
            after.isDead && player.getHeldItem()
                .getItem() == Items.stick,
            "Pickup resumes");

        ItemStack second = new ItemStack(copper);
        second.setItemDamage(4799);
        player.setCurrentItemOrArmor(0, second);
        player.replacement = new ItemStack(Items.apple);
        player.attackTargetEntityWithCurrentItem(new EntityCow(world));
        require(
            player.destroyed == 2 && player.getHeldItem() == player.replacement,
            "Post-hit cleanup must not clear event listener's replacement");
        player.replacement = null;
    }

    private static void checkVanilla(WorldServer world, ProbePlayer player) {
        ItemStack vanilla = new ItemStack(Items.iron_pickaxe);
        player.setCurrentItemOrArmor(0, vanilla);
        vanilla.damageItem(3, player);
        require(vanilla.getItemDamage() == 3, "Native damageItem unchanged");
        vanilla.setItemDamage(vanilla.getMaxDamage() - 1);
        player.attackTargetEntityWithCurrentItem(new EntityCow(world));
        require(
            player.getHeldItem() == null && player.destroyed == 3 && player.lastBroken == vanilla,
            "Native post-hit cleanup still fires once");
    }

    private static void checkMining(WorldServer world, CopperPickaxeItem copper, boolean instantOnly) {
        Block ore = GameRegistry.findBlock(MiteNewEra.MODID, "copper_ore");
        require(ore != null && ore != Blocks.air, "Missing copper ore");
        require(world.getBlock(X, Y, Z) == Blocks.air && drops(world).isEmpty(), "Mining cell must be clear");
        ProbePlayer player = new ProbePlayer(world);
        player.setPosition(X + 2.5, Y, Z + 0.5);
        player.onGround = true;
        ItemStack tool = new ItemStack(copper);
        player.setCurrentItemOrArmor(0, tool);
        ItemInWorldManager manager = player.theItemInWorldManager;
        PlayerState state = PlayerStateModule.getOrCreate(player);
        long start = world.getTotalWorldTime();
        String originalDrops = world.getGameRules()
            .getGameRuleStringValue("doTileDrops");
        try {
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "true");
            if (instantOnly) {
                checkInstantMining(world, player, ore, tool, state);
                return;
            }
            require(world.setBlock(X, Y, Z, Blocks.stone), "Place control block");
            require(
                !Blocks.stone.canHarvestBlock(player, 0) && !manager.tryHarvestBlock(X, Y, Z)
                    && world.getBlock(X, Y, Z) == Blocks.stone,
                "Copper must not unlock other pickaxe blocks");
            require(world.setBlock(X, Y, Z, ore, 0, 3), "Place natural ore");
            state.setFoodState(0, 0, 0, 0, 0, 0);
            require(
                ore.getPlayerRelativeBlockHardness(player, world, X, Y, Z) == 0 && !manager.tryHarvestBlock(X, Y, Z),
                "No energy must reject positive hardness");
            state.setFoodState(0, 1, 0, 0, 0, 0);
            player.cancelBreak = true;
            require(!manager.tryHarvestBlock(X, Y, Z), "Respect cancelled Forge break");
            player.cancelBreak = false;
            manager.onBlockClicked(X, Y, Z, 1);
            ItemStack swapped = tool.copy();
            player.setCurrentItemOrArmor(0, swapped);
            require(
                !manager.tryHarvestBlock(X, Y, Z) && swapped.getItemDamage() == 0,
                "An equal replacement cannot finish another stack's dig");
            manager.cancelDestroyingBlock(X, Y, Z);
            player.setCurrentItemOrArmor(0, tool);
            require(
                tool.getItemDamage() == 0 && state.getHunger() == 0
                    && world.getBlock(X, Y, Z) == ore
                    && drops(world).isEmpty(),
                "Denied actions must preserve the cell, energy and tool");

            require(
                ore.canHarvestBlock(player, 0) && copper.getDigSpeed(tool, ore, 0) == 7f
                    && copper.getDigSpeed(tool, ore, 2) == 0f,
                "Check actual target and supported metadata");
            float progress = ore.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
            require(Math.abs(progress - 7f / (512f * 2.5f)) < 0.0000001f, "Forge copper progress");
            manager.onBlockClicked(X, Y, Z, 1);
            require(state.getHunger() == 0, "Initial non-instant click is free");
            // C03-05. Reading the speed is not a server progress update, even on the next world tick.
            world.getWorldInfo()
                .incrementTotalWorldTime(start + 1);
            ore.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
            float preview = state.getHunger();
            manager.cancelDestroyingBlock(X, Y, Z);
            world.getWorldInfo()
                .incrementTotalWorldTime(start + 2);
            ore.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
            float cancelled = state.getHunger();

            state.setFoodState(0, 1, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            player.setPosition(X + 12.5, Y, Z + .5);
            world.getWorldInfo()
                .incrementTotalWorldTime(start + 3);
            manager.updateBlockRemoving();
            player.setPosition(X + 2.5, Y, Z + .5);
            world.getWorldInfo()
                .incrementTotalWorldTime(start + 4);
            manager.updateBlockRemoving();
            require(state.getHunger() == 0, "Copper resumed billing after leaving reach");
            manager.cancelDestroyingBlock(X, Y, Z);
            manager.onBlockClicked(X, Y, Z, 1);
            // Sample 183 (initial click plus 182 updates) first reaches 1. Wait until tick 220 to finish.
            float ready = 0;
            for (int tick = 1; tick <= 220; tick++) {
                world.getWorldInfo()
                    .incrementTotalWorldTime(start + 4 + tick);
                manager.updateBlockRemoving();
                if (tick == 1) {
                    ore.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
                    require(state.getHunger() == 0.01f, "Two speed queries in the same tick charge once");
                }
                if (tick == 182) ready = state.getHunger();
            }
            float hunger = state.getHunger();
            require(
                preview == 0 && cancelled == 0
                    && Math.abs(ready - 1.82f) < 0.00001f
                    && hunger == ready
                    && tool.getItemDamage() == 0,
                "Copper charges: preview=" + preview
                    + " afterCancel="
                    + cancelled
                    + " ready="
                    + ready
                    + " late="
                    + hunger);
            manager.uncheckedTryHarvestBlock(X, Y, Z);
            require(
                tool.getItemDamage() == 250 && state.getHunger() == hunger && player.destroyed == 0,
                "One successful completion, no second wear or hunger charge");
            require(!manager.tryHarvestBlock(X, Y, Z) && tool.getItemDamage() == 250, "Reject repeat on air");
            checkOreDrop(world, ore);

            require(world.setBlock(X, Y, Z, ore, 1, 3) && ore.canHarvestBlock(player, 1), "Placed copper");
            state.setFoodState(1, 0, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            manager.uncheckedTryHarvestBlock(X, Y, Z);
            for (int tick = 1; tick <= 182; tick++) {
                world.getWorldInfo()
                    .incrementTotalWorldTime(start + 224 + tick);
                manager.updateBlockRemoving();
                if (tick == 181) require(
                    world.getBlock(X, Y, Z) == ore && tool.getItemDamage() == 250,
                    "Early finish removed copper before reaching full progress");
            }
            require(
                tool.getItemDamage() == 500 && state.getHunger() == ready,
                "Early finish must charge the same 182 updates and one more 250 wear");
            checkOreDrop(world, ore);

            tool.setItemDamage(4550);
            player.replacement = new ItemStack(Items.apple);
            require(
                world.setBlock(X, Y, Z, ore) && manager.tryHarvestBlock(X, Y, Z)
                    && tool.stackSize == 0
                    && player.destroyed == 1
                    && player.lastBroken.getItem() == copper
                    && player.getHeldItem() == player.replacement,
                "Final ore must preserve listener replacement");
            checkOreDrop(world, ore);

            manager.setGameType(WorldSettings.GameType.CREATIVE);
            ItemStack creative = new ItemStack(copper);
            player.setCurrentItemOrArmor(0, creative);
            state.setFoodState(0, 0, 0, 0, 0, 0);
            require(
                world.setBlock(X, Y, Z, ore) && manager.tryHarvestBlock(X, Y, Z)
                    && world.isAirBlock(X, Y, Z)
                    && drops(world).isEmpty()
                    && creative.getItemDamage() == 0
                    && state.getHunger() == 0,
                "Creative removal is free and spawns no ore");
        } finally {
            world.getWorldInfo()
                .incrementTotalWorldTime(start);
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", originalDrops);
            for (EntityItem item : drops(world)) world.removeEntity(item);
            world.setBlockToAir(X, Y, Z);
        }
    }

    // C03-07. At hardness 2.5 the strict instant threshold lies between strength 853 and 854.
    private static void checkInstantMining(WorldServer world, ProbePlayer player, Block ore, ItemStack tool,
        PlayerState state) {
        ItemInWorldManager manager = player.theItemInWorldManager;
        require(world.setBlock(X, Y, Z, ore), "Place instant mining target");
        int initialDamage = tool.getItemDamage();
        state.setFoodState(1, 0, 0, 0, 0, 0);
        try {
            player.testStrength = 853;
            float progress = ore.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
            require(Math.abs(progress - 853f / 1280) < .000001f, "Expected a non-instant copper sample");
            manager.onBlockClicked(X, Y, Z, 1);
            manager.cancelDestroyingBlock(X, Y, Z);
            require(
                world.getBlock(X, Y, Z) == ore && tool.getItemDamage() == initialDamage
                    && state.getHunger() == 0
                    && drops(world).isEmpty(),
                "Subthreshold click changed copper or billed");
            require(player.instantBreakEvents == 0, "Subthreshold click reached BreakEvent");

            player.testStrength = 854;
            state.setFoodState(0, 0, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            require(
                world.getBlock(X, Y, Z) == ore && state.getHunger() == 0 && tool.getItemDamage() == initialDamage,
                "High strength bypassed energy admission");
            require(
                player.instantBreakEvents == 0 && drops(world).isEmpty(),
                "Unfed click reached BreakEvent or dropped");

            state.setFoodState(1, 0, 0, 0, 0, 0);
            require(ore.getPlayerRelativeBlockHardness(player, world, X, Y, Z) == 1f, "Expected instant copper");
            player.cancelBreak = true;
            manager.onBlockClicked(X, Y, Z, 1);
            require(
                world.getBlock(X, Y, Z) == ore && tool.getItemDamage() == initialDamage
                    && state.getHunger() == 0
                    && drops(world).isEmpty(),
                "Cancelled instant dig billed or dropped");
            require(player.instantBreakEvents == 1, "BreakEvent cancellation was never exercised");

            player.cancelBreak = false;
            manager.onBlockClicked(X, Y, Z, 1);
            require(
                state.getHunger() == .01f && tool.getItemDamage() == initialDamage + 250,
                "One accepted click must bill once and wear the pick once");
            require(player.instantBreakEvents == 2, "Expected exactly one accepted BreakEvent");
            checkOreDrop(world, ore);
            manager.uncheckedTryHarvestBlock(X, Y, Z);
            manager.updateBlockRemoving();
            require(
                world.isAirBlock(X, Y, Z) && drops(world).isEmpty()
                    && state.getHunger() == .01f
                    && tool.getItemDamage() == initialDamage + 250,
                "Repeated instant completion changed copper or billed");
        } finally {
            player.testStrength = 0;
            player.cancelBreak = false;
        }
    }

    @SubscribeEvent
    public void supplyTestStrength(BreakSpeed event) {
        if (!(event.entityPlayer instanceof ProbePlayer)) return;
        ProbePlayer player = (ProbePlayer) event.entityPlayer;
        if (player.testStrength > 0 && event.x == X && event.y == Y && event.z == Z)
            event.newSpeed = player.testStrength;
    }

    private static List<EntityItem> drops(WorldServer world) {
        AxisAlignedBB cell = AxisAlignedBB.getBoundingBox(X, Y, Z, X + 1, Y + 1, Z + 1);
        List<EntityItem> items = world.getEntitiesWithinAABB(EntityItem.class, cell);
        items.removeIf(item -> item.isDead);
        return items;
    }

    private static void checkOreDrop(WorldServer world, Block ore) {
        List<EntityItem> items = drops(world);
        require(
            world.isAirBlock(X, Y, Z) && items.size() == 1
                && ItemStack.areItemStacksEqual(
                    items.get(0)
                        .getEntityItem(),
                    new ItemStack(ore, 1, 0)),
            "Expected exactly one normal ore entity with metadata zero");
        world.removeEntity(items.get(0));
    }

    @SubscribeEvent
    public void cancelMining(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ProbePlayer)) return;
        ProbePlayer player = (ProbePlayer) event.getPlayer();
        if (player.testStrength > 0 && event.x == X && event.y == Y && event.z == Z) player.instantBreakEvents++;
        if (player.cancelBreak) event.setCanceled(true);
    }

    private static CopperWear request(ItemStack stack, ProbePlayer player, int amount) {
        return CopperWear.prepare(stack, amount, player, CopperWear.TOOL_USE, true, false);
    }

    @SubscribeEvent
    public void onDestroyed(PlayerDestroyItemEvent event) {
        if (!(event.entityPlayer instanceof ProbePlayer)) return;
        ProbePlayer player = (ProbePlayer) event.entityPlayer;
        player.destroyed++;
        player.lastBroken = event.original;
        if (player.replacement != null) player.setCurrentItemOrArmor(0, player.replacement);
    }

    private static final class ProbePlayer extends EntityPlayerMP {

        private int destroyed;
        private boolean cancelBreak;
        private int testStrength;
        private int instantBreakEvents;
        private ItemStack lastBroken;
        private ItemStack replacement;
        private int blockPackets;

        private ProbePlayer(WorldServer world) {
            super(
                world.func_73046_m(),
                world,
                new GameProfile(UUID.randomUUID(), "MNEWear"),
                new ItemInWorldManager(world));
            playerNetServerHandler = new NetHandlerPlayServer(mcServer, new NetworkManager(false), this) {

                @Override
                public void sendPacket(Packet packet) {
                    if (packet instanceof S23PacketBlockChange) blockPackets++;
                }
            };
            theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
