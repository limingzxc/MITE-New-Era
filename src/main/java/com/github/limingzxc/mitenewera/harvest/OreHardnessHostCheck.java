package com.github.limingzxc.mitenewera.harvest;

import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.Action;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.registry.GameRegistry;

/** C03-08. Exercise the registered ores and the real survival manager in a disposable server world. */
public final class OreHardnessHostCheck implements HostRuleCheck {

    private static final int X = 43, Y = 249, Z = 41;

    @Override
    public String id() {
        return "C03-08-ore-hardness";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer && FoodStatsBridge.isEnabled(), "Server bridge required");
        WorldServer world = (WorldServer) context.getWorld();
        require(world.isAirBlock(X, Y, Z) && world.isAirBlock(X, Y - 1, Z), "Ore fixture occupied");
        MinecraftServer server = MinecraftServer.getServer();
        EntityPlayerMP player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), "MNEOreHardness"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), player);
        ItemInWorldManager manager = player.theItemInWorldManager;
        manager.setGameType(GameType.SURVIVAL);
        player.setPosition(X + 2.5D, Y, Z + .5D);
        player.onGround = true;
        PlayerState state = PlayerStateModule.getOrCreate(player);
        require(state.getRawXp() == 0, "Expected a new level-zero player");
        state.setFoodState(1, 1, 0, 0, 0, 0);

        long start = world.getTotalWorldTime();
        String drops = world.getGameRules()
            .getGameRuleStringValue("doTileDrops");
        try {
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "false");
            require(world.setBlock(X, Y - 1, Z, Blocks.stone), "Support placement failed");
            Block mithril = GameRegistry.findBlock(MiteNewEra.MODID, "mithril_ore");
            ore(world, Blocks.coal_ore, 1.2f, 2);
            ore(world, GameRegistry.findBlock(MiteNewEra.MODID, "copper_ore"), 2.5f, 2);
            ore(world, GameRegistry.findBlock(MiteNewEra.MODID, "silver_ore"), 2.5f, 2);
            ore(world, Blocks.gold_ore, 2.4f, 2);
            ore(world, Blocks.iron_ore, 3f, 2);
            ore(world, Blocks.lapis_ore, 3f, 2);
            ore(world, Blocks.quartz_ore, 3f, 2);
            ore(world, Blocks.emerald_ore, 3f, 3);
            ore(world, mithril, 3.5f, 3);
            ore(world, Blocks.diamond_ore, 3f, 4);
            require(!Block.blockRegistry.containsKey("mitenewera:adamantium_ore"), "Unexpected adamantium ore");
            // Forge 1.7.10 controls outside the GATHER-004 ore table.
            properties(world, Blocks.redstone_ore, 0, 3f, 2, 3f);
            require(
                world.setBlock(X, Y, Z, Blocks.bedrock) && Blocks.bedrock.getBlockHardness(world, X, Y, Z) < 0,
                "Bedrock must remain unbreakable");
            properties(world, Blocks.stone, 0, 1.5f, 0, 6f);
            properties(world, Blocks.gold_block, 0, 3f, 2, 6f);

            float coal = progress(world, player, Blocks.coal_ore, Items.iron_pickaxe);
            float gold = progress(world, player, Blocks.gold_ore, Items.iron_pickaxe);
            require(close(coal, 6f / (512f * 1.2f)) && close(coal, gold * 2f), "Coal/gold speed " + coal + "/" + gold);
            require(progress(world, player, Blocks.emerald_ore, Items.iron_pickaxe) > 0, "Iron pick on emerald");
            require(progress(world, player, mithril, Items.iron_pickaxe) > 0, "Iron pick on mithril");
            require(manager.tryHarvestBlock(X, Y, Z) && world.isAirBlock(X, Y, Z), "Mithril harvest failed");
            state.setFoodState(1, 1, 0, 0, 0, 0);
            require(progress(world, player, Blocks.coal_ore, Items.golden_pickaxe) > 0, "Gold pick on coal");

            manager.onBlockClicked(X, Y, Z, 1);
            require(state.getHunger() == 0, "Preview or initial click charged");
            world.getWorldInfo()
                .incrementTotalWorldTime(start + 1);
            manager.updateBlockRemoving();
            manager.updateBlockRemoving();
            require(state.getHunger() == .01f && world.getBlock(X, Y, Z) == Blocks.coal_ore, "Ore update cost");
            manager.cancelDestroyingBlock(X, Y, Z);

            reject(world, player, Blocks.emerald_ore, Items.golden_pickaxe);
            reject(world, player, Blocks.diamond_ore, Items.diamond_pickaxe);
            reject(world, player, Blocks.coal_ore, Items.iron_axe);
            reject(world, player, Blocks.coal_ore, Items.stone_pickaxe);
            state.setFoodState(0, 0, 0, 0, 0, 0);
            reject(world, player, Blocks.gold_ore, Items.iron_pickaxe);

            world.setBlockToAir(X, Y, Z);
            state.setFoodState(1, 1, 0, 0, 0, 0);
            ItemStack stack = new ItemStack(Blocks.coal_ore);
            player.setCurrentItemOrArmor(0, stack);
            require(
                manager.activateBlockOrUseItem(player, world, stack, X, Y - 1, Z, 1, .5f, 1f, .5f)
                    && world.getBlock(X, Y, Z) == Blocks.coal_ore
                    && stack.stackSize == 0
                    && close(state.getHunger(), 1.2f),
                "Placement should consume one coal ore and charge 1.2 hunger");
        } finally {
            world.setBlockToAir(X, Y, Z);
            world.setBlockToAir(X, Y - 1, Z);
            world.getWorldInfo()
                .incrementTotalWorldTime(start);
            world.getGameRules()
                .setOrCreateGameRule("doTileDrops", drops);
        }
    }

    private static void ore(WorldServer world, Block block, float hardness, int level) {
        require(block != null && block != Blocks.air, "Missing registered ore");
        for (int meta = 0; meta <= (block == Blocks.gold_ore ? 3 : 1); meta++) {
            properties(world, block, meta, hardness, level, hardness);
            require("pickaxe".equals(block.getHarvestTool(meta)), "Expected pickaxe for " + block);
        }
    }

    private static void properties(WorldServer world, Block block, int meta, float hardness, int level, float blast) {
        require(world.setBlock(X, Y, Z, block, meta, 3), "Cannot place " + block);
        require(
            world.getBlock(X, Y, Z) == block && world.getBlockMetadata(X, Y, Z) == meta
                && close(block.getBlockHardness(world, X, Y, Z), hardness)
                && block.getHarvestLevel(meta) == level
                && close(block.getExplosionResistance(null, world, X, Y, Z, X, Y, Z), blast),
            String.format(
                "%s/%d hardness=%s level=%d resistance=%s",
                block.getUnlocalizedName(),
                meta,
                block.getBlockHardness(world, X, Y, Z),
                block.getHarvestLevel(meta),
                block.getExplosionResistance(null, world, X, Y, Z, X, Y, Z)));
    }

    private static float progress(WorldServer world, EntityPlayerMP player, Block block, Item item) {
        require(world.setBlock(X, Y, Z, block, 0, 3), "Cannot place " + block);
        player.setCurrentItemOrArmor(0, new ItemStack(item));
        require(block.canHarvestBlock(player, 0), "Forge denied " + item + " on " + block);
        return block.getPlayerRelativeBlockHardness(player, world, X, Y, Z);
    }

    private static void reject(WorldServer world, EntityPlayerMP player, Block block, Item item) {
        world.setBlock(X, Y, Z, block, 1, 3);
        ItemStack tool = new ItemStack(item);
        player.setCurrentItemOrArmor(0, tool);
        float hunger = PlayerStateModule.get(player)
            .getHunger();
        require(
            block.getPlayerRelativeBlockHardness(player, world, X, Y, Z) == 0
                && ForgeEventFactory.onPlayerInteract(player, Action.LEFT_CLICK_BLOCK, X, Y, Z, 1, world)
                    .isCanceled()
                && !player.theItemInWorldManager.tryHarvestBlock(X, Y, Z)
                && world.getBlock(X, Y, Z) == block
                && world.getBlockMetadata(X, Y, Z) == 1
                && tool.getItemDamage() == 0
                && PlayerStateModule.get(player)
                    .getHunger() == hunger,
            "Denied dig changed state for " + item.getUnlocalizedName() + " on " + block.getUnlocalizedName());
    }

    private static boolean close(float actual, float expected) {
        return Math.abs(actual - expected) < .000001f;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
