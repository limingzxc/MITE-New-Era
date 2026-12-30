package com.github.limingzxc.mitenewera.livestock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** G03-COW-HIDE. Reset the victim RNG at death so combat cannot change the drop vectors. */
public final class CowHideHostCheck
    implements com.github.limingzxc.mitenewera.testing.HostRuleTestRunner.AlternateRules {

    @Override
    public String id() {
        return "G03-COW-HIDE";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        world.getChunkFromBlockCoords(72, 72);
        MinecraftServer server = MinecraftServer.getServer();
        ItemInWorldManager manager = new ItemInWorldManager(world);
        EntityPlayerMP player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), "MNEHide"),
            manager);
        new NetHandlerPlayServer(server, new NetworkManager(false), player) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        manager.setGameType(GameType.SURVIVAL);
        player.setPosition(73.5, 240, 72.5);
        boolean original = world.getGameRules()
            .getGameRuleBooleanValue("doMobLoot");
        try {
            world.getGameRules()
                .setOrCreateGameRule("doMobLoot", "true");
            for (int looting : new int[] { 0, 3 }) {
                ItemStack sword = new ItemStack(Items.iron_sword);
                if (looting != 0) sword.addEnchantment(Enchantment.looting, looting);
                player.inventory.mainInventory[0] = sword;
                new Hunt(new EntityCow(world), 0).check(player, looting, 1, 2);
                new Hunt(new EntityCow(world), 2).check(player, looting, 2, looting == 0 ? 1 : 4);
                EntityCow burning = new EntityCow(world);
                burning.setFire(10);
                new Hunt(burning, 4).check(player, looting, 3, looting == 0 ? 2 : 5);
            }
            player.inventory.mainInventory[0] = null;
            EntityCow calf = new EntityCow(world);
            calf.setGrowingAge(-100);
            new Hunt(calf, 0).check(player, 0, 0, 0);
            new Hunt(new EntityMooshroom(world), 0).check(player, 0, 0, 2);
            Hunt death = new Hunt(new EntityCow(world), 0);
            death.cancelDeath = true;
            death.check(player, 0, 0, 0);
            Hunt drops = new Hunt(new EntityCow(world), 0);
            drops.cancelDrops = true;
            drops.check(player, 0, 1, 2);
            world.getGameRules()
                .setOrCreateGameRule("doMobLoot", "false");
            new Hunt(new EntityCow(world), 0).check(player, 0, 0, 0);
        } finally {
            world.getGameRules()
                .setOrCreateGameRule("doMobLoot", Boolean.toString(original));
        }
    }

    public static final class Hunt {

        private final EntityCow cow;
        private final long seed;
        private final List<EntityItem> spawned = new ArrayList<>();
        private boolean cancelDeath;
        private boolean cancelDrops;
        private int deaths;
        private LivingDropsEvent drops;

        private Hunt(EntityCow cow, long seed) {
            this.cow = cow;
            this.seed = seed;
            cow.setPosition(72.5, 240, 72.5);
            cow.setHealth(1);
        }

        private void check(EntityPlayerMP player, int looting, int hides, int beef) {
            MinecraftForge.EVENT_BUS.register(this);
            try {
                player.attackTargetEntityWithCurrentItem(cow);
                player.attackTargetEntityWithCurrentItem(cow);
                require(deaths == 1, "Expected exactly one lethal attack");
                if (cancelDeath) {
                    require(drops == null && spawned.isEmpty(), "Canceled death paid drops");
                    return;
                }
                require(drops != null && drops.recentlyHit && drops.lootingLevel == looting, "Wrong kill or looting");
                require(drops.drops.size() == hides + beef, "Unexpected count " + drops.drops.size());
                for (int i = 0; i < drops.drops.size(); i++) {
                    ItemStack stack = drops.drops.get(i)
                        .getEntityItem();
                    require(
                        stack.stackSize == 1 && stack.getItem()
                            == (i < hides ? Items.leather : cow.isBurning() ? Items.cooked_beef : Items.beef),
                        "Wrong product or order at " + i);
                }
                require(cancelDrops ? spawned.isEmpty() : spawned.equals(drops.drops), "Incorrect spawn sequence");
                for (EntityItem item : spawned) {
                    require(cow.worldObj.loadedEntityList.contains(item), "Missing world item");
                }
            } finally {
                MinecraftForge.EVENT_BUS.unregister(this);
                for (EntityItem item : spawned) item.setDead();
            }
        }

        @SubscribeEvent
        public void onDeath(LivingDeathEvent event) {
            if (event.entityLiving != cow) return;
            deaths++;
            cow.getRNG()
                .setSeed(seed);
            if (cancelDeath) event.setCanceled(true);
        }

        @SubscribeEvent
        public void onDrops(LivingDropsEvent event) {
            if (event.entityLiving != cow) return;
            require(drops == null, "Repeated drops");
            drops = event;
            if (cancelDrops) event.setCanceled(true);
        }

        @SubscribeEvent
        public void onJoin(EntityJoinWorldEvent event) {
            if (event.world == cow.worldObj && event.entity instanceof EntityItem
                && event.entity.posX == cow.posX
                && event.entity.posZ == cow.posZ) {
                spawned.add((EntityItem) event.entity);
            }
        }

        private void require(boolean ok, String message) {
            if (!ok) throw new AssertionError(
                cow.getClass()
                    .getSimpleName() + " seed="
                    + seed
                    + " "
                    + message);
        }
    }
}
