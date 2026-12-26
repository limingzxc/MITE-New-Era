package com.github.limingzxc.mitenewera.harvest.drop;

import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.X;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.Y;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.Z;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.require;

import java.util.UUID;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.Explosion;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** C04-02, deterministic P04 trajectories through ItemInWorldManager, Forge and live item entities. */
public final class GravelDropHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C04-02-gravel-drops";
    }

    @Override
    public void verify(HostTestContext context) {
        try (HarvestDropFixture fixture = new HarvestDropFixture(context)) {
            bareHand(fixture);
            Item gravel = Item.getItemFromBlock(Blocks.gravel);
            fixture.mine(0, 0, false, 12, 3);
            fixture.output(gravel, 0);
            fixture.mine(2, 3, false, 6, 3);
            fixture.output(gravel, 2);
            fixture.mine(1, 4, false);
            fixture.output(gravel, 0);
            fixture.mine(0, 4, false, 6, 2, 3, 1, 16, 0);
            fixture.output(Items.flint, 0);
            fixture.mine(2, 3, false, 6, 2, 3, 2, 16, 15);
            fixture.output(R196ContentItems.requireItem("flint_fragment"), 0);
            minerals(fixture);
            nonPlayer(fixture, gravel);
            fixture.cancelBreak = true;
            fixture.mine(0, 0, false);
            fixture.cancelBreak = false;
            fixture.clearDrops = true;
            fixture.mine(0, 0, false, 12, 2, 3, 1, 16, 0);
            fixture.suppressed(Items.flint);
            fixture.clearDrops = false;
            fixture.world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "false");
            fixture.mine(0, 0, false, 12, 3);
            fixture.suppressed(gravel);
        }
    }

    private static void tick(HarvestDropFixture fixture) {
        fixture.world.getWorldInfo()
            .incrementTotalWorldTime(fixture.world.getTotalWorldTime() + 1);
        fixture.player.theItemInWorldManager.updateBlockRemoving();
    }

    private static void bareHand(HarvestDropFixture fixture) {
        ItemInWorldManager manager = fixture.player.theItemInWorldManager;
        fixture.player.onGround = true;
        PlayerState state = PlayerStateModule.getOrCreate(fixture.player);
        long start = fixture.world.getTotalWorldTime();
        try {
            fixture.prepare(0);
            for (boolean pending : new boolean[] { true, false }) {
                state.setFoodState(1, 1, 0, 0, 0, 0);
                manager.onBlockClicked(X, Y, Z, 1);
                if (pending) manager.uncheckedTryHarvestBlock(X, Y, Z);
                for (int i = 0; i < 40; i++) tick(fixture);
                manager.cancelDestroyingBlock(X, Y, Z);
                for (int i = 0; i < 310; i++) tick(fixture);
                manager.uncheckedTryHarvestBlock(X, Y, Z);
                require(
                    fixture.world.getBlock(X, Y, Z) == Blocks.gravel && Math.abs(state.getHunger() - .4f) < .00001f,
                    "Aborted gravel still completed or charged, pending=" + pending);
                fixture.noDrop();
            }
            state.setFoodState(0, 0, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            tick(fixture);
            require(!manager.tryHarvestBlock(X, Y, Z) && state.getHunger() == 0, "Empty energy mined gravel");
            fixture.noDrop();
            state.setFoodState(1, 1, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            // Opening sample + 307 paid updates at the provisional Forge hardness of .6.
            for (int i = 1; i <= 306; i++) {
                tick(fixture);
                if (i == 220) {
                    manager.uncheckedTryHarvestBlock(X, Y, Z);
                    manager.uncheckedTryHarvestBlock(X, Y, Z);
                }
                require(fixture.world.getBlock(X, Y, Z) == Blocks.gravel, "Gravel broke early at update " + i);
            }
            fixture.scripted(() -> tick(fixture), 12, 0, 3, 0, 3, 1);
            manager.uncheckedTryHarvestBlock(X, Y, Z);
            tick(fixture);
            require(
                fixture.world.isAirBlock(X, Y, Z) && Math.abs(state.getHunger() - 3.07f) < .00001f,
                "Gravel finish or charge mismatch");
            pickup(fixture, R196ContentItems.requireItem("copper_nugget"));
            fixture.mineWith(0, null, 0, false, 12, 1, 3, 1, 16, 1);
            pickup(fixture, R196ContentItems.requireItem("flint_fragment"));
        } finally {
            fixture.world.getWorldInfo()
                .incrementTotalWorldTime(start);
        }
    }

    private static void pickup(HarvestDropFixture fixture, Item expected) {
        EntityItem drop = fixture.output(expected, 0);
        ItemStack[] slots = fixture.player.inventory.mainInventory;
        for (int i = 0; i < slots.length; i++) slots[i] = new ItemStack(Items.stick, 64);
        drop.delayBeforeCanPickup = 0;
        drop.onCollideWithPlayer(fixture.player);
        require(!drop.isDead && drop.getEntityItem().stackSize == 1, "Full inventory lost gravel material");
        slots[1] = null;
        drop.onCollideWithPlayer(fixture.player);
        require(drop.isDead, "Accepted gravel material remained in world");
        HarvestDropFixture.expect(slots[1], expected, 0);
        NBTTagList saved = fixture.player.inventory.writeToNBT(new NBTTagList());
        fixture.player.inventory.readFromNBT(saved);
        HarvestDropFixture.expect(fixture.player.inventory.mainInventory[1], expected, 0);
        java.util.Arrays.fill(fixture.player.inventory.mainInventory, null);
    }

    private static void minerals(HarvestDropFixture fixture) {
        Item[] ordinary = { R196ContentItems.requireItem("copper_nugget"),
            R196ContentItems.requireItem("silver_nugget"), Items.gold_nugget,
            R196ContentItems.requireItem("obsidian_fragment"), R196ContentItems.requireItem("emerald_shard"),
            R196ContentItems.requireItem("diamond_shard"), R196ContentItems.requireItem("mithril_nugget"),
            R196ContentItems.requireItem("adamantium_nugget") };
        Item quartz = R196ContentItems.requireItem("quartz_shard");
        for (int mineral = 0; mineral < ordinary.length; mineral++) {
            int[] draws = new int[4 + 2 * Math.min(7, mineral + 1)];
            draws[0] = 12;
            for (int i = 2; i < draws.length; i += 2) draws[i] = 3;
            if (mineral < 7) draws[draws.length - 1] = 1;
            fixture.mine(0, 0, false, draws);
            fixture.output(ordinary[mineral], 0);
            fixture.mine(2, 0, false, draws);
            fixture.output(mineral >= 3 && mineral <= 5 ? quartz : Items.gold_nugget, 0);
        }
    }

    private static void nonPlayer(HarvestDropFixture fixture, Item gravel) {
        fixture.prepare(2);
        fixture.scripted(() -> require(fixture.world.func_147480_a(X, Y, Z, true), "Non-player removal failed"));
        fixture.ordinaryEvent(2, null);
        fixture.output(gravel, 2);

        fixture.prepare(0);
        Explosion explosion = new Explosion(fixture.world, fixture.player, X, Y, Z, 1.0f);
        explosion.affectedBlockPositions.add(new ChunkPosition(X, Y, Z));
        fixture.scripted(() -> explosion.doExplosionB(false));
        require(fixture.world.isAirBlock(X, Y, Z), "Explosion did not remove gravel");
        fixture.ordinaryEvent(0, null);
        fixture.output(gravel, 0);

        fixture.prepare(0);
        FakePlayer machine = new FakePlayer(fixture.world, new GameProfile(UUID.randomUUID(), "MNEGravelBot"));
        fixture.world.setBlockToAir(X, Y, Z);
        fixture.scripted(() -> Blocks.gravel.harvestBlock(fixture.world, machine, X, Y, Z, 0));
        fixture.ordinaryEvent(0, machine);
        fixture.output(gravel, 0);
    }
}
