package com.github.limingzxc.mitenewera.player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityEvent.EntityConstructing;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.item.HighDurabilityHostCheck;
import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent;

/** Extended-property attachment, clone transfer, and server-thread task pump. */
public final class PlayerStateModule {

    private static final ServerTaskQueue SERVER_TASKS = new ServerTaskQueue(256);
    private static final int TASKS_PER_TICK = 64;
    private static final Map<UUID, Long> LAST_SNAPSHOT_REQUEST = new HashMap<UUID, Long>();
    private static boolean commonRegistered;

    private PlayerStateModule() {}

    public static synchronized void registerCommon() {
        if (commonRegistered) return;
        PlayerStateEvents events = new PlayerStateEvents();
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance()
            .bus()
            .register(events);
        HostRuleTestRunner.register(new HighDurabilityHostCheck());
        HostRuleTestRunner.register(new PlayerStateHostCheck());
        commonRegistered = true;
    }

    public static PlayerState get(Entity entity) {
        if (entity == null) return null;
        return (PlayerState) entity.getExtendedProperties(PlayerState.PROPERTY_KEY);
    }

    public static PlayerState getOrCreate(Entity entity) {
        PlayerState state = get(entity);
        if (state == null && entity instanceof EntityPlayer) {
            state = PlayerState.createNewPlayer();
            String registeredKey = entity.registerExtendedProperties(PlayerState.PROPERTY_KEY, state);
            if (!PlayerState.PROPERTY_KEY.equals(registeredKey)) {
                throw new IllegalStateException("Player-state property key collision: " + registeredKey);
            }
            // EntityConstructing is followed by Forge's init pass. Lazy attachment
            // after construction has no such pass, so bind explicitly as well.
            state.init(entity, entity.worldObj);
        }
        return state;
    }

    /** Called by packet handlers; world/player state is only touched during ServerTick. */
    public static boolean enqueueServerTask(Runnable task) {
        return SERVER_TASKS.offer(task);
    }

    /** Integrated-server restarts must not inherit another world's queued work. */
    public static void resetServerState() {
        SERVER_TASKS.clear();
        LAST_SNAPSHOT_REQUEST.clear();
    }

    /** Send a fresh authority snapshot only when the client's energy gate changes. */
    static void syncIfFoodEnergyChanged(PlayerState state, boolean previouslyAvailable) {
        if (previouslyAvailable == state.hasFoodEnergy() || !(state.getOwner() instanceof EntityPlayerMP)
            || !FoodStatsBridge.isEnabled()) return;
        EntityPlayerMP player = (EntityPlayerMP) state.getOwner();
        if (player.worldObj == null || player.worldObj.isRemote || get(player) != state) return;
        if (!state.hasFoodEnergy() && !player.capabilities.allowFlying && player.isSprinting()) {
            player.setSprinting(false);
        }
        if (player.playerNetServerHandler != null) PlayerStateNetwork.sendTo(player, state);
    }

    public static boolean allowSnapshotRequest(EntityPlayerMP player) {
        UUID id = player.getUniqueID();
        long currentTick = player.worldObj.getTotalWorldTime();
        Long previousTick = LAST_SNAPSHOT_REQUEST.get(id);
        if (previousTick != null && currentTick >= previousTick && currentTick - previousTick < 20L) return false;
        LAST_SNAPSHOT_REQUEST.put(id, currentTick);
        return true;
    }

    /** Forge's ASM event wrapper reflectively invokes handlers from another package. */
    public static final class PlayerStateEvents {

        public PlayerStateEvents() {}

        @SubscribeEvent
        public void onEntityConstructing(EntityConstructing event) {
            if (event.entity instanceof EntityPlayer) getOrCreate(event.entity);
        }

        @SubscribeEvent
        public void onPlayerClone(Clone event) {
            PlayerState oldState = get(event.original);
            PlayerState newState = getOrCreate(event.entityPlayer);
            if (oldState != null && newState != null) {
                newState.copyForClone(
                    oldState,
                    event.wasDeath ? PlayerState.CloneKind.DEATH : PlayerState.CloneKind.DIMENSION_CHANGE,
                    event.wasDeath && event.original.worldObj.getGameRules()
                        .getGameRuleBooleanValue("keepInventory"));
                if (ProgressionBridge.isEnabled()) {
                    ProgressionBridge.projectVanillaFields(event.entityPlayer, newState);
                    if (event.wasDeath) event.entityPlayer.setHealth(event.entityPlayer.getHealth());
                }
                syncIfServerPlayer(event.entityPlayer);
            }
        }

        @SubscribeEvent
        public void onPlayerLoggedIn(PlayerLoggedInEvent event) {
            syncIfServerPlayer(event.player);
        }

        @SubscribeEvent
        public void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
            syncIfServerPlayer(event.player);
        }

        @SubscribeEvent
        public void onPlayerRespawn(PlayerRespawnEvent event) {
            syncIfServerPlayer(event.player);
        }

        @SubscribeEvent
        public void onPlayerLoggedOut(cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent event) {
            LAST_SNAPSHOT_REQUEST.remove(event.player.getUniqueID());
        }

        @SubscribeEvent
        public void onServerTick(ServerTickEvent event) {
            if (event.phase != Phase.END) return;
            SERVER_TASKS
                .drain(TASKS_PER_TICK, failure -> MiteNewEra.LOG.error("Player-state server task failed", failure));
        }

        private static void syncIfServerPlayer(EntityPlayer player) {
            if (player instanceof EntityPlayerMP && ((EntityPlayerMP) player).playerNetServerHandler != null) {
                PlayerState state = getOrCreate(player);
                PlayerStateNetwork.sendTo((EntityPlayerMP) player, state);
            }
        }
    }
}
