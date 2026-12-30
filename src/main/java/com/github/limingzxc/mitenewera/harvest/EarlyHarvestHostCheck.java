package com.github.limingzxc.mitenewera.harvest;

import static com.github.limingzxc.mitenewera.testing.SurvivalFixture.require;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.github.limingzxc.mitenewera.testing.SurvivalFixture;

import io.netty.buffer.Unpooled;

public final class EarlyHarvestHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C03-03-timed-harvest";
    }

    @Override
    public void verify(HostTestContext context) throws Exception {
        checkGatherProgress(context);
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            WorldServer world = f.world;
            f.block(Blocks.log, 0);
            require(
                Blocks.log.getPlayerRelativeBlockHardness(f.player, world, f.x, f.y, f.z) == 0f,
                "Bare log strength");
            f.manager.onBlockClicked(f.x, f.y, f.z, 1);
            f.manager.uncheckedTryHarvestBlock(f.x, f.y, f.z);
            require(world.getBlock(f.x, f.y, f.z) == Blocks.log && f.state.getHunger() == 0, "Rejected log charged");
            ItemStack hatchet = EarlyContent.HATCHET.crafted(2);
            f.equip(hatchet);
            f.manager.onBlockClicked(f.x, f.y, f.z, 1);
            f.next();
            f.manager.updateBlockRemoving();
            f.manager.updateBlockRemoving();
            require(f.state.getHunger() == .01f, "Repeated server update charged twice or missed");
            f.manager.cancelDestroyingBlock(f.x, f.y, f.z);
            f.next();
            f.manager.updateBlockRemoving();
            require(f.state.getHunger() == .01f && hatchet.getItemDamage() == 0, "Cancel charged wear or tick");
            f.manager.onBlockClicked(f.x, f.y, f.z, 1);
            f.manager.uncheckedTryHarvestBlock(f.x, f.y, f.z);
            f.equip(null);
            f.next();
            f.manager.updateBlockRemoving();
            f.equip(hatchet);
            f.manager.uncheckedTryHarvestBlock(f.x, f.y, f.z);
            require(world.getBlock(f.x, f.y, f.z) == Blocks.log && f.state.getHunger() == .01f, "Tool swap bypassed");
            f.state.setFoodState(0, 0, 0, 0, 0, 0);
            require(!f.manager.tryHarvestBlock(f.x, f.y, f.z), "No energy log harvest");
            f.state.setFoodState(6, 6, 0, 0, 0, 0);
            f.cancel = true;
            require(
                !f.manager.tryHarvestBlock(f.x, f.y, f.z) && hatchet.getItemDamage() == 0,
                "Canceled break wore axe");
            f.cancel = false;
            f.manager.onBlockClicked(f.x, f.y, f.z, 1);
            f.manager.uncheckedTryHarvestBlock(f.x, f.y, f.z);
            float cost = 0;
            for (int i = 0; i < 245; i++) {
                require(world.getBlock(f.x, f.y, f.z) == Blocks.log, "Premature finish at " + i);
                f.next();
                f.manager.updateBlockRemoving();
                cost += .01f;
            }
            require(
                world.isAirBlock(f.x, f.y, f.z) && f.spawned == 1
                    && hatchet.getItemDamage() == 160
                    && f.state.getHunger() == cost,
                "Single log 246 increments, 245 charges and one wear, got " + f.state.getHunger());
            f.manager.uncheckedTryHarvestBlock(f.x, f.y, f.z);
            require(f.spawned == 1 && f.state.getHunger() == cost, "Duplicate finish");
            f.block(Blocks.coal_ore, 0);
            require(!f.manager.tryHarvestBlock(f.x, f.y, f.z), "Hatchet mined coal");
            f.equip(new ItemStack(Items.wooden_pickaxe));
            require(!f.manager.tryHarvestBlock(f.x, f.y, f.z), "Vanilla pick bypass");
            ItemStack pick = EarlyContent.PICK.crafted(3);
            pick.setItemDamage(7080);
            PacketBuffer packet = new PacketBuffer(Unpooled.buffer());
            try {
                packet.writeItemStackToBuffer(pick);
                ItemStack copy = packet.readItemStackFromBuffer();
                require(
                    ItemStack.areItemStacksEqual(pick, copy) && copy.getMaxDamage() == 7200,
                    "Grade and damage transport");
            } finally {
                packet.release();
            }
            f.equip(pick);
            f.block(Blocks.diamond_ore, 0);
            require(!f.manager.tryHarvestBlock(f.x, f.y, f.z) && pick.getItemDamage() == 7080, "Low level diamond");
            f.block(Blocks.coal_ore, 0);
            require(
                f.manager.tryHarvestBlock(f.x, f.y, f.z) && f.player.getHeldItem() == null
                    && f.spawned == 1
                    && f.drop.getItem() == Items.coal,
                "Exact destruction boundary");
            f.equip(null);
            f.block(Blocks.leaves, 4);
            require(f.manager.tryHarvestBlock(f.x, f.y, f.z) && f.spawned == 0, "Placed foliage gave drops");
            boolean stick = false;
            for (int i = 0; i < 500 && !stick; i++) {
                f.block(Blocks.leaves, 0);
                require(f.manager.tryHarvestBlock(f.x, f.y, f.z) && f.spawned <= 1, "Natural leaf event");
                stick = f.drop != null && f.drop.getItem() == Items.stick;
            }
            require(stick, "No natural stick with deterministic RNG");
            f.block(Blocks.tallgrass, 2);
            require(f.manager.tryHarvestBlock(f.x, f.y, f.z) && f.spawned == 0, "Fern seed leak");
            boolean seed = false;
            for (int i = 0; i < 100 && !seed; i++) {
                f.block(Blocks.tallgrass, 1);
                require(f.manager.tryHarvestBlock(f.x, f.y, f.z) && f.spawned <= 1, "High grass event");
                seed = f.drop != null && f.drop.getItem() == Items.wheat_seeds;
            }
            require(seed, "No high-grass seed");
            f.block(Blocks.leaves, 0);
            f.player.setPosition(f.x + 1.32, f.y - 5, f.z - 2.08);
            EarlyHarvest.Dig overhead = new EarlyHarvest.Dig(
                f.player,
                f.x,
                f.y,
                f.z,
                EarlyHarvest.preview(Blocks.leaves, world, f.x, f.y, f.z, f.player));
            require(overhead.valid(f.player), "Reachable overhead leaves rejected during progress");
            f.player.setPosition(f.x + .5, f.y - 6.5, f.z + .5);
            require(overhead.valid(f.player), "Reachable directly overhead");
            f.player.setPosition(f.x + .5, f.y - 8, f.z + .5);
            require(!overhead.valid(f.player), "Player walked out of reach");
            f.player.setPosition(f.x + .5, f.y + 5.5, f.z + .5);
            require(!overhead.valid(f.player), "Ground out of reach from height");
        }
    }

    private static void checkGatherProgress(HostTestContext context) {
        try (SurvivalFixture f = new SurvivalFixture(context)) {
            f.block(Blocks.tallgrass, 1);
            checkGather(f, f.y, .03f, 16);
            for (int dy = 0; dy <= 1; dy++) {
                f.block(Blocks.double_plant, 2);
                f.world.setBlock(f.x, f.y + 1, f.z, Blocks.double_plant, 8, 2);
                checkGather(f, f.y + dy, .03f, 16);
            }
            f.block(Blocks.gravel, 0);
            checkGather(f, f.y, .6f, 308);
        }
    }

    private static void checkGather(SurvivalFixture f, int y, float hardness, int steps) {
        net.minecraft.block.Block block = f.world.getBlock(f.x, y, f.z);
        float progress = block.getPlayerRelativeBlockHardness(f.player, f.world, f.x, y, f.z);
        require(
            Math.abs(progress - 1f / (512f * hardness)) < .000001f,
            "Gather speed " + block + " progress=" + progress);
        f.manager.onBlockClicked(f.x, y, f.z, 1);
        f.manager.uncheckedTryHarvestBlock(f.x, y, f.z);
        for (int i = 1; i < steps - 1; i++) {
            f.next();
            f.manager.updateBlockRemoving();
        }
        require(f.world.getBlock(f.x, y, f.z) == block && f.spawned == 0, "Premature gather");
        float cost = f.state.getHunger();
        f.manager.cancelDestroyingBlock(f.x, y, f.z);
        f.manager.uncheckedTryHarvestBlock(f.x, y, f.z);
        f.next();
        f.manager.updateBlockRemoving();
        require(
            f.world.getBlock(f.x, y, f.z) == block && f.spawned == 0 && f.state.getHunger() == cost,
            "Canceled gather kept running");
        f.manager.onBlockClicked(f.x, y, f.z, 1);
        for (int i = 1; i < steps; i++) {
            f.next();
            f.manager.updateBlockRemoving();
        }
        require(f.world.getBlock(f.x, y, f.z) == block, "Missing FINISH");
        f.manager.uncheckedTryHarvestBlock(f.x, y, f.z);
        require(f.world.isAirBlock(f.x, y, f.z) && f.spawned <= 1, "Full gather failed or duplicated drops " + block);
        int count = f.spawned;
        f.manager.uncheckedTryHarvestBlock(f.x, y, f.z);
        require(f.spawned == count, "Repeated FINISH duplicated drops");
    }
}
