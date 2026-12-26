package com.github.limingzxc.mitenewera.trial;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCrafting;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.production.kiln.CopperKiln;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;

/** The launcher arms generation only for a new, private flat save. Rejoining never restocks it. */
public final class TrialCamp {

    public static final long SEED = 1961710L;
    public static final String FOLDER = System.getProperty("mitenewera.campWorld", "CopperCamp");
    private static volatile boolean newSave;

    public static void registerIfEnabled() {
        if (!Boolean.getBoolean("mitenewera.copperCamp")) return;
        TrialCamp camp = new TrialCamp();
        FMLCommonHandler.instance()
            .bus()
            .register(camp);
        MinecraftForge.EVENT_BUS.register(camp);
    }

    public static void armNewSave() {
        newSave = true;
    }

    private static boolean inside(EntityPlayerMP player) {
        return player.dimension == 0 && player.mcServer.isSinglePlayer()
            && FOLDER.equals(player.mcServer.getFolderName())
            && player.worldObj.getSeed() == SEED
            && player.worldObj.getWorldInfo()
                .getTerrainType() == WorldType.FLAT;
    }

    @SubscribeEvent
    public void enter(PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (!inside(player)) return;
        if (newSave) {
            newSave = false;
            build(player.worldObj);
            player.setSpawnChunk(new ChunkCoordinates(0, 4, 4), true);
            player.playerNetServerHandler.setPlayerLocation(0.5, 4, 4.5, 180, 14);
            PlayerStateModule.getOrCreate(player)
                .setFoodState(1, 2, 0, 0, 0, 0);
        }
        player.addChatMessage(new ChatComponentTranslation("mne.camp.welcome"));
    }

    private static void guide(EntityPlayerMP player) {
        for (String key : new String[] { "work", "ore", "duel" }) {
            player.addChatMessage(new ChatComponentTranslation("mne.camp." + key));
        }
    }

    @SubscribeEvent
    public void interact(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
            || !(event.entityPlayer instanceof EntityPlayerMP)
            || event.entityPlayer.getHeldItem() != null) return;
        EntityPlayerMP player = (EntityPlayerMP) event.entityPlayer;
        if (!inside(player)) return;
        World world = player.worldObj;
        if (event.y == 5 && event.z == -1 && world.getBlock(event.x, 5, -1) == Blocks.wall_sign) {
            guide(player);
        }
        if (event.x == 12 && event.y == 5 && event.z == 3 && world.getBlock(12, 5, 3) == Blocks.redstone_lamp) {
            challenge(player);
        }
    }

    private static void challenge(EntityPlayerMP player) {
        World world = player.worldObj;
        if (!inside(player) || player.posX < 7 || player.posX >= 12 || player.posZ < 1 || player.posZ >= 6) return;
        if (world.difficultySetting == EnumDifficulty.PEACEFUL
            || !world.getEntitiesWithinAABB(EntityZombie.class, AxisAlignedBB.getBoundingBox(5, 3, -1, 15, 10, 9))
                .isEmpty()
            || !world.isAirBlock(8, 4, 3)
            || !world.isAirBlock(8, 5, 3)) {
            player.addChatMessage(new ChatComponentTranslation("mne.camp.wait"));
            return;
        }
        EntityZombie zombie = new EntityZombie(world);
        zombie.setLocationAndAngles(8.5, 4, 3.5, -90, 0);
        zombie.setAttackTarget(player);
        world.spawnEntityInWorld(zombie);
    }

    private static void build(World world) {
        world.getGameRules()
            .setOrCreateGameRule("doMobSpawning", "false");
        world.setSpawnLocation(0, 4, 4);
        world.setWorldTime(1000);
        // An open timber shed faces the spawn. The quarry and enclosed practice yard flank its path.
        for (int x = -10; x <= 12; x++) {
            for (int z = -5; z <= 9; z++) {
                boolean edge = x == -10 || x == 12 || z == -5 || z == 9;
                boolean shed = x >= -4 && x <= 4 && z >= -2 && z <= 1;
                boolean yard = x >= 6 && z >= 0 && z <= 6;
                if (edge || yard && (x == 6 || z == 0 || z == 6)) world.setBlock(x, 4, z, Blocks.fence);
                if (shed || yard || Math.abs(x) <= 1 || z == 3 || z == 4) {
                    world.setBlock(x, 3, z, shed ? Blocks.planks : Blocks.stonebrick);
                }
                if (shed || yard) world.setBlock(x, 8, z, Blocks.planks, 1, 2);
            }
        }
        for (int x : new int[] { -4, 4, 6, 12 }) {
            for (int z : x < 6 ? new int[] { -2, 1 } : new int[] { 0, 6 }) {
                for (int y = 4; y < 8; y++) world.setBlock(x, y, z, y == 7 ? Blocks.glowstone : Blocks.log);
            }
        }
        for (int x = -3; x <= 3; x++) {
            for (int y = 4; y < 8; y++) world.setBlock(x, y, -2, Blocks.planks, 1, 2);
        }
        for (int x : new int[] { -3, -1, 1, 3 }) {
            for (int y = 4; y < 8; y++) world.setBlock(x, y, -2, Blocks.log);
            world.setBlock(x, 6, -1, Blocks.torch, 3, 3);
            if (Math.abs(x) == 3) {
                world.setBlock(x, 4, 0, Blocks.bookshelf);
                world.setBlock(x, 5, 0, Blocks.leaves, 4, 3);
            }
        }
        for (int x : new int[] { -2, 0, 2 }) {
            world.setBlock(x, 6, -2, Blocks.glass);
            world.setBlock(x, 7, -2, Blocks.log, 4, 3);
        }
        for (int z = -3; z <= 7; z++) {
            world.setBlock(-9, 7, z, Blocks.log, 8, 3);
            for (int x : new int[] { -8, -6, 5 }) {
                world.setBlock(x, 4, z - 12, Blocks.leaves, 4, 2);
                world.setBlock(x, 5, z - 12, Blocks.leaves, 4, 2);
            }
        }
        for (int x : new int[] { -6, -3, 2, 5, 8 }) {
            int z = -8 - Math.abs(x % 3);
            for (int y = 4; y <= 9; y++) world.setBlock(x, y, z, Blocks.log);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int radius = Math.abs(dx) + Math.abs(dz);
                    for (int y = 7; y < 11 - radius / 2; y++) {
                        if (radius < 4 && (radius != 0 || y == 10)) {
                            world.setBlock(x + dx, y, z + dz, Blocks.leaves, 4, 2);
                        }
                    }
                }
            }
        }
        world.setBlock(-2, 4, 0, Blocks.chest, 3, 3);
        world.setBlock(0, 4, 0, TrialCrafting.station());
        world.setBlock(2, 4, 0, CopperKiln.block(), 3, 3);
        label(world, -2, "01  营地补给", "食物与工具", "碎片可保底");
        label(world, 0, "02  手作台", "按配方摆好材料", "左击结果开工");
        label(world, 2, "03  圆石炉", "铜矿 ×4 + 煤", "空手取锭");
        TileEntityChest box = (TileEntityChest) world.getTileEntity(-2, 4, 0);
        ItemStack[] supplies = { new ItemStack(Items.apple, 6), new ItemStack(Items.bread, 6),
            new ItemStack(Items.iron_pickaxe), new ItemStack(Items.coal, 4), new ItemStack(Items.leather, 6),
            new ItemStack(Items.stick, 12), new ItemStack(Blocks.log, 6),
            new ItemStack(R196ContentItems.requireItem("flint_fragment"), 8) };
        for (int slot = 0; slot < supplies.length; slot++) box.setInventorySlotContents(slot, supplies[slot]);
        for (int z = -2; z <= 6; z++) {
            for (int y = 4; y <= 6; y++) {
                world.setBlock(-9, y, z, (y == 5 || (y == 4 && z % 2 == 0)) ? CopperOre.BLOCK : Blocks.stone);
                world.setBlock(-8, y, z, Blocks.gravel);
            }
        }
        for (int x : new int[] { -6, -4, -2, 2, 4 }) {
            for (int y = 4; y <= 6; y++) world.setBlock(x, y, 8, Blocks.log);
            world.setBlock(x, 7, 8, Blocks.torch);
        }
        world.setBlock(6, 4, 3, Blocks.fence_gate, 1, 3);
        world.setBlock(12, 4, 3, Blocks.stonebrick);
        world.setBlock(12, 5, 3, Blocks.redstone_lamp);
    }

    private static void label(World world, int x, String title, String first, String second) {
        world.setBlock(x, 5, -1, Blocks.wall_sign, 3, 3);
        TileEntitySign sign = (TileEntitySign) world.getTileEntity(x, 5, -1);
        sign.signText = new String[] { title, first, second, "空手点牌看指引" };
        sign.markDirty();
        world.markBlockForUpdate(x, 5, -1);
    }
}
