package com.github.limingzxc.mitenewera.testing;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.MinecraftException;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.chunk.storage.RegionFile;

/** Exercise the host Anvil codec and a private region file without replaying entities or scheduled ticks. */
public final class HostChunkRoundTrip extends AnvilChunkLoader {

    private NBTTagCompound pending;

    private HostChunkRoundTrip(Path directory) {
        super(directory.toFile());
    }

    /** Capture the real save payload before the host can enqueue it for global, asynchronous region IO. */
    @Override
    protected void addChunkToPending(ChunkCoordIntPair position, NBTTagCompound data) {
        if (pending != null) throw new AssertionError("Multiple chunk saves");
        pending = data;
    }

    public static Chunk reload(WorldServer world, int x, int z) {
        Chunk snapshot = copySections(world, world.getChunkFromBlockCoords(x, z));
        try {
            return roundTrip(world, snapshot);
        } catch (IOException | MinecraftException failure) {
            throw new AssertionError("Chunk IO failed", failure);
        }
    }

    // saveChunk changes hasEntities and exposes section arrays to save listeners. Keep the live chunk detached.
    private static Chunk copySections(WorldServer world, Chunk source) {
        Chunk copy = new Chunk(world, source.xPosition, source.zPosition);
        for (ExtendedBlockStorage section : source.getBlockStorageArray()) {
            if (section == null) continue;
            int y = section.getYLocation();
            ExtendedBlockStorage target = new ExtendedBlockStorage(y, !world.provider.hasNoSky);
            target.setBlockLSBArray(
                section.getBlockLSBArray()
                    .clone());
            if (section.getBlockMSBArray() != null) {
                target.setBlockMSBArray(new NibbleArray(section.getBlockMSBArray().data.clone(), 4));
            }
            target.setBlockMetadataArray(new NibbleArray(section.getMetadataArray().data.clone(), 4));
            target.setBlocklightArray(new NibbleArray(section.getBlocklightArray().data.clone(), 4));
            if (!world.provider.hasNoSky) {
                target.setSkylightArray(new NibbleArray(section.getSkylightArray().data.clone(), 4));
            }
            target.removeInvalidBlocks();
            copy.getBlockStorageArray()[y >> 4] = target;
        }
        return copy;
    }

    private static Chunk roundTrip(WorldServer world, Chunk snapshot) throws IOException, MinecraftException {
        int cx = snapshot.xPosition, cz = snapshot.zPosition;
        Path directory = Files.createTempDirectory("mne-chunk-");
        Path file = directory.resolve("r." + (cx >> 5) + "." + (cz >> 5) + ".mca");
        try {
            HostChunkRoundTrip writer = new HostChunkRoundTrip(directory);
            writer.saveChunk(world, snapshot);
            if (writer.pending == null) throw new AssertionError("Anvil did not encode the chunk");
            RegionFile output = new RegionFile(file.toFile());
            try (DataOutputStream stream = output.getChunkDataOutputStream(cx & 31, cz & 31)) {
                CompressedStreamTools.write(writer.pending, stream);
            } finally {
                output.close();
            }
            RegionFile input = new RegionFile(file.toFile());
            try (DataInputStream stream = input.getChunkDataInputStream(cx & 31, cz & 31)) {
                if (stream == null) throw new AssertionError("Chunk missing from reopened region");
                return new HostChunkRoundTrip(directory)
                    .checkedReadChunkFromNBT(world, cx, cz, CompressedStreamTools.read(stream));
            } finally {
                input.close();
            }
        } finally {
            Files.deleteIfExists(file);
            Files.delete(directory);
        }
    }
}
