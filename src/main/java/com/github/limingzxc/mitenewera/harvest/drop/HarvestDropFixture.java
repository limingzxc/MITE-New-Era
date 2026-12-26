package com.github.limingzxc.mitenewera.harvest.drop;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.BlockEvent.BreakEvent;
import net.minecraftforge.event.world.BlockEvent.HarvestDropsEvent;

import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Synchronous, disposable-server fixture. The unconnected network manager queues server block updates locally. */
public final class HarvestDropFixture implements AutoCloseable {

    static final int X = 8;
    static final int Y = 250;
    static final int Z = 8;

    private final Block target;
    final WorldServer world;
    final EntityPlayerMP player;
    private final String originalTileDrops;
    private int breaks;
    private int harvests;
    private HarvestDropsEvent harvest;
    private ItemStack candidate;
    boolean cancelBreak;
    boolean clearDrops;

    HarvestDropFixture(HostTestContext context) {
        this(context, Blocks.gravel);
    }

    HarvestDropFixture(HostTestContext context, Block target) {
        this.target = target;
        require(context.getWorld() instanceof WorldServer, "Server world required");
        world = (WorldServer) context.getWorld();
        require(world.provider.dimensionId == 0, "Use the Overworld for harvest checks");
        require(
            world.getBlock(X, Y, Z) == Blocks.air && world.getBlock(X, Y - 1, Z) == Blocks.air && entities().isEmpty(),
            "Fixture area must be empty");
        player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEGravel"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5D, Y, Z + .5D);
        originalTileDrops = world.getGameRules()
            .getGameRuleStringValue("doTileDrops");
        require(
            world.setBlock(X, Y - 1, Z, target == Blocks.tallgrass ? Blocks.dirt : Blocks.stone),
            "Could not place fixture support");
        world.getGameRules()
            .setOrCreateGameRule("doTileDrops", "true");
        MinecraftForge.EVENT_BUS.register(this);
    }

    private boolean matches(BlockEvent event) {
        return event.world == world && event.x == X && event.y == Y && event.z == Z && event.block == target;
    }

    @SubscribeEvent
    public void observeBreak(BreakEvent event) {
        if (!matches(event)) return;
        breaks++;
        if (cancelBreak) event.setCanceled(true);
    }

    @SubscribeEvent
    public void observeHarvest(HarvestDropsEvent event) {
        if (!matches(event)) return;
        harvests++;
        harvest = event;
        require(event.drops.size() <= 1, "Duplicate harvest candidates");
        candidate = event.drops.size() == 1 ? event.drops.get(0)
            .copy() : null;
        if (clearDrops) event.drops.clear();
        // A query by a listener runs while Forge still has the outer harvester on its thread.
        List<ItemStack> nested = target.getDrops(world, X, Y, Z, event.blockMetadata, 3);
        if (target == Blocks.tallgrass) {
            require(nested.isEmpty(), "Nested grass query rolled seeds");
            return;
        }
        require(nested.size() == 1, "Nested query must have one ordinary candidate");
        expect(nested.get(0), Item.getItemFromBlock(Blocks.gravel), event.blockMetadata == 2 ? 2 : 0);
    }

    void prepare(int metadata) {
        for (EntityItem item : entities()) world.removeEntity(item);
        breaks = harvests = 0;
        harvest = null;
        candidate = null;
        world.setBlock(X, Y, Z, target, metadata, 3);
        require(
            world.getBlock(X, Y, Z) == target && world.getBlockMetadata(X, Y, Z) == metadata,
            "Could not place harvest target " + metadata);
    }

    void mine(int metadata, int fortune, boolean silk, int... draws) {
        ItemStack shovel = new ItemStack(Items.iron_shovel);
        if (fortune > 0) shovel.addEnchantment(Enchantment.fortune, fortune);
        if (silk) shovel.addEnchantment(Enchantment.silkTouch, 1);
        mineWith(metadata, shovel, fortune, silk, draws);
    }

    void mineWith(int metadata, ItemStack tool, int fortune, boolean silk, int... draws) {
        prepare(metadata);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, tool);
        scripted(() -> {
            boolean removed = player.theItemInWorldManager.tryHarvestBlock(X, Y, Z);
            require(removed != cancelBreak, "Unexpected player removal result");
        }, draws);
        require(breaks == 1, "Expected one Forge break event");
        if (cancelBreak) {
            require(
                world.getBlock(X, Y, Z) == target && harvests == 0 && entities().isEmpty(),
                "Cancelled harvest changed the block or spawned items");
        } else {
            require(world.isAirBlock(X, Y, Z), "Player did not remove harvest target");
            require(
                harvests == 1 && harvest.harvester == player
                    && harvest.blockMetadata == metadata
                    && harvest.isSilkTouching == silk
                    && harvest.fortuneLevel == fortune,
                "Missing, duplicated or inconsistent player harvest event");
        }
    }

    void scripted(Runnable run, int... draws) {
        Random original = world.rand;
        Script random = new Script(draws);
        world.rand = random;
        try {
            run.run();
            require(random.index == draws.length, "Not all expected rolls were consumed");
        } finally {
            world.rand = original;
        }
    }

    void ordinaryEvent(int metadata, EntityPlayerMP source) {
        require(
            breaks == 0 && harvests == 1
                && harvest.harvester == source
                && !harvest.isSilkTouching
                && harvest.blockMetadata == metadata,
            "Unexpected non-player harvest event");
    }

    EntityItem output(Item item, int damage) {
        expect(candidate, item, damage);
        List<EntityItem> items = entities();
        require(items.size() == 1, "Expected one actual item, got " + items.size());
        EntityItem result = items.get(0);
        expect(result.getEntityItem(), item, damage);
        return result;
    }

    void suppressed(Item item) {
        expect(candidate, item, 0);
        require(entities().isEmpty(), "Suppressed drop still reached the world");
    }

    void noDrop() {
        require(candidate == null && entities().isEmpty(), "Unexpected candidate or item entity");
    }

    void sheared(int metadata) {
        List<EntityItem> items = entities();
        require(candidate == null && items.size() == 1, "Expected only the sheared plant");
        expect(
            items.get(0)
                .getEntityItem(),
            Item.getItemFromBlock(target),
            metadata);
    }

    private List<EntityItem> entities() {
        List<EntityItem> live = new ArrayList<>();
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(X, Y, Z, X + 1, Y + 1, Z + 1);
        for (EntityItem item : world.getEntitiesWithinAABB(EntityItem.class, box)) {
            if (!item.isDead) live.add(item);
        }
        return live;
    }

    static void expect(ItemStack stack, Item item, int metadata) {
        require(
            stack != null && stack.stackSize == 1 && stack.getItem() == item && stack.getItemDamage() == metadata,
            "Expected one " + item + " with metadata " + metadata + ", got " + stack);
    }

    static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @Override
    public void close() {
        MinecraftForge.EVENT_BUS.unregister(this);
        world.getGameRules()
            .setOrCreateGameRule("doTileDrops", originalTileDrops);
        for (EntityItem item : entities()) world.removeEntity(item);
        world.setBlockToAir(X, Y, Z);
        world.setBlockToAir(X, Y - 1, Z);
    }

    /** Each pair is an expected bound followed by the value returned. No spare rolls are allowed. */
    private static final class Script extends Random {

        private static final long serialVersionUID = 1L;
        private final int[] draws;
        private int index;

        Script(int[] draws) {
            super(0L);
            this.draws = draws;
        }

        @Override
        public int nextInt(int bound) {
            require(index + 1 < draws.length && draws[index] == bound, "Unexpected draw with bound " + bound);
            index += 2;
            return draws[index - 1];
        }
    }
}
