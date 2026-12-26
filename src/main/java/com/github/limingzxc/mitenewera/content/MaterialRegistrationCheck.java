package com.github.limingzxc.mitenewera.content;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.EntityInteractEvent;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.registry.GameRegistry;

/** G01-01. Native registry, serialization, chest transfers and a disposable server placement. */
public final class MaterialRegistrationCheck implements HostRuleCheck {

    private static final int X = 14, Y = 246, Z = 14;

    @Override
    public String id() {
        return "G01-01-materials";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEMetals"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player);
        player.setPosition(X + .5, Y, Z + 2.5);
        Set<Item> seen = new HashSet<>();
        R196ContentItems.register();
        verifyOffers(Items.gold_ingot);
        verifyOffers(Items.iron_ingot);
        verifyLegacyOffer(world, player, Items.gold_ingot);
        verifyLegacyOffer(world, player, Items.iron_ingot);
        verifyItem(seen, "glass_shard", new Item().getItemStackLimit(), false);
        for (String key : new String[] { "copper", "silver", "gold", "iron", "mithril", "adamantium",
            "ancient_metal" }) {
            boolean vanilla = key.equals("gold") || key.equals("iron");
            verifyItem(seen, key + "_ingot", 8, vanilla);
            verifyItem(seen, key + "_nugget", 64, key.equals("gold"));
            verifyItem(seen, key + "_chain", 8, false);
            Item item = verifyItem(seen, key + "_block", 4, vanilla);
            Block block = GameRegistry.findBlock(vanilla ? "minecraft" : MiteNewEra.MODID, key + "_block");
            require(block != null && Block.getBlockFromItem(item) == block, key + " block identity changed");
            if (!vanilla) {
                require(
                    "pickaxe".equals(block.getHarvestTool(0)) && block.getHarvestLevel(0) == 2,
                    key + " storage tool requirement changed");
            }
            verifyStorage(world, player, block, item, !key.equals("ancient_metal"));
        }
    }

    private static void verifyOffers(Item ingot) {
        for (int count = 4; count <= 7; count++) {
            MerchantRecipeList offers = new MerchantRecipeList();
            int offset = count - 4;
            EntityVillager.func_146091_a(offers, ingot, new Random(0) {

                @Override
                public int nextInt(int bound) {
                    require(bound == 4, "Ingot trade must sample four prices");
                    return offset;
                }
            }, 1F);
            require(offers.size() == 1, "Missing ingot trade");
            ItemStack payment = new ItemStack(ingot, count);
            MerchantRecipe offer = offers.canRecipeBeUsed(payment, null, 0);
            require(
                offer != null && ItemStack.areItemStacksEqual(offer.getItemToBuy(), payment)
                    && ItemStack.areItemStacksEqual(offer.getItemToSell(), new ItemStack(Items.emerald))
                    && offers.canRecipeBeUsed(new ItemStack(ingot, count - 1), null, 0) == null,
                "Wrong single-slot ingot price " + count);
        }
    }

    @SuppressWarnings("unchecked")
    private static void verifyLegacyOffer(WorldServer world, EntityPlayerMP player, Item ingot) {
        MerchantRecipe old = new MerchantRecipe(new ItemStack(ingot, 9), Items.emerald);
        old.incrementToolUses();
        old.func_82783_a(3);
        MerchantRecipeList oldOffers = new MerchantRecipeList();
        oldOffers.add(old);
        oldOffers.add(new MerchantRecipe(new ItemStack(ingot, 8), Items.emerald));
        oldOffers.add(new MerchantRecipe(new ItemStack(ingot, 9).setStackDisplayName("custom"), Items.emerald));
        oldOffers
            .add(new MerchantRecipe(new ItemStack(ingot, 9), new ItemStack(Items.apple), new ItemStack(Items.emerald)));
        oldOffers.add(new MerchantRecipe(new ItemStack(ingot, 9), Items.diamond));
        NBTTagCompound villagerData = new NBTTagCompound();
        villagerData.setInteger("Profession", 0);
        villagerData.setTag("Offers", oldOffers.getRecipiesAsTags());
        EntityVillager villager = new EntityVillager(world);
        villager.readEntityFromNBT(villagerData);
        player.setSneaking(true);
        MinecraftForge.EVENT_BUS.post(new EntityInteractEvent(player, villager));
        require(
            oldOffers.getRecipiesAsTags()
                .equals(
                    villager.getRecipes(player)
                        .getRecipiesAsTags()),
            "Sneaking interaction changed an offer");
        player.setSneaking(false);
        player.setCurrentItemOrArmor(0, null);
        EntityInteractEvent event = new EntityInteractEvent(player, villager);
        MinecraftForge.EVENT_BUS.post(event);
        old.getItemToBuy().stackSize = 8;
        require(
            oldOffers.getRecipiesAsTags()
                .equals(
                    villager.getRecipes(player)
                        .getRecipiesAsTags()),
            "Ingot migration touched unrelated offers");
        MerchantRecipe migrated = (MerchantRecipe) villager.getRecipes(player)
            .get(0);
        NBTTagCompound saved = migrated.writeToTags();
        require(
            !event.isCanceled() && migrated.getItemToBuy().stackSize == 8,
            "Unstackable nine-ingot offer was not migrated to eight");
        require(
            saved.getInteger("uses") == 1 && saved.getInteger("maxUses") == 10,
            "Migrating the saved ingot price changed trade usage");
        require(
            villager.getRecipes(player)
                .canRecipeBeUsed(new ItemStack(ingot, 8), null, 0) == migrated,
            "Migrated ingot offer cannot be completed from one capped stack");
    }

    private static Item verifyItem(Set<Item> seen, String key, int limit, boolean vanilla) throws Exception {
        Item item = R196ContentItems.requireItem(key);
        require(seen.add(item), "Shared item identity: " + key);
        if (vanilla) {
            require(GameRegistry.findItem(MiteNewEra.MODID, key) == null, "Shadowed vanilla item: " + key);
        }
        R196ContentItemsHostCheck.verifyMaterial(vanilla ? "minecraft" : MiteNewEra.MODID, key, item, limit);
        return item;
    }

    private static void verifyStorage(WorldServer world, EntityPlayer player, Block block, Item item, boolean beacon) {
        require(world.getBlock(X, Y, Z) == Blocks.air, "Metal storage fixture requires an empty sky cell");
        ItemStack stack = new ItemStack(item, 2);
        try {
            player.inventory.mainInventory[player.inventory.currentItem] = stack;
            require(
                item.onItemUse(stack, player, world, X, Y, Z, 1, .5F, 1F, .5F) && world.getBlock(X, Y, Z) == block
                    && stack.stackSize == 1,
                "Placement failed: " + item);
            require(block.isBeaconBase(world, X, Y, Z, X, Y + 1, Z) == beacon, "Beacon base mismatch: " + item);
            player.inventory.mainInventory[player.inventory.currentItem] = null;
            require(!block.canHarvestBlock(player, 0), "Empty hand can collect " + item);
            player.inventory.mainInventory[player.inventory.currentItem] = new ItemStack(Items.iron_pickaxe);
            require(block.canHarvestBlock(player, 0), "Iron pickaxe cannot collect " + item);
            for (int fortune : new int[] { 0, 3 }) {
                List<ItemStack> drops = block.getDrops(world, X, Y, Z, 0, fortune);
                require(
                    drops.size() == 1 && ItemStack.areItemStacksEqual(drops.get(0), stack),
                    "Storage drop changed item or quantity: " + item);
            }
            require(
                block.removedByPlayer(world, player, X, Y, Z, true) && world.getBlock(X, Y, Z) == Blocks.air,
                "Storage removal failed: " + item);
        } finally {
            if (world.getBlock(X, Y, Z) == block) world.setBlockToAir(X, Y, Z);
        }
    }

    private static void require(boolean condition, String failure) {
        if (!condition) throw new AssertionError(failure);
    }
}
