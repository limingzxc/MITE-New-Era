package com.github.limingzxc.mitenewera.trial;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.tileentity.TileEntityPiston;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraft.world.chunk.Chunk;

import com.github.limingzxc.mitenewera.testing.HostChunkRoundTrip;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** C05-01. Move ore from x=15 to x=16 in a disposable world. Movement must not reset placed ore. */
public final class CopperOreMovementCheck implements HostRuleCheck {

    private static final int Y = 228, EAST = 5;

    @Override
    public String id() {
        return "C05-01-piston-origin";
    }

    @Override
    public void verify(HostTestContext context) throws IOException {
        WorldServer world = (WorldServer) context.getWorld();
        require(
            Boolean.getBoolean("mitenewera.runHostTests") && world.provider.dimensionId == 0,
            "Expected disposable overworld");
        move(world, 6, 0);
        move(world, 10, 1);
    }

    private void move(WorldServer world, int z, int origin) throws IOException {
        for (int x = 13; x <= 17; x++) {
            require(
                world.getBlock(x, Y, z) == Blocks.air && world.getTileEntity(x, Y, z) == null,
                "Occupied piston test cell");
        }
        require(world.getBlock(15, Y - 1, z) == Blocks.air, "Occupied placement support");
        try {
            if (origin == 0) require(world.setBlock(15, Y, z, CopperOre.BLOCK, 0, 2), "Natural sample failed");
            else place(world, z);
            require(world.setBlock(14, Y, z, Blocks.piston, EAST, 2), "Missing piston");
            require(
                !extend(world, z) && world.getBlock(15, Y, z) == CopperOre.BLOCK
                    && world.getBlockMetadata(15, Y, z) == origin
                    && world.isAirBlock(16, Y, z),
                "Unpowered movement or wrong origin");
            require(world.setBlock(13, Y, z, Blocks.redstone_block, 0, 2) && extend(world, z), "Failed to extend");
            TileEntityPiston moving = extension(world, 16, z);
            TileEntityPiston head = extension(world, 15, z);
            NBTTagCompound data = new NBTTagCompound();
            moving.writeToNBT(data);
            NBTTagCompound decoded = CompressedStreamTools
                .readCompressed(new ByteArrayInputStream(CompressedStreamTools.compress(data)));
            require(
                decoded.hasKey("blockData", 3) && decoded.getInteger("blockData") == origin,
                "Missing piston origin");
            moving.readFromNBT(decoded);
            require(
                moving.isExtending() && moving.getPistonOrientation() == EAST
                    && moving.getStoredBlockID() == CopperOre.BLOCK
                    && moving.getBlockMetadata() == origin,
                "Moving ore NBT mismatch");
            for (int tick = 0; tick < 3; tick++) {
                moving.updateEntity();
                head.updateEntity();
            }
            require(
                world.getBlock(15, Y, z) == Blocks.piston_head && world.getTileEntity(15, Y, z) == null
                    && world.getBlock(16, Y, z) == CopperOre.BLOCK
                    && world.getBlockMetadata(16, Y, z) == origin
                    && world.getTileEntity(16, Y, z) == null,
                "Ore did not settle once across the chunk edge");
            Chunk source = HostChunkRoundTrip.reload(world, 15, z);
            Chunk target = HostChunkRoundTrip.reload(world, 16, z);
            require(
                source.getBlock(15, Y, z) == Blocks.piston_head && target.getBlock(0, Y, z) == CopperOre.BLOCK
                    && target.getBlockMetadata(0, Y, z) == origin,
                "Saved ore source or destination changed");
            if (origin == 1) {
                for (int fortune : new int[] { 0, 3 }) {
                    List<ItemStack> drops = CopperOre.BLOCK
                        .getDrops(world, 16, Y, z, target.getBlockMetadata(0, Y, z), fortune);
                    require(
                        drops.size() == 1 && ItemStack.areItemStacksEqual(drops.get(0), new ItemStack(CopperOre.BLOCK)),
                        "Moved placed ore gained a Fortune reward");
                }
            }
        } finally {
            for (int x : new int[] { 14, 15, 16, 13 }) world.setBlock(x, Y, z, Blocks.air, 0, 2);
            if (origin == 1) world.setBlock(15, Y - 1, z, Blocks.air, 0, 2);
        }
    }

    private void place(WorldServer world, int z) {
        require(world.setBlock(15, Y - 1, z, Blocks.stone, 0, 2), "Missing placement support");
        MinecraftServer server = MinecraftServer.getServer();
        EntityPlayerMP player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), "MNEOrigin"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), player);
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        player.setPosition(15.5, Y, z + 2.5);
        ItemStack ore = new ItemStack(CopperOre.BLOCK);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, ore);
        require(
            player.theItemInWorldManager.activateBlockOrUseItem(player, world, ore, 15, Y - 1, z, 1, .5f, 1f, .5f)
                && ore.stackSize == 0,
            "Actual survival placement failed");
    }

    private boolean extend(WorldServer world, int z) {
        return Blocks.piston.onBlockEventReceived(world, 14, Y, z, 0, EAST);
    }

    private TileEntityPiston extension(WorldServer world, int x, int z) {
        require(
            world.getBlock(x, Y, z) == Blocks.piston_extension
                && world.getTileEntity(x, Y, z) instanceof TileEntityPiston,
            "Expected moving piston tile");
        return (TileEntityPiston) world.getTileEntity(x, Y, z);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
