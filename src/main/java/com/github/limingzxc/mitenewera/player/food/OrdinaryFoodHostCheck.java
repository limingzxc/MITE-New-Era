package com.github.limingzxc.mitenewera.player.food;

import java.util.UUID;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerUseItemEvent;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.handshake.NetworkDispatcher;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

/** Actual right click, player update, Forge events, food projection and sprint requests. No socket or login. */
public final class OrdinaryFoodHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B04-09-ordinary-food-use";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        require(FoodStatsBridge.isEnabled() && context.getWorld() instanceof WorldServer, "Expected opted-in server");
        Fixture fixture = new Fixture((WorldServer) context.getWorld());
        MinecraftForge.EVENT_BUS.register(fixture);
        String previous = System.getProperty(FoodStatsBridge.ENABLE_PROPERTY);
        try {
            fixture.restoreEnergy();
            fixture.earlyMeals();
            fixture.boundaries();
            fixture.interruptions();
            fixture.underwater((WorldServer) context.getWorld());
            fixture.controls();
        } finally {
            if (previous == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previous);
            MinecraftForge.EVENT_BUS.unregister(fixture);
            fixture.channel.finish();
        }
    }

    public static final class Fixture {

        private final EntityPlayerMP player;
        private final PlayerState state;
        private final PlayerState client = PlayerState.createNewPlayer();
        private final EmbeddedChannel channel;
        private final NetHandlerPlayServer handler;
        private int snapshots;
        private int finishes;
        private int useTicks;
        private int vanillaFood;
        private float vanillaSaturation;
        private boolean fillAtLastTick;
        private boolean cancelStart;
        private boolean cancelTick;

        private Fixture(WorldServer world) {
            MinecraftServer server = MinecraftServer.getServer();
            player = new EntityPlayerMP(
                server,
                world,
                new GameProfile(UUID.randomUUID(), "MNEOrdinaryFood"),
                new ItemInWorldManager(world));
            player.noClip = true;
            player.setPosition(16, 120, 16);
            state = PlayerStateModule.get(player);
            NetworkManager network = new NetworkManager(false);
            channel = new EmbeddedChannel(network);
            handler = new NetHandlerPlayServer(server, network, player) {

                @Override
                public void sendPacket(Packet packet) {
                    // No connected client for vanilla traffic. FML snapshots use the dispatcher below.
                }
            };
            channel.attr(NetworkDispatcher.FML_DISPATCHER)
                .set(new NetworkDispatcher(network, server.getConfigurationManager()) {

                    @Override
                    public void sendProxy(FMLProxyPacket packet) {
                        ByteBuf payload = packet.payload();
                        try {
                            require(payload.readByte() == 0, "Expected the A03 state discriminator");
                            PlayerStateSyncMessage incoming = new PlayerStateSyncMessage();
                            incoming.fromBytes(payload);
                            require(
                                incoming.targets(Fixture.this.player.getEntityId(), Fixture.this.player.dimension),
                                "Wrong snapshot target");
                            client.applySnapshot(incoming.getState());
                            snapshots++;
                        } finally {
                            payload.release();
                        }
                    }
                });
        }

        @SubscribeEvent
        public void start(PlayerUseItemEvent.Start event) {
            if (event.entityPlayer == player && cancelStart) event.setCanceled(true);
        }

        @SubscribeEvent
        public void tick(PlayerUseItemEvent.Tick event) {
            if (event.entityPlayer != player) return;
            useTicks++;
            if (fillAtLastTick && useTicks == 32) state.setFoodState(6, 6, 0, 0, 0, 0);
            if (cancelTick) event.setCanceled(true);
        }

        @SubscribeEvent
        public void finish(PlayerUseItemEvent.Finish event) {
            if (event.entityPlayer != player) return;
            finishes++;
            // Sample before the later B07 projection can mask an accidental vanilla addStats.
            vanillaFood = player.getFoodStats()
                .getFoodLevel();
            vanillaSaturation = player.getFoodStats()
                .getSaturationLevel();
        }

        private ItemStack prepare(Item item, int count, int satiation, int nutrition) {
            player.clearItemInUse();
            player.setSprinting(false);
            player.removePotionEffect(Potion.confusion.id);
            player.capabilities.isCreativeMode = false;
            player.inventory.currentItem = 0;
            ItemStack stack = new ItemStack(item, count);
            player.inventory.setInventorySlotContents(0, stack);
            state.setLongTermNutrition(1000, 2000, 3000);
            state.setInsulinResistance(0, 0);
            state.setFoodState(satiation, nutrition, 0, 0, 0, 0);
            snapshots = finishes = useTicks = 0;
            fillAtLastTick = cancelStart = cancelTick = false;
            return stack;
        }

        private void earlyMeals() {
            for (Item item : new Item[] { EarlyContent.LAMB, EarlyContent.COOKED_LAMB }) {
                prepare(item, 1, 0, 0);
                click(true);
                update(32);
                int expected = item == EarlyContent.LAMB ? 3 : 6;
                require(
                    player.getHeldItem() == null && state.getSatiation() == expected
                        && state.getNutrition() == expected
                        && state.getProtein() == 968 + 8000 * expected,
                    "Lamb chop meal");
            }
            ItemStack seeds = prepare(Items.wheat_seeds, 2, 0, 0);
            click(true);
            update(31);
            require(seeds.stackSize == 2 && state.getSatiation() == 0, "Seed consumed before use completed");
            update(1);
            require(
                seeds.stackSize == 1 && state.getSatiation() == 1
                    && state.getNutrition() == 0
                    && state.getEssentialFat() == 3968
                    && finishes == 1,
                "Seed must grant one supplement");
            ItemStack beef = prepare(Items.beef, 2, 0, 0);
            click(true);
            update(32);
            require(
                beef.stackSize == 1 && state.getSatiation() == 5
                    && state.getNutrition() == 5
                    && state.getProtein() == 40968,
                "Raw beef nutrition");
            prepare(Items.cooked_beef, 1, 0, 0);
            click(true);
            update(32);
            require(
                player.getHeldItem() == null && state.getSatiation() == 6
                    && state.getNutrition() == 6
                    && state.getProtein() == 80968,
                "Steak supplements must use nominal nutrition");
            ItemStack soup = prepare(Items.mushroom_stew, 2, 0, 0);
            player.inventory.setInventorySlotContents(1, null);
            click(true);
            update(32);
            require(
                soup.stackSize == 1 && player.getHeldItem() == soup
                    && state.getSatiation() == 2
                    && state.getNutrition() == 4
                    && player.inventory.getStackInSlot(1) != null
                    && player.inventory.getStackInSlot(1)
                        .getItem() == Items.bowl
                    && player.inventory.getStackInSlot(1).stackSize == 1,
                "Stacked stew must return exactly one bowl");
            require(
                soup.onFoodEaten(player.worldObj, player) == soup && soup.stackSize == 1
                    && player.inventory.getStackInSlot(1).stackSize == 1,
                "Duplicate finish returned a bowl");
            click(true);
            update(32);
            require(
                player.getHeldItem() != null && player.getHeldItem()
                    .getItem() == Items.bowl && player.getHeldItem().stackSize == 1 && finishes == 2,
                "Last soup must become the second bowl");
            player.inventory.setInventorySlotContents(1, null);
        }

        private void click(boolean expected) {
            player.theItemInWorldManager.tryUseItem(player, player.worldObj, player.getCurrentEquippedItem());
            require(player.isUsingItem() == expected, "Unexpected use state after real right click");
        }

        private void update(int count) {
            for (int tick = 0; tick < count; tick++) {
                player.setPosition(16, 120, 16);
                player.motionX = player.motionY = player.motionZ = 0;
                player.onUpdateEntity();
            }
        }

        private void sprint(boolean expected) throws Exception {
            PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
            try {
                buffer.writeInt(player.getEntityId())
                    .writeByte(4)
                    .writeInt(0);
                C0BPacketEntityAction request = new C0BPacketEntityAction();
                request.readPacketData(buffer);
                handler.processEntityAction(request);
                require(player.isSprinting() == expected, "Unexpected C0B sprint gate");
            } finally {
                buffer.release();
            }
        }

        private void restoreEnergy() throws Exception {
            ItemStack apple = prepare(Items.apple, 2, 0, 0);
            require(!state.hasFoodEnergy() && !client.hasFoodEnergy(), "Start empty on both sides");
            sprint(false);
            click(true);
            update(31);
            require(useTicks == 31 && finishes == 0 && apple.stackSize == 2, "Early apple consumption");
            require(!state.hasFoodEnergy() && state.getInsulinResistance() == 0 && snapshots == 0, "Early reward");
            apple.onFoodEaten(player.worldObj, player);
            require(apple.stackSize == 2 && !state.hasFoodEnergy(), "Forged early finish granted food");
            update(1);
            require(!player.isUsingItem() && useTicks == 32 && finishes == 1 && apple.stackSize == 1, "Use count");
            require(vanillaFood == 0 && vanillaSaturation == 0, "Vanilla gains leaked before projection");
            require(state.getSatiation() == 2 && state.getNutrition() == 1 && state.hasFoodEnergy(), "Apple S/N");
            require(
                state.getProtein() == 968 && state.getEssentialFat() == 1968
                    && state.getPhytonutrients() == 10968
                    && state.getInsulinResistance() == 4799,
                "Expected one apple supplement and 32 B07 updates");
            require(
                snapshots == 1 && client.usesServerFoodEnergy()
                    && client.hasFoodEnergy()
                    && client.getSatiation() == 2
                    && client.getNutrition() == 1
                    && client.getInsulinResistance() == 4800
                    && client.getPhytonutrients() == 10969,
                "Expected a single complete snapshot before this tick's decay");
            require(
                player.getFoodStats()
                    .getFoodLevel() == 2
                    && player.getFoodStats()
                        .getSaturationLevel() == 1,
                "Expected the B07 projection");
            sprint(true);
            NBTTagCompound before = state.toNBT();
            apple.onFoodEaten(player.worldObj, player);
            require(before.equals(state.toNBT()) && apple.stackSize == 1 && snapshots == 1, "Replayed finish");

            ItemStack bread = prepare(Items.bread, 1, 0, 0);
            sprint(false);
            click(true);
            update(32);
            require(bread.stackSize == 0 && player.getCurrentEquippedItem() == null, "Last bread was not removed");
            require(state.getSatiation() == 6 && state.getNutrition() == 2 && finishes == 1, "Bread capacity");
            require(state.getInsulinResistance() == 0 && state.getPhytonutrients() == 2968, "Bread tags");
            require(snapshots == 1 && client.getSatiation() == 6 && client.getNutrition() == 2, "Bread snapshot");
            sprint(true);
        }

        private void boundaries() {
            ItemStack oversized = prepare(Items.apple, 1, 0, 0);
            oversized.stackSize = oversized.getMaxStackSize() + 1;
            click(false);
            require(oversized.stackSize == oversized.getMaxStackSize() + 1, "Rejection mutated oversized stack");
            prepare(Items.apple, 2, 6, 6);
            click(false);
            state.setLongTermNutrition(100, 100, 0);
            click(true);
            update(32);
            require(state.getPhytonutrients() == 7999 && state.getSatiation() == 6, "Deficiency exception");
            require(snapshots == 1 && client.getPhytonutrients() == 8000, "Missing same-energy snapshot");
            prepare(Items.bread, 2, 6, 1);
            click(false);
            state.setFoodState(6, 0, 0, 0, 0, 0);
            click(true);
            update(32);
            require(state.getNutrition() == 2 && snapshots == 1, "S=C, N=0 must admit bread");
            ItemStack creative = prepare(Items.apple, 2, 0, 0);
            player.capabilities.isCreativeMode = true;
            state.setInsulinResistance(95000, 1);
            click(true);
            update(32);
            require(creative.stackSize == 2 && state.getSatiation() == 2, "Creative consumption or wrong old tier");
            require(
                state.getInsulinResistance() == 99800 && state.getResistanceTier() == 2
                    && player.isPotionActive(Potion.confusion),
                "Crossing to medium must issue confusion once");
            click(false);
            prepare(Items.apple, 2, 0, 0);
            state.setInsulinResistance(100000, 2);
            click(true);
            update(32);
            require(state.getSatiation() == 1 && state.getNutrition() == 1, "Existing medium tier");
        }

        private void selectSlot(int slot) throws Exception {
            PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
            try {
                buffer.writeShort(slot);
                C09PacketHeldItemChange request = new C09PacketHeldItemChange();
                request.readPacketData(buffer);
                handler.processHeldItemChange(request);
                require(player.inventory.currentItem == slot, "C09 did not change the selected slot");
            } finally {
                buffer.release();
            }
        }

        private void interruptions() throws Exception {
            ItemStack food = prepare(Items.apple, 2, 0, 0);
            cancelStart = true;
            click(false);
            cancelStart = false;
            click(true);
            update(5);
            player.stopUsingItem();
            rejected(food, 2, "released");

            food = prepare(Items.bread, 2, 0, 0);
            click(true);
            update(31);
            selectSlot(1);
            selectSlot(0);
            update(1);
            rejected(food, 2, "switch away and back in the same tick");

            food = prepare(Items.apple, 2, 0, 0);
            click(true);
            update(5);
            player.inventory.setInventorySlotContents(1, food.copy());
            player.inventory.currentItem = 1;
            update(1);
            rejected(food, 2, "slot");
            require(player.getCurrentEquippedItem().stackSize == 2, "Consumed another slot");

            food = prepare(Items.apple, 2, 0, 0);
            click(true);
            update(31);
            ItemStack copy = food.copy();
            player.inventory.setInventorySlotContents(0, copy);
            update(1);
            rejected(food, 2, "identical replacement");
            require(player.getCurrentEquippedItem() == copy && copy.stackSize == 2, "Replaced the new stack");

            for (String change : new String[] { "count", "tag", "aux", "confusion", "cancel", "full" }) {
                food = prepare(Items.apple, 2, 0, 0);
                food.setTagCompound(new NBTTagCompound());
                click(true);
                update(31);
                switch (change) {
                    case "count":
                        food.stackSize = 1;
                        break;
                    case "tag":
                        food.getTagCompound()
                            .setString("name", "changed");
                        break;
                    case "aux":
                        food.setItemDamage(1);
                        break;
                    case "confusion":
                        player.addPotionEffect(new PotionEffect(Potion.confusion.id, 100, 0));
                        break;
                    case "cancel":
                        cancelTick = true;
                        break;
                    case "full":
                        state.setFoodState(6, 6, 0, 0, 0, 0);
                        snapshots = 0;
                        break;
                }
                update(1);
                rejected(food, "count".equals(change) ? 1 : 2, change);
            }
            food = prepare(Items.apple, 2, 0, 0);
            click(true);
            fillAtLastTick = true;
            update(32);
            require(useTicks == 32 && state.getSatiation() == 6 && state.getNutrition() == 6, "Late capacity change");
            require(
                food.stackSize == 2 && snapshots == 1 && finishes == 0 && state.getInsulinResistance() == 0,
                "Late veto");
        }

        private void rejected(ItemStack stack, int count, String cause) {
            require(!player.isUsingItem() && snapshots == 0 && finishes == 0, "Use not cancelled: " + cause);
            NBTTagCompound before = state.toNBT();
            stack.onFoodEaten(player.worldObj, player);
            require(
                before.equals(state.toNBT()) && stack.stackSize == count
                    && state.getInsulinResistance() == 0
                    && state.getPhytonutrients() <= 3000,
                "Gained food after " + cause);
        }

        private void underwater(WorldServer world) {
            ItemStack food = prepare(Items.apple, 2, 0, 0);
            click(true);
            update(5);
            player.setPosition(16, 120, 16);
            int y = (int) Math.floor(player.posY + player.getEyeHeight());
            require(world.getBlock(16, y, 16) == Blocks.air, "Expected clear air above the flat fixture");
            try {
                require(world.setBlock(16, y, 16, Blocks.water, 0, 2), "Could not submerge fixture");
                require(player.isInsideOfMaterial(Material.water), "Fixture eyes must be underwater");
                update(1);
                rejected(food, 2, "underwater");
                player.setPosition(16, 120, 16);
                click(false);
                player.addPotionEffect(new PotionEffect(Potion.waterBreathing.id, 100, 0));
                click(true);
                player.stopUsingItem();
            } finally {
                player.removePotionEffect(Potion.waterBreathing.id);
                world.setBlock(16, y, 16, Blocks.air, 0, 2);
            }
        }

        private void controls() {
            ItemStack carrot = prepare(Items.carrot, 2, 0, 0);
            FoodStatsBridge.Access fields = (FoodStatsBridge.Access) player.getFoodStats();
            fields.mitenewera$setFoodLevel(0);
            click(true);
            update(32);
            require(carrot.stackSize == 1 && vanillaFood > 0 && !state.hasFoodEnergy(), "Other food was intercepted");
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            ItemStack apple = prepare(Items.apple, 2, 0, 0);
            fields.mitenewera$setFoodLevel(0);
            click(true);
            update(32);
            require(
                apple.stackSize == 1 && finishes == 1
                    && player.getFoodStats()
                        .getFoodLevel() > 0
                    && !state.hasFoodEnergy()
                    && state.getInsulinResistance() == 0
                    && snapshots == 0,
                "Disabled mode did not preserve vanilla food");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError("B04-09: " + message);
    }
}
