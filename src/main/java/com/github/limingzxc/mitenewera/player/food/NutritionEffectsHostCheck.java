package com.github.limingzxc.mitenewera.player.food;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** SURV-019 and PC-009/010. Finish food through the host and reload both effect and nutrition state. */
public final class NutritionEffectsHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B03-03-nutrition-effects";
    }

    @Override
    public void verify(HostTestContext context) throws IOException {
        World world = context.getWorld();
        require(world instanceof WorldServer && FoodStatsBridge.isEnabled(), "Expected server metabolism");
        verifyThresholds(world);
        verifyRejections(world);
        verifyMerge(world, 0, 150, 0, 149);
        verifyMerge(world, 0, 80, 0, 99);
        verifyMerge(world, 1, 20, 1, 19);
    }

    private static void verifyThresholds(World world) throws IOException {
        // Allow for 31 survival decays before the final bite and one decay after it.
        Eater medium = new Eater(world, 91231, 1);
        medium.start(Items.apple);
        medium.tick(32);
        medium.expectStores(3, 3, 95999, 2);
        medium.expectEffect(Potion.confusion, 2, 399);
        require(medium.applications == 1 && !medium.isPotionActive(Potion.poison), "Medium received poison");

        Eater heavy = new Eater(world, 139231, 2);
        ItemStack apples = heavy.start(Items.apple);
        heavy.tick(31);
        heavy.expectStores(1, 2, 139200, 2);
        require(heavy.isUsingItem() && apples.stackSize == 2 && heavy.applications == 0, "Premature intake");
        heavy.onUpdate();
        require(!heavy.isUsingItem() && apples.stackSize == 1 && heavy.applications == 2, "Expected one intake");
        heavy.expectStores(2, 3, 143999, 3);
        // EntityPlayer finishes use before EntityLivingBase advances the newly added 400/100 tick effects.
        heavy.expectEffect(Potion.confusion, 3, 399);
        heavy.expectEffect(Potion.poison, 0, 99);
        require(heavy.getHealth() == heavy.getMaxHealth() - 1, "First poison tick must damage exactly once");
        apples.onFoodEaten(world, heavy);
        require(apples.stackSize == 1 && heavy.applications == 2, "Repeated finish applied the effects again");
        heavy.expectStores(2, 3, 143999, 3);

        Eater loaded = reload(heavy);
        loaded.expectStores(2, 3, 143999, 3);
        loaded.expectEffect(Potion.confusion, 3, 399);
        loaded.expectEffect(Potion.poison, 0, 99);
        ItemStack held = loaded.getCurrentEquippedItem();
        require(held != null && held.getItem() == Items.apple && held.stackSize == 1, "Incorrect saved stack");
        held.useItemRightClick(world, loaded);
        require(!loaded.isUsingItem() && held.stackSize == 1, "Restored confusion must block eating");
        loaded.onUpdate();
        loaded.expectStores(2, 3, 143998, 3);
        loaded.expectEffect(Potion.confusion, 3, 398);
        loaded.expectEffect(Potion.poison, 0, 98);
    }

    private static void verifyRejections(World world) {
        Eater stopped = new Eater(world, 139231, 2);
        ItemStack apples = stopped.start(Items.apple);
        stopped.tick(31);
        stopped.stopUsingItem();
        apples.onFoodEaten(world, stopped);
        stopped.expectStores(1, 2, 139200, 2);
        require(stopped.applications == 0 && apples.stackSize == 2, "Interrupted intake committed effects");

        Eater noSugar = new Eater(world, 150000, 3);
        ItemStack bread = noSugar.start(Items.bread);
        noSugar.tick(32);
        noSugar.expectStores(6, 4, 149968, 3);
        require(bread.stackSize == 1 && noSugar.applications == 0, "Sugar-free bread triggered effects");
    }

    private static void verifyMerge(World world, int amplifier, int duration, int expectedLevel, int expectedTicks) {
        Eater player = new Eater(world, 139231, 2);
        player.start(Items.apple);
        player.tick(31);
        player.addPotionEffect(new PotionEffect(Potion.poison.id, duration, amplifier));
        player.onUpdate();
        player.expectStores(2, 3, 143999, 3);
        player.expectEffect(Potion.poison, expectedLevel, expectedTicks);
        player.expectEffect(Potion.confusion, 3, 399);
    }

    private static Eater reload(Eater original) throws IOException {
        NBTTagCompound data = new NBTTagCompound();
        original.writeToNBT(data);
        require(
            data.getTagList("ActiveEffects", 10)
                .tagCount() == 2,
            "Missing vanilla ActiveEffects");
        File file = File.createTempFile("mne-food-effects-", ".dat", new File("."));
        try {
            try (FileOutputStream output = new FileOutputStream(file)) {
                CompressedStreamTools.writeCompressed(data, output);
            }
            Eater loaded = new Eater(original.worldObj, original.getGameProfile());
            try (FileInputStream input = new FileInputStream(file)) {
                loaded.readFromNBT(CompressedStreamTools.readCompressed(input));
            }
            return loaded;
        } finally {
            if (!file.delete()) throw new IOException("Could not remove fixture save " + file);
        }
    }

    private static final class Eater extends EntityPlayer {

        private int applications;

        Eater(World world, GameProfile profile) {
            super(world, profile);
            setPosition(6.5, 250, 6.5);
            setHealth(getMaxHealth());
        }

        Eater(World world, int resistance, int tier) {
            this(world, new GameProfile(UUID.randomUUID(), "MNENutrition"));
            PlayerState state = PlayerStateModule.getOrCreate(this);
            state.setFoodState(1, 2, 0, 0, 0, 0);
            state.setInsulinResistance(resistance, tier);
        }

        ItemStack start(Item food) {
            ItemStack pair = new ItemStack(food, 2);
            inventory.setInventorySlotContents(inventory.currentItem, pair);
            pair.useItemRightClick(worldObj, this);
            require(isUsingItem(), "Expected food use to begin");
            return pair;
        }

        void tick(int count) {
            for (int i = 0; i < count; ++i) onUpdate();
        }

        void expectStores(int satiation, int nutrition, int resistance, int tier) {
            PlayerState state = PlayerStateModule.get(this);
            require(state.getSatiation() == satiation && state.getNutrition() == nutrition, "Wrong food gain");
            require(
                state.getInsulinResistance() == resistance && state.getResistanceTier() == tier,
                "Expected resistance " + resistance + " at tier " + tier);
        }

        void expectEffect(Potion potion, int amplifier, int duration) {
            PotionEffect effect = getActivePotionEffect(potion);
            require(
                effect != null && effect.getAmplifier() == amplifier && effect.getDuration() == duration,
                "Expected potion " + potion.id + " amplifier " + amplifier + " duration " + duration);
        }

        @Override
        public void addPotionEffect(PotionEffect effect) {
            ++applications;
            super.addPotionEffect(effect);
        }

        @Override
        public void onLivingUpdate() {
            // Keep this unconnected player stationary. EntityPlayer.onUpdate still runs food and effect ticks.
        }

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
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
