package com.github.limingzxc.mitenewera.harvest.drop;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import java.io.ByteArrayInputStream;
import java.io.File;

import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityPiston;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.Explosion;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

/** C05. Capture Forge's normal Anvil output before disk queuing and read it into a detached chunk. */
public final class OreProvenanceHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C05-01-ore-provenance";
    }

    private static final class Capture extends AnvilChunkLoader {

        private NBTTagCompound saved;

        Capture() {
            super(new File("."));
        }

        @Override
        protected void addChunkToPending(ChunkCoordIntPair coords, NBTTagCompound payload) {
            saved = payload;
        }

        Chunk copy(SurvivalFixture f) throws Exception {
            Chunk original = f.world.getChunkFromBlockCoords(f.x, f.z);
            saveChunk(f.world, original);
            require(saved != null, "Anvil produced no chunk");
            byte[] bytes = CompressedStreamTools.compress(saved);
            NBTTagCompound roundTrip = CompressedStreamTools.readCompressed(new ByteArrayInputStream(bytes));
            return (Chunk) checkedReadChunkFromNBT__Async(
                f.world,
                original.xPosition,
                original.zPosition,
                roundTrip)[0];
        }
    }

    private static void explode(SurvivalFixture f, Block ore, int expected) {
        f.block(ore, OreYield.PLACED);
        Explosion blast = new Explosion(f.world, f.player, f.x + .5, f.y + .5, f.z + .5, 1f);
        blast.affectedBlockPositions.add(new ChunkPosition(f.x, f.y, f.z));
        blast.doExplosionB(false);
        require(
            f.world.isAirBlock(f.x, f.y, f.z) && f.spawned == expected && f.orbs == 0,
            "Unexpected explosion rewards for " + ore);
        if (expected > 0) require(
            f.drop.getItem() == Item.getItemFromBlock(ore) && f.drop.stackSize == 1 && f.drop.getItemDamage() == 0,
            "Exploded ore carried provenance");
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            for (Block ore : new Block[] { EarlyContent.COPPER_ORE, Blocks.iron_ore, Blocks.gold_ore,
                Blocks.coal_ore }) {
                ItemStack silk = EarlyContent.PICK.crafted(2);
                silk.addEnchantment(Enchantment.silkTouch, 1);
                f.equip(silk);
                f.block(ore, OreYield.NATURAL);
                require(
                    f.manager.tryHarvestBlock(f.x, f.y, f.z) && f.spawned == 1
                        && f.drop.stackSize == 1
                        && f.drop.getItem() == Item.getItemFromBlock(ore)
                        && f.drop.getItemDamage() == 0
                        && f.orbs == 0,
                    "Silk Touch should carry a plain block " + ore);
                ItemStack carried = f.drop.copy();
                f.equip(carried);
                require(
                    carried.tryPlaceItemIntoWorld(f.player, f.world, f.x, f.y - 1, f.z, 1, .5f, 1f, .5f)
                        && carried.stackSize == 0
                        && f.world.getBlockMetadata(f.x, f.y, f.z) == OreYield.PLACED,
                    "Placement failed to mark ore " + ore);
                Chunk copy = new Capture().copy(f);
                require(
                    copy.getBlock(f.x & 15, f.y, f.z & 15) == ore
                        && copy.getBlockMetadata(f.x & 15, f.y, f.z & 15) == OreYield.PLACED,
                    "Anvil lost provenance");

                TileEntityPiston moving = new TileEntityPiston(
                    ore,
                    f.world.getBlockMetadata(f.x, f.y, f.z),
                    5,
                    true,
                    false);
                NBTTagCompound tag = new NBTTagCompound();
                moving.writeToNBT(tag);
                TileEntityPiston restored = new TileEntityPiston();
                restored.readFromNBT(tag);
                f.block(Blocks.piston_extension, 5);
                f.world.setTileEntity(f.x, f.y, f.z, restored);
                restored.clearPistonTileEntity();
                require(
                    f.world.getBlock(f.x, f.y, f.z) == ore
                        && f.world.getBlockMetadata(f.x, f.y, f.z) == OreYield.PLACED,
                    "Piston lost provenance");
                boolean coal = ore == Blocks.coal_ore;
                // Diagnostic level ten makes a 10% per-level secondary roll deterministic.
                ItemStack fortune = EarlyContent.PICK.crafted(2);
                fortune.addEnchantment(Enchantment.fortune, 10);
                f.equip(fortune);
                require(
                    f.manager.tryHarvestBlock(f.x, f.y, f.z) && f.orbs == 0
                        && f.spawned == (coal ? 2 : 1)
                        && f.drop.getItem() == (coal ? Items.coal : Item.getItemFromBlock(ore))
                        && f.drop.getItemDamage() == 0,
                    "Reharvest yield " + ore + " count=" + f.spawned + " xp=" + f.orbs);
                f.block(ore, OreYield.NATURAL);
                require(
                    f.manager.tryHarvestBlock(f.x, f.y, f.z) && f.spawned == 2 && f.orbs == 0,
                    "Natural secondary roll " + ore);
                explode(f, ore, coal ? 0 : 1);
            }
        }
    }
}
