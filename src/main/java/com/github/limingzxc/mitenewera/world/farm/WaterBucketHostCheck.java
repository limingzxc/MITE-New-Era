package com.github.limingzxc.mitenewera.world.farm;

import java.util.UUID;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.world.farm.WaterBucketSession.Request;
import com.github.limingzxc.mitenewera.world.farm.WaterBucketSession.Status;
import com.mojang.authlib.GameProfile;

/** F02-09. Authoritative inventory and soil checks on the disposable dedicated server. */
public final class WaterBucketHostCheck implements HostRuleCheck {

    private static final int X = 8, Y = 228, Z = 8, SLOT = 4;
    // X-major, with a non-farmland cell between two corners.
    private static final int[] INITIAL = { 0, -1, 9, 7, 8, 15, 14, 1, 6 };
    private static final int[] WATERED = { 7, -1, 15, 7, 15, 15, 15, 7, 7 };

    @Override
    public String id() {
        return "F02-09-bucket-watering";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        require(Boolean.getBoolean("mitenewera.runHostTests"), "Disposable server required");
        require(
            world.provider.dimensionId == 0 && world.getWorldInfo()
                .getTerrainType() == WorldType.FLAT,
            "Expected flat overworld");
        checkWorld(world, false);
        WorldServer nether = MinecraftServer.getServer()
            .worldServerForDimension(-1);
        require(nether != null && nether.provider.dimensionId == -1, "Expected Nether");
        checkWorld(nether, true);
    }

    private static void checkWorld(WorldServer world, boolean nether) {
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    require(world.getBlock(X + dx, Y + dy, Z + dz) == Blocks.air, "Watering requires empty space");
                }
            }
        }
        try {
            for (int i = 0; i < INITIAL.length; i++) {
                if (INITIAL[i] >= 0) place(world, i / 3 - 1, 0, i % 3 - 1, INITIAL[i]);
            }
            place(world, -1, 1, 0, 2);
            place(world, 2, 0, 0, 11);
            FakePlayer player = player(world, "MNEWaterA");
            WaterBucketSession session = new WaterBucketSession(player);
            Request first = session.prepare(1, X, Y, Z);
            expectField(world, INITIAL);
            expectOnly(player, new ItemStack(Items.water_bucket));
            if (nether) {
                expect(session, first, Status.EVAPORATED);
                expectField(world, INITIAL);
                expectOnly(player, new ItemStack(Items.bucket));
                return;
            }
            checkContention(world, player, session, first);
            checkChanges(world, player, session);
            checkRejections(world, player, session);
        } finally {
            clear(world, -1, 1, 0);
            clear(world, 2, 0, 0);
            for (int i = 0; i < INITIAL.length; i++) {
                clear(world, i / 3 - 1, 0, i % 3 - 1);
            }
        }
    }

    private static void checkContention(WorldServer world, FakePlayer player, WaterBucketSession session,
        Request first) {
        FakePlayer other = player(world, "MNEWaterB");
        WaterBucketSession second = new WaterBucketSession(other);
        Request competing = second.prepare(1, X, Y, Z);
        expect(second, first, Status.STALE);
        expect(session, first, Status.WATERED);
        expectOnly(player, new ItemStack(Items.bucket));
        expect(second, competing, Status.STALE);
        expectOnly(other, new ItemStack(Items.water_bucket));
        expectField(world, WATERED);

        equip(player, new ItemStack(Items.water_bucket));
        lowerCenter(world);
        expect(session, first, Status.REPLAY);
        expect(session, session.prepare(1, X, Y, Z), Status.REPLAY);
        expectField(world, dryCenter());
        expectOnly(player, new ItemStack(Items.water_bucket));

        require(world.setBlockMetadataWithNotify(X, Y, Z, 15, 2), "Could not saturate center");
        expect(session, session.prepare(2, X, Y, Z), Status.SATURATED);
        expectOnly(player, new ItemStack(Items.water_bucket));
        expectField(world, WATERED);
        lowerCenter(world);
        expect(session, session.prepare(1, X, Y, Z), Status.REPLAY);
        expect(session, session.prepare(2, X, Y, Z), Status.REPLAY);
        expectOnly(player, new ItemStack(Items.water_bucket));
        expectField(world, dryCenter());
    }

    private static void checkChanges(WorldServer world, FakePlayer player, WaterBucketSession session) {
        Request slotChange = session.prepare(3, X, Y, Z);
        ItemStack bucket = player.getHeldItem();
        equip(player, null);
        player.inventory.currentItem = SLOT + 1;
        player.inventory.setInventorySlotContents(SLOT + 1, bucket);
        expect(session, slotChange, Status.STALE);
        require(player.getHeldItem() == bucket && player.inventory.getStackInSlot(SLOT) == null, "Moved bucket lost");
        player.inventory.setInventorySlotContents(SLOT + 1, null);
        player.inventory.currentItem = SLOT;
        equip(player, bucket);
        expectOnly(player, new ItemStack(Items.water_bucket));
        Request replacement = session.prepare(4, X, Y, Z);
        equip(player, new ItemStack(Items.water_bucket));
        expect(session, replacement, Status.STALE);
        expectOnly(player, new ItemStack(Items.water_bucket));
        expectField(world, dryCenter());

        Request neighborChange = session.prepare(5, X, Y, Z);
        require(world.setBlockMetadataWithNotify(X + 1, Y, Z + 1, 5, 2), "Could not dry corner");
        expect(session, neighborChange, Status.STALE);
        int[] changed = dryCenter();
        changed[8] = 5;
        expectField(world, changed);
        expectOnly(player, new ItemStack(Items.water_bucket));
        expect(session, session.prepare(6, X, Y, Z), Status.WATERED);
        expectField(world, WATERED);
        expectOnly(player, new ItemStack(Items.bucket));
    }

    private static void checkRejections(WorldServer world, FakePlayer player, WaterBucketSession session) {
        lowerCenter(world);
        expect(session, session.prepare(7, X, Y, Z), Status.INVALID_BUCKET);
        expectOnly(player, new ItemStack(Items.bucket));
        equip(player, new ItemStack(Items.water_bucket));
        expect(session, session.prepare(7, X, Y, Z), Status.REPLAY);
        expect(session, session.prepare(8, X - 1, Y, Z), Status.INVALID_SOIL);
        expectOnly(player, new ItemStack(Items.water_bucket));
        player.capabilities.isCreativeMode = true;
        expect(session, session.prepare(9, X, Y, Z), Status.INVALID_BUCKET);
        player.capabilities.isCreativeMode = false;
        expectOnly(player, new ItemStack(Items.water_bucket));
        equip(player, new ItemStack(Items.water_bucket, 2));
        expect(session, session.prepare(10, X, Y, Z), Status.INVALID_BUCKET);
        expectOnly(player, new ItemStack(Items.water_bucket, 2));
        ItemStack tagged = new ItemStack(Items.water_bucket);
        tagged.setTagCompound(new NBTTagCompound());
        tagged.getTagCompound()
            .setBoolean("Test", true);
        equip(player, tagged.copy());
        expect(session, session.prepare(11, X, Y, Z), Status.INVALID_BUCKET);
        expectOnly(player, tagged);
        expectField(world, dryCenter());
    }

    private static FakePlayer player(WorldServer world, String name) {
        FakePlayer player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), name));
        player.inventory.currentItem = SLOT;
        equip(player, new ItemStack(Items.water_bucket));
        return player;
    }

    private static void equip(FakePlayer player, ItemStack stack) {
        player.inventory.setInventorySlotContents(SLOT, stack);
    }

    private static void expectOnly(FakePlayer player, ItemStack expected) {
        require(player.inventory.currentItem == SLOT, "Selected slot changed");
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack actual = player.inventory.getStackInSlot(i);
            require(ItemStack.areItemStacksEqual(i == SLOT ? expected : null, actual), "Unexpected stack in " + i);
        }
        require(player.inventory.getItemStack() == null, "Unexpected cursor stack");
    }

    private static void expect(WaterBucketSession session, Request request, Status expected) {
        Status actual = session.commit(request);
        require(actual == expected, "Expected " + expected + ", received " + actual);
    }

    private static void lowerCenter(WorldServer world) {
        require(world.setBlockMetadataWithNotify(X, Y, Z, 8, 2), "Could not dry center");
    }

    private static int[] dryCenter() {
        int[] result = WATERED.clone();
        result[4] = 8;
        return result;
    }

    private static void expectField(WorldServer world, int[] expected) {
        for (int i = 0; i < expected.length; i++) {
            int x = X + i / 3 - 1, z = Z + i % 3 - 1;
            if (expected[i] < 0) require(world.getBlock(x, Y, z) == Blocks.air, "Non-farmland changed");
            else expectSoil(world, x, Y, z, expected[i]);
        }
        expectSoil(world, X - 1, Y + 1, Z, 2);
        expectSoil(world, X + 2, Y, Z, 11);
    }

    private static void expectSoil(WorldServer world, int x, int y, int z, int expected) {
        require(
            world.getBlock(x, y, z) == Blocks.farmland && world.getBlockMetadata(x, y, z) == expected,
            "Unexpected soil at " + x + "," + y + "," + z);
    }

    private static void place(WorldServer world, int dx, int dy, int dz, int metadata) {
        require(world.setBlock(X + dx, Y + dy, Z + dz, Blocks.farmland, metadata, 2), "Soil setup failed");
    }

    private static void clear(WorldServer world, int dx, int dy, int dz) {
        world.setBlock(X + dx, Y + dy, Z + dz, Blocks.air, 0, 2);
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
