package com.github.limingzxc.mitenewera.player.food;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerUseItemEvent;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Exercise the same right-click, Forge event, player countdown and consumption code used in a world. */
public final class RepresentativeFoodHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B04-02-representative-food";
    }

    @Override
    public void verify(HostTestContext context) {
        EntityPlayer player = stationaryPlayer(context);
        verifyAppleAndBread(player, PlayerStateModule.getOrCreate(player));
    }

    private static EntityPlayer stationaryPlayer(HostTestContext context) {
        require(FoodStatsBridge.isEnabled(), "Food intake checks need the metabolism bridge");
        require(context.getWorld() instanceof WorldServer, "Expected a server world");
        EntityPlayer player = new EntityPlayer(context.getWorld(), new GameProfile(UUID.randomUUID(), "MNEFoodUse")) {

            @Override
            public void addChatMessage(IChatComponent message) {}

            @Override
            public boolean canCommandSenderUseCommand(int permissionLevel, String command) {
                return false;
            }

            @Override
            public ChunkCoordinates getPlayerCoordinates() {
                return new ChunkCoordinates(6, 250, 6);
            }

            @Override
            public void onLivingUpdate() {
                // Keep this test player stationary. EntityPlayer.onUpdate still runs use and metabolism.
            }
        };
        player.setPosition(6.5, 250, 6.5);
        player.setHealth(player.getMaxHealth());
        return player;
    }

    private static void verifyAppleAndBread(EntityPlayer player, PlayerState state) {
        state.setFoodState(1, 2, 0, 0, 0, 0);
        state.setLongTermNutrition(1000, 1000, 1000);
        ItemStack apple = new ItemStack(Items.apple, 2);
        start(player, apple, true);
        ticks(player, 31);
        require(player.isUsingItem() && apple.stackSize == 2 && state.getSatiation() == 1, "Early food award");
        player.onUpdate();
        require(!player.isUsingItem() && apple.stackSize == 1, "Apple must finish once after 32 ticks");
        require(state.getSatiation() == 3 && state.getNutrition() == 3, "Apple did not grant S+2 N+1");
        require(
            state.getProtein() == 968 && state.getEssentialFat() == 968
                && state.getPhytonutrients() == 8968
                && state.getInsulinResistance() == 4799,
            "Expected 32 nutrient decays and a single apple intake before the last decay");
        require(
            player.getFoodStats()
                .getFoodLevel() == 3
                && player.getFoodStats()
                    .getSaturationLevel() == 3.0F,
            "FoodStats projection does not match the owned stores");
        NBTTagCompound before = state.toNBT();
        apple.onFoodEaten(player.worldObj, player);
        require(apple.stackSize == 1 && before.equals(state.toNBT()), "Repeated finish granted a second intake");

        ItemStack bread = new ItemStack(Items.bread);
        start(player, bread, true);
        ticks(player, 32);
        require(bread.stackSize == 0 && player.getCurrentEquippedItem() == null, "Last bread left a ghost item");
        require(state.getSatiation() == 6 && state.getNutrition() == 5, "Bread did not cap S and grant N+2");
        start(player, apple, false);
        require(apple.stackSize == 1, "Full satiation must reject before consumption");
        verifyInterruptions(player, state);
        verifyCreativeAndSugar(player, state);
        verifyVanilla(player, state, new ItemStack(Items.apple, 2), 4);
    }

    public static final class CookedBeef implements HostRuleCheck {

        @Override
        public String id() {
            return "B04-03-cooked-beef";
        }

        @Override
        public void verify(HostTestContext context) {
            EntityPlayer player = stationaryPlayer(context);
            PlayerState state = PlayerStateModule.getOrCreate(player);
            // SURV-002/004: level 35 gives room to distinguish +10/+10 from a capped or vanilla gain.
            state.changeExperience(6650, false, player.getHealth());
            player.setHealth(player.getMaxHealth());
            state.setFoodState(1, 2, 0, 0, 0, 0);
            state.setLongTermNutrition(1000, 1000, 1000);
            ItemStack beef = new ItemStack(Items.cooked_beef, 2);
            start(player, beef, true);
            ticks(player, 31);
            require(
                player.isUsingItem() && beef.stackSize == 2
                    && state.getSatiation() == 1
                    && state.getNutrition() == 2
                    && state.getProtein() == 969,
                "Cooked beef was awarded before the final tick");
            player.onUpdate();
            require(
                !player.isUsingItem() && player.getCurrentEquippedItem() == beef
                    && beef.stackSize == 1
                    && state.getSatiation() == 11
                    && state.getNutrition() == 12,
                "Expected a single cooked beef and S+10 N+10");
            require(
                state.getProtein() == 80968 && state.getEssentialFat() == 968
                    && state.getPhytonutrients() == 968
                    && state.getInsulinResistance() == 0,
                "Expected 80000 protein only and 32 nutrient decays");
            require(
                player.getFoodStats()
                    .getFoodLevel() == 11
                    && player.getFoodStats()
                        .getSaturationLevel() == 12.0F,
                "Cooked beef left a second FoodStats reward");
            NBTTagCompound before = state.toNBT();
            beef.onFoodEaten(player.worldObj, player);
            require(beef.stackSize == 1 && before.equals(state.toNBT()), "Replayed beef finish changed intake");
            verifyDeficiency(player, state, beef);

            player.capabilities.isCreativeMode = true;
            state.setFoodState(1, 2, 0, 0, 0, 0);
            state.setLongTermNutrition(90000, 1000, 1000);
            ItemStack creative = new ItemStack(Items.cooked_beef);
            start(player, creative, true);
            ticks(player, 32);
            require(
                creative.stackSize == 1 && state.getSatiation() == 11
                    && state.getNutrition() == 12
                    && state.getProtein() == 160000
                    && state.getEssentialFat() == 1000,
                "Creative beef intake must cap protein without consumption or decay");
            player.capabilities.isCreativeMode = false;
            verifyVanilla(player, state, new ItemStack(Items.cooked_beef, 2), 8);
        }

        private static void verifyDeficiency(EntityPlayer player, PlayerState state, ItemStack beef) {
            state.setFoodState(20, 1, 0, 0, 0, 0);
            start(player, beef, false);
            state.setFoodState(20, 20, 0, 0, 0, 0);
            start(player, beef, false);
            state.setLongTermNutrition(0, 1000, 1000);
            player.addPotionEffect(new PotionEffect(Potion.confusion.id, 60, 1));
            start(player, beef, false);
            player.removePotionEffect(Potion.confusion.id);

            start(player, beef, true);
            ticks(player, 31);
            player.stopUsingItem();
            beef.onFoodEaten(player.worldObj, player);
            require(beef.stackSize == 1 && state.getProtein() == 0, "Cancelled beef use granted protein");
            start(player, beef, true);
            ticks(player, 31);
            ItemStack replacement = new ItemStack(Items.apple);
            player.inventory.setInventorySlotContents(player.inventory.currentItem, replacement);
            player.onUpdate();
            require(
                !player.isUsingItem() && player.getCurrentEquippedItem() == replacement
                    && replacement.stackSize == 1
                    && beef.stackSize == 1
                    && state.getProtein() == 0,
                "Swapping food on the last tick committed an intake");
            start(player, beef, true);
            ticks(player, 31);
            state.setLongTermNutrition(500, 1000, 1000);
            player.onUpdate();
            require(
                !player.isUsingItem() && beef.stackSize == 1 && state.getProtein() == 499,
                "Resolved protein deficiency did not revoke full-store admission");

            state.setLongTermNutrition(0, 1000, 1000);
            start(player, beef, true);
            ticks(player, 32);
            require(
                beef.stackSize == 0 && player.getCurrentEquippedItem() == null
                    && state.getSatiation() == 20
                    && state.getNutrition() == 20
                    && state.getProtein() == 79999,
                "At full S/N the deficient player must still receive 80000 protein before the final decay");
        }
    }

    public static final class WheatSeeds implements HostRuleCheck {

        @Override
        public String id() {
            return "B04-05-wheat-seeds";
        }

        @Override
        public void verify(HostTestContext context) {
            EntityPlayer player = stationaryPlayer(context);
            PlayerState state = PlayerStateModule.getOrCreate(player);
            state.setFoodState(1, 2, 0, 0, 0, 0);
            state.setLongTermNutrition(1000, 1000, 1000);
            ItemStack seeds = new ItemStack(Items.wheat_seeds, 2);
            verifyInert(player, state, new ItemStack(Items.pumpkin_seeds, 2));
            String previous = System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            try {
                verifyInert(player, state, seeds);
            } finally {
                if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
                else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
            }
            require(
                seeds.getItemUseAction() == EnumAction.eat && seeds.getMaxItemUseDuration() == 32,
                "Wheat seeds must advertise a 32-tick eating action");
            start(player, seeds, true);
            ticks(player, 31);
            player.stopUsingItem();
            seeds.onFoodEaten(player.worldObj, player);
            require(
                !player.isUsingItem() && seeds.stackSize == 2
                    && state.getSatiation() == 1
                    && state.getNutrition() == 2
                    && state.getEssentialFat() == 969,
                "Cancelled wheat seeds granted an intake");

            state.setLongTermNutrition(1000, 1000, 1000);
            start(player, seeds, true);
            ticks(player, 31);
            require(
                player.isUsingItem() && seeds.stackSize == 2
                    && state.getSatiation() == 1
                    && state.getEssentialFat() == 969,
                "Wheat seeds completed before tick 32");
            player.onUpdate();
            require(
                !player.isUsingItem() && seeds.stackSize == 1
                    && state.getSatiation() == 2
                    && state.getNutrition() == 2
                    && state.getProtein() == 968
                    && state.getEssentialFat() == 2968
                    && state.getPhytonutrients() == 968
                    && state.getInsulinResistance() == 0,
                "Expected one seed, S+1 N+0 and 2000 extra essential fat after 32 decays");
            NBTTagCompound before = state.toNBT();
            seeds.onFoodEaten(player.worldObj, player);
            require(seeds.stackSize == 1 && before.equals(state.toNBT()), "Replayed wheat seed finish");

            verifyPlanting(player, state);
            state.setFoodState(6, 6, 0, 0, 0, 0);
            state.setLongTermNutrition(1000, 0, 1000);
            start(player, seeds, false);
            require(seeds.stackSize == 1 && state.getEssentialFat() == 0, "Fat deficiency bypassed full S/N");
        }

        private static void verifyInert(EntityPlayer player, PlayerState state, ItemStack stack) {
            NBTTagCompound before = state.toNBT();
            start(player, stack, false);
            stack.onFoodEaten(player.worldObj, player);
            require(
                stack.getItemUseAction() == EnumAction.none && stack.getMaxItemUseDuration() == 0
                    && stack.stackSize == 2
                    && before.equals(state.toNBT()),
                "Unexpected food behavior for " + stack);
        }

        private static void verifyPlanting(EntityPlayer player, PlayerState state) {
            WorldServer world = (WorldServer) player.worldObj;
            int x = 8;
            int y = 249;
            int z = 6;
            require(
                world.getBlock(x, y, z) == Blocks.air && world.getBlock(x, y + 1, z) == Blocks.air,
                "Seed fixture requires two empty cells");
            try {
                require(world.setBlock(x, y, z, Blocks.farmland, 7, 3), "Cannot prepare farmland");
                ItemStack stack = new ItemStack(Items.wheat_seeds, 2);
                player.inventory.setInventorySlotContents(player.inventory.currentItem, stack);
                NBTTagCompound before = state.toNBT();
                require(stack.tryPlaceItemIntoWorld(player, world, x, y, z, 1, .5F, 1F, .5F), "Planting failed");
                require(
                    world.getBlock(x, y + 1, z) == Blocks.wheat && stack.stackSize == 1
                        && !player.isUsingItem()
                        && before.equals(state.toNBT()),
                    "Planting should use one seed without also eating it");
            } finally {
                world.setBlockToAir(x, y + 1, z);
                world.setBlockToAir(x, y, z);
            }
        }
    }

    public static final class MushroomStew implements HostRuleCheck {

        private static final int HAND = 7;

        @Override
        public String id() {
            return "B04-07-mushroom-stew";
        }

        @Override
        public void verify(HostTestContext context) {
            EntityPlayer player = stationaryPlayer(context);
            player.inventory.currentItem = HAND;
            for (int slot = 0; slot < player.inventory.mainInventory.length; slot++) {
                if (slot != HAND) player.inventory.setInventorySlotContents(slot, new ItemStack(Items.stick, 64));
            }
            player.captureDrops = true;
            PlayerState state = PlayerStateModule.getOrCreate(player);
            ItemStack stew = new ItemStack(Items.mushroom_stew);
            state.setFoodState(1, 1, 0, 0, 0, 0);
            state.setLongTermNutrition(1000, 1000, 1000);
            start(player, stew, true);
            ticks(player, 31);
            require(player.isUsingItem() && stew.stackSize == 1, "Early stew completion");
            stores(state, 1, 1, 969);
            inventory(player, false);

            StewFinish trace = new StewFinish(player);
            MinecraftForge.EVENT_BUS.register(trace);
            try {
                player.onUpdate();
            } finally {
                MinecraftForge.EVENT_BUS.unregister(trace);
            }
            require(trace.finishes == 1 && !player.isUsingItem() && stew.stackSize == 0, "Expected one stew finish");
            stores(state, 3, 5, 968);
            require(
                player.getFoodStats()
                    .getFoodLevel() == 3
                    && player.getFoodStats()
                        .getSaturationLevel() == 5.0F,
                "Expected a single stew projection");
            inventory(player, true);
            NBTTagCompound before = state.toNBT();
            require(
                stew.onFoodEaten(player.worldObj, player) == stew && stew.stackSize == 0
                    && before.equals(state.toNBT()),
                "Replayed stew finish produced a second bowl or intake");
            inventory(player, true);

            interrupted(player, state);
            player.capabilities.isCreativeMode = true;
            state.setFoodState(1, 1, 0, 0, 0, 0);
            state.setLongTermNutrition(1000, 1000, 1000);
            ItemStack creative = new ItemStack(Items.mushroom_stew);
            start(player, creative, true);
            ticks(player, 32);
            require(!player.isUsingItem() && player.getHeldItem() == creative, "Creative stew was replaced");
            inventory(player, false);
            stores(state, 3, 5, 1000);
            player.capabilities.isCreativeMode = false;
            vanilla(player, state);
        }

        private static void interrupted(EntityPlayer player, PlayerState state) {
            state.setFoodState(1, 1, 0, 0, 0, 0);
            state.setLongTermNutrition(1000, 1000, 1000);
            ItemStack stew = new ItemStack(Items.mushroom_stew);
            start(player, stew, true);
            ticks(player, 31);
            player.stopUsingItem();
            require(!player.isUsingItem() && stew.onFoodEaten(player.worldObj, player) == stew, "Bowl after stop");
            inventory(player, false);
            stores(state, 1, 1, 969);

            start(player, stew, true);
            ticks(player, 31);
            ItemStack replacement = stew.copy();
            player.inventory.setInventorySlotContents(HAND, replacement);
            player.onUpdate();
            require(
                !player.isUsingItem() && player.getHeldItem() == replacement
                    && stew.onFoodEaten(player.worldObj, player) == stew
                    && stew.stackSize == 1,
                "Equal replacement inherited the stew session");
            inventory(player, false);
            stores(state, 1, 1, 937);

            start(player, replacement, true);
            ticks(player, 31);
            state.setFoodState(6, 1, 0, 0, 0, 0);
            player.onUpdate();
            require(!player.isUsingItem() && player.getHeldItem() == replacement, "Stew bypassed full satiation");
            inventory(player, false);
            stores(state, 6, 1, 905);
            start(player, replacement, false);
        }

        private static void stores(PlayerState state, int satiation, int nutrition, int stock) {
            require(
                state.getSatiation() == satiation && state.getNutrition() == nutrition
                    && state.getInsulinResistance() == 0
                    && state.getProtein() == stock
                    && state.getEssentialFat() == stock
                    && state.getPhytonutrients() == stock,
                "Wrong stew intake or decay at expected stock " + stock);
        }

        private static void inventory(EntityPlayer player, boolean bowl) {
            require(
                player.inventory.currentItem == HAND && player.inventory.getItemStack() == null
                    && player.capturedDrops.isEmpty(),
                "Stew changed selection, cursor or drops");
            for (int slot = 0; slot < player.inventory.mainInventory.length; slot++) {
                ItemStack expected = slot == HAND ? new ItemStack(bowl ? Items.bowl : Items.mushroom_stew)
                    : new ItemStack(Items.stick, 64);
                require(
                    ItemStack.areItemStacksEqual(player.inventory.getStackInSlot(slot), expected),
                    "Unexpected stew inventory in slot " + slot);
            }
        }

        private static void vanilla(EntityPlayer player, PlayerState state) {
            String previous = System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            try {
                NBTTagCompound before = state.toNBT();
                int level = player.getFoodStats()
                    .getFoodLevel();
                ItemStack stew = new ItemStack(Items.mushroom_stew);
                start(player, stew, true);
                ticks(player, 32);
                require(
                    !player.isUsingItem() && stew.stackSize == 0
                        && player.getFoodStats()
                            .getFoodLevel() == level + 6
                        && before.equals(state.toNBT()),
                    "Bridge off did not restore vanilla stew");
                inventory(player, true);
            } finally {
                if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
                else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
            }
        }
    }

    /** Observe the native fields before the same tick's metabolism projection can mask an extra vanilla gain. */
    public static final class StewFinish {

        private final EntityPlayer player;
        private int finishes;

        StewFinish(EntityPlayer player) {
            this.player = player;
        }

        @SubscribeEvent
        public void finish(PlayerUseItemEvent.Finish event) {
            if (event.entityPlayer != player) return;
            finishes++;
            require(
                ItemStack.areItemStacksEqual(event.result, new ItemStack(Items.bowl)) && player.getFoodStats()
                    .getFoodLevel() == 1
                    && player.getFoodStats()
                        .getSaturationLevel() == 1.0F,
                "Expected one returned bowl and no native food gain before projection");
        }
    }

    private static void verifyInterruptions(EntityPlayer player, PlayerState state) {
        state.setFoodState(1, 2, 0, 0, 0, 0);
        ItemStack apple = new ItemStack(Items.apple, 2);
        start(player, apple, true);
        ticks(player, 31);
        player.stopUsingItem();
        apple.onFoodEaten(player.worldObj, player);
        require(!player.isUsingItem() && apple.stackSize == 2, "Interrupted use consumed an item");

        start(player, apple, true);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, apple.copy());
        player.onUpdate();
        require(!player.isUsingItem() && apple.stackSize == 2, "An equal replacement retained the session");
        start(player, apple, true);
        ticks(player, 31);
        apple.setTagCompound(new NBTTagCompound());
        apple.getTagCompound()
            .setInteger("changed", 1);
        player.onUpdate();
        require(!player.isUsingItem() && apple.stackSize == 2, "Changed NBT was not rejected at completion");
        start(player, apple, true);
        player.addPotionEffect(new PotionEffect(Potion.confusion.id, 60, 1));
        player.onUpdate();
        start(player, apple, false);
        require(
            apple.stackSize == 2 && state.getSatiation() == 1 && state.getNutrition() == 2,
            "Rejected action must neither consume nor refill");
        player.removePotionEffect(Potion.confusion.id);
    }

    private static void verifyCreativeAndSugar(EntityPlayer player, PlayerState state) {
        player.capabilities.isCreativeMode = true;
        state.setFoodState(1, 2, 0, 0, 0, 0);
        state.setInsulinResistance(95000, 1);
        ItemStack apple = new ItemStack(Items.apple);
        start(player, apple, true);
        ticks(player, 32);
        require(apple.stackSize == 1 && state.getSatiation() == 3, "Creative intake or old tier gain incorrect");
        require(
            state.getInsulinResistance() == 99800 && state.getResistanceTier() == 2
                && player.isPotionActive(Potion.confusion)
                && player.getActivePotionEffect(Potion.confusion)
                    .getAmplifier() == 2,
            "Apple did not cross into medium resistance and apply its effect");
        player.removePotionEffect(Potion.confusion.id);
        player.capabilities.isCreativeMode = false;
    }

    private static void verifyVanilla(EntityPlayer player, PlayerState state, ItemStack food, int gain) {
        String previous = System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
        try {
            NBTTagCompound before = state.toNBT();
            int foodLevel = player.getFoodStats()
                .getFoodLevel();
            food.onFoodEaten(player.worldObj, player);
            require(
                food.stackSize == 1 && player.getFoodStats()
                    .getFoodLevel() == foodLevel + gain && before.equals(state.toNBT()),
                "Disabling the bridge did not restore vanilla intake for " + food);
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
        }
    }

    private static void start(EntityPlayer player, ItemStack stack, boolean expected) {
        player.inventory.setInventorySlotContents(player.inventory.currentItem, stack);
        stack.useItemRightClick(player.worldObj, player);
        require(player.isUsingItem() == expected, "Unexpected use admission for " + stack);
    }

    private static void ticks(EntityPlayer player, int count) {
        for (int i = 0; i < count; i++) player.onUpdate();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
