package com.github.limingzxc.mitenewera.player.nutrition;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.network.PlayerStateSyncMessage;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/** Real entity serialization through compressed disk NBT; does not claim login or network transport coverage. */
public final class NutritionPersistenceHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "B03-02-nutrition-persistence";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        require(context.getWorld() instanceof WorldServer, "A real server world is required");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP original = player(world);
        PlayerState state = PlayerStateModule.get(original);
        state.setLongTermNutrition(1, 1234, 96000);
        state.setInsulinResistance(96000, 2);
        require(
            state.advanceNutritionUpdate(false)
                .isMalnourished(),
            "Decay must precede malnourishment query");
        NBTTagCompound expected = state.toNBT();
        NBTTagCompound entityData = new NBTTagCompound();
        original.writeToNBT(entityData);
        File disk = File.createTempFile("mne-nutrition-", ".dat", new File("."));
        EntityPlayerMP restored = player(world);
        try {
            try (FileOutputStream output = new FileOutputStream(disk)) {
                CompressedStreamTools.writeCompressed(entityData, output);
            }
            require(disk.length() > 0, "Compressed disk save must not be empty");
            try (FileInputStream input = new FileInputStream(disk)) {
                restored.readFromNBT(CompressedStreamTools.readCompressed(input));
            }
        } finally {
            if (!disk.delete())
                throw new IllegalStateException("Could not remove the fixture's temporary save: " + disk);
        }
        PlayerState loaded = PlayerStateModule.get(restored);
        require(expected.equals(loaded.toNBT()), "Disk entity save/load must preserve the authoritative state");
        require(
            loaded.getResistanceTier() == 2 && loaded.getInsulinResistance() == 95999,
            "PC-010 disk load must not recompute MEDIUM as LIGHT");
        require(loaded.getOwner() == restored && state.getOwner() == original, "Loading must retain distinct owners");

        ByteBuf bytes = Unpooled.buffer();
        try {
            new PlayerStateSyncMessage(restored.getEntityId(), restored.dimension, loaded.toNBT()).toBytes(bytes);
            PlayerStateSyncMessage decoded = new PlayerStateSyncMessage();
            decoded.fromBytes(bytes);
            PlayerState projection = PlayerState.createNewPlayer();
            projection.readFromNBT(decoded.getState());
            require(expected.equals(projection.toNBT()), "Codec projection must preserve nutrition history");
        } finally {
            bytes.release();
        }

        for (boolean dimension : new boolean[] { true, false }) {
            EntityPlayerMP clone = player(world);
            clone.clonePlayer(restored, dimension);
            PlayerState cloned = PlayerStateModule.get(clone);
            require(cloned != loaded && cloned.getOwner() == clone, "Real clone must own an independent state");
            require(
                cloned.getResistanceTier() == 2 && cloned.getInsulinResistance() == 95999
                    && cloned.getProtein() == 0
                    && cloned.getEssentialFat() == 1233,
                "Real death/dimension clone must preserve the persisted long-term fields");
            cloned.advanceNutritionUpdate(false);
            require(expected.equals(loaded.toNBT()), "Updating the clone must not mutate the saved player's state");
        }
        NBTTagCompound malformed = loaded.toNBT();
        malformed.setInteger("resistanceTier", 0);
        boolean rejected = false;
        try {
            loaded.readFromNBT(malformed);
        } catch (IllegalArgumentException expectedRejection) {
            rejected = true;
        }
        require(
            rejected && expected.equals(loaded.toNBT()),
            "Malformed nutrition must reject atomically at the adapter");
    }

    private static EntityPlayerMP player(WorldServer world) {
        return new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNENutrition"),
            new ItemInWorldManager(world));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
