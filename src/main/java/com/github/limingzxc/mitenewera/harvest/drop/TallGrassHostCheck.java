package com.github.limingzxc.mitenewera.harvest.drop;

import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.X;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.Y;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.Z;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.expect;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.require;

import java.util.UUID;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.Explosion;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** GATHER-002. Check both the Forge candidate and what the player can actually collect. */
public final class TallGrassHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C04-03-tall-grass-seeds";
    }

    @Override
    public void verify(HostTestContext context) {
        try (HarvestDropFixture fixture = new HarvestDropFixture(context, Blocks.tallgrass)) {
            bareHand(fixture);
            fixture.mineWith(1, null, 0, false, 5, 0);
            EntityItem seed = fixture.output(Items.wheat_seeds, 0);
            seed.delayBeforeCanPickup = 0;
            seed.onCollideWithPlayer(fixture.player);
            require(seed.isDead, "Player could not pick up the seed");
            ItemStack picked = fixture.player.getHeldItem();
            expect(picked, Items.wheat_seeds, 0);
            require(fixture.world.setBlock(X, Y - 1, Z, Blocks.farmland, 7, 3), "Cannot prepare farmland");
            require(
                picked.tryPlaceItemIntoWorld(fixture.player, fixture.world, X, Y - 1, Z, 1, .5F, 1F, .5F),
                "Harvested seed cannot be planted");
            require(
                fixture.world.getBlock(X, Y, Z) == Blocks.wheat && picked.stackSize == 0
                    && !fixture.player.isUsingItem(),
                "Expected one planted crop and no meal");
            fixture.world.setBlockToAir(X, Y, Z);
            fixture.world.setBlock(X, Y - 1, Z, Blocks.dirt);
            for (int miss = 1; miss < 5; miss++) {
                fixture.mineWith(1, null, 0, false, 5, miss);
                fixture.noDrop();
            }
            fixture.mine(1, 3, false, 5, 0);
            fixture.output(Items.wheat_seeds, 0);
            for (int subtype : new int[] { 0, 2, 15 }) {
                fixture.mineWith(subtype, null, 0, false);
                fixture.noDrop();
            }
            for (int damage : new int[] { 0, Items.shears.getMaxDamage() }) {
                fixture.mineWith(1, new ItemStack(Items.shears, 1, damage), 0, false);
                fixture.sheared(1);
            }
            nonPlayer(fixture);
            fixture.cancelBreak = true;
            fixture.mineWith(1, null, 0, false);
            fixture.cancelBreak = false;
            fixture.clearDrops = true;
            fixture.mineWith(1, null, 0, false, 5, 0);
            fixture.suppressed(Items.wheat_seeds);
            fixture.clearDrops = false;
            fixture.world.getGameRules()
                .setOrCreateGameRule("doTileDrops", "false");
            fixture.mineWith(1, null, 0, false, 5, 0);
            fixture.suppressed(Items.wheat_seeds);
        }
    }

    private static void bareHand(HarvestDropFixture fixture) {
        ItemInWorldManager manager = fixture.player.theItemInWorldManager;
        fixture.player.onGround = true;
        PlayerState state = PlayerStateModule.getOrCreate(fixture.player);
        state.setFoodState(1, 1, 0, 0, 0, 0);
        long start = fixture.world.getTotalWorldTime();
        try {
            fixture.prepare(1);
            float hardness = Blocks.tallgrass.getBlockHardness(fixture.world, X, Y, Z);
            float progress = Blocks.tallgrass.getPlayerRelativeBlockHardness(fixture.player, fixture.world, X, Y, Z);
            require(
                hardness == .03f && progress * 15 < 1 && progress * 16 >= 1,
                "Expected 16 bare-hand grass samples, hardness=" + hardness + ", progress=" + progress);
            manager.onBlockClicked(X, Y, Z, 1);
            require(fixture.world.getBlock(X, Y, Z) == Blocks.tallgrass, "Bare hand instantly broke ordinary grass");
            manager.cancelDestroyingBlock(X, Y, Z);
            fixture.world.getWorldInfo()
                .incrementTotalWorldTime(start + 1);
            manager.updateBlockRemoving();
            require(
                fixture.world.getBlock(X, Y, Z) == Blocks.tallgrass && state.getHunger() == 0,
                "Cancelled grass dig changed the block or charged hunger");
            fixture.noDrop();
            cancelledFinish(fixture, state, Y);
            state.setFoodState(0, 0, 0, 0, 0, 0);
            require(
                Blocks.tallgrass.getPlayerRelativeBlockHardness(fixture.player, fixture.world, X, Y, Z) == 0
                    && !manager.tryHarvestBlock(X, Y, Z),
                "Grass bypassed the positive-hardness energy gate");
            state.setFoodState(1, 1, 0, 0, 0, 0);
            manager.onBlockClicked(X, Y, Z, 1);
            // Forge counts the opening click in its progress but only the following 15 updates carry a fee.
            for (int i = 1; i < 15; i++) {
                tick(fixture);
                if (i == 10) {
                    // Eleven samples exceed Forge's usual 70% threshold. Neither request may skip the rest.
                    manager.uncheckedTryHarvestBlock(X, Y, Z);
                    manager.uncheckedTryHarvestBlock(X, Y, Z);
                }
                require(fixture.world.getBlock(X, Y, Z) == Blocks.tallgrass, "Grass completed early after restart");
                require(Math.abs(state.getHunger() - .01f * i) < .00001f, "Wrong grass update fee");
            }
            fixture.scripted(() -> tick(fixture), 5, 0);
            tick(fixture);
            require(
                fixture.world.isAirBlock(X, Y, Z) && Math.abs(state.getHunger() - .15f) < .00001f,
                "Wrong grass dig duration or cost after restart");
            fixture.output(Items.wheat_seeds, 0);
            fixture.prepare(1);
            doubleGrass(fixture, state);
            for (int metadata : new int[] { 0, 2 }) {
                fixture.prepare(metadata);
                require(Blocks.tallgrass.getBlockHardness(fixture.world, X, Y, Z) == 0, "Non-grass hardness changed");
            }
        } finally {
            fixture.world.getWorldInfo()
                .incrementTotalWorldTime(start);
        }
    }

    private static void tick(HarvestDropFixture fixture) {
        fixture.world.getWorldInfo()
            .incrementTotalWorldTime(fixture.world.getTotalWorldTime() + 1);
        fixture.player.theItemInWorldManager.updateBlockRemoving();
    }

    private static void cancelledFinish(HarvestDropFixture fixture, PlayerState state, int y) {
        ItemInWorldManager manager = fixture.player.theItemInWorldManager;
        float paid = state.getHunger();
        for (boolean queued : new boolean[] { true, false }) {
            manager.onBlockClicked(X, y, Z, 1);
            if (queued) {
                manager.uncheckedTryHarvestBlock(X, y, Z);
                for (int i = 0; i < 4; i++) tick(fixture);
                paid += .04f;
            }
            manager.cancelDestroyingBlock(X, y, Z);
            for (int i = 0; i < 24; i++) tick(fixture);
            if (!queued) manager.uncheckedTryHarvestBlock(X, y, Z);
            require(
                !fixture.world.isAirBlock(X, y, Z) && Math.abs(state.getHunger() - paid) < .00001f,
                "Cancelled grass dig still completed or charged at y=" + y + ", queued=" + queued);
            fixture.noDrop();
        }
    }

    private static void doubleGrass(HarvestDropFixture fixture, PlayerState state) {
        float hardness = Blocks.tallgrass.getBlockHardness(fixture.world, X, Y, Z);
        float progress = Blocks.tallgrass.getPlayerRelativeBlockHardness(fixture.player, fixture.world, X, Y, Z);
        require(hardness > 0 && progress > 0 && progress < 1, "Missing sustained grass dig");
        require(fixture.world.isAirBlock(X, Y + 1, Z), "Double grass fixture occupied");
        fixture.world.setBlockToAir(X, Y, Z);
        try {
            Blocks.double_plant.func_149889_c(fixture.world, X, Y, Z, 2, 2);
            ItemInWorldManager manager = fixture.player.theItemInWorldManager;
            for (int y : new int[] { Y, Y + 1 }) {
                require(
                    Blocks.double_plant.getBlockHardness(fixture.world, X, y, Z) == hardness
                        && Blocks.double_plant.getPlayerRelativeBlockHardness(fixture.player, fixture.world, X, y, Z)
                            == progress,
                    "Double grass hardness or progress differs at y=" + y);
                cancelledFinish(fixture, state, y);
                state.setFoodState(0, 0, 0, 0, 0, 0);
                require(
                    !manager.tryHarvestBlock(X, y, Z) && fixture.world.getBlock(X, Y, Z) == Blocks.double_plant
                        && fixture.world.getBlock(X, Y + 1, Z) == Blocks.double_plant,
                    "Double grass lost a half on cancellation or empty energy");
                state.setFoodState(1, 1, 0, 0, 0, 0);
            }
            for (int variant : new int[] { 0, 1, 3, 4, 5 }) {
                fixture.world.setBlockMetadataWithNotify(X, Y, Z, variant, 2);
                require(
                    Blocks.double_plant.getBlockHardness(fixture.world, X, Y, Z) == 0
                        && Blocks.double_plant.getBlockHardness(fixture.world, X, Y + 1, Z) == 0,
                    "Double flower or fern hardness changed");
            }
        } finally {
            fixture.world.setBlock(X, Y + 1, Z, Blocks.air, 0, 2);
            fixture.world.setBlock(X, Y, Z, Blocks.air, 0, 2);
        }
    }

    private static void nonPlayer(HarvestDropFixture fixture) {
        fixture.prepare(1);
        fixture.scripted(() -> require(fixture.world.func_147480_a(X, Y, Z, true), "Removal failed"));
        fixture.ordinaryEvent(1, null);
        fixture.noDrop();

        fixture.prepare(1);
        Explosion explosion = new Explosion(fixture.world, fixture.player, X, Y, Z, 1.0f);
        explosion.affectedBlockPositions.add(new ChunkPosition(X, Y, Z));
        fixture.scripted(() -> explosion.doExplosionB(false));
        fixture.ordinaryEvent(1, null);
        fixture.noDrop();

        fixture.prepare(1);
        FakePlayer machine = new FakePlayer(fixture.world, new GameProfile(UUID.randomUUID(), "MNEGrassBot"));
        fixture.world.setBlockToAir(X, Y, Z);
        fixture.scripted(() -> Blocks.tallgrass.harvestBlock(fixture.world, machine, X, Y, Z, 1));
        fixture.ordinaryEvent(1, machine);
        fixture.noDrop();

        fixture.prepare(1);
        fixture.player.theItemInWorldManager.setGameType(GameType.CREATIVE);
        fixture
            .scripted(() -> require(fixture.player.theItemInWorldManager.tryHarvestBlock(X, Y, Z), "Creative break"));
        fixture.noDrop();
        fixture.player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
    }
}
