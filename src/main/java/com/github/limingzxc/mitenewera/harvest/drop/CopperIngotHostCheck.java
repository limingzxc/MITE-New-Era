package com.github.limingzxc.mitenewera.harvest.drop;

import static com.github.limingzxc.mitenewera.crafting.trial.TrialCraftingHostCheck.ticks;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.X;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.Y;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.Z;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.expect;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.require;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCrafting;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** GATHER-001 to CRAFT-005. The fixture supplies gravel, rolls and a vanilla table, never copper or tools. */
public final class CopperIngotHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "G01-02-gravel-ingot";
    }

    @Override
    public void verify(HostTestContext context) {
        try (HarvestDropFixture fixture = new HarvestDropFixture(context)) {
            EntityPlayerMP player = fixture.player;
            Item nugget = R196ContentItems.requireItem("copper_nugget");
            Item ingot = R196ContentItems.requireItem("copper_ingot");
            player.inventory.currentItem = 1;
            for (int count = 1; count <= 9; count++) {
                require(player.getHeldItem() == null, "Mining hand must remain empty");
                fixture.mineWith(0, null, 0, false, 12, 0, 3, 0, 3, 1);
                EntityItem drop = fixture.output(nugget, 0);
                drop.delayBeforeCanPickup = 0;
                drop.onCollideWithPlayer(player);
                require(
                    drop.isDead && ItemStack
                        .areItemStacksEqual(player.inventory.getStackInSlot(0), new ItemStack(nugget, count)),
                    "Copper pickup did not merge exactly once");
            }
            require(fixture.world.setBlock(X, Y, Z, Blocks.crafting_table), "Could not place the table");
            TrialContainer hand = TrialCrafting.container(player, fixture.world, X, Y, Z);
            require(
                hand != null && hand.canInteractWith(player) && "trial_station".equals(hand.benchId()),
                "Expected an accessible hand grid");
            player.openContainer = hand;
            try {
                hand.slotClick(37, 0, 0, player);
                for (int slot = 1; slot <= 9; slot++) {
                    require(
                        !hand.getSlot(0)
                            .getHasStack(),
                        "Ingot preview before the ninth nugget");
                    hand.slotClick(slot, 1, 0, player);
                }
                require(player.inventory.getItemStack() == null, "Nuggets left on cursor");
                expect(
                    hand.getSlot(0)
                        .getStack(),
                    ingot,
                    0);
                int period = hand.period();
                require(period > 1 && period <= 10000, "Missing or unbounded first ingot order");
                hand.slotClick(0, 0, 0, player);
                ticks(player, period - 1);
                require(hand.running() && hand.elapsed() == period - 1, "Ingot was not timed");
                for (ItemStack stack : player.inventory.mainInventory) require(stack == null, "Early ingot output");
                for (int slot = 1; slot <= 9; slot++) expect(
                    hand.getSlot(slot)
                        .getStack(),
                    nugget,
                    0);
                ticks(player, 2);
                require(!hand.running() && player.inventory.getItemStack() == null, "Ingot order did not finish");
                for (int slot = 0; slot <= 9; slot++) require(
                    !hand.getSlot(slot)
                        .getHasStack(),
                    "Unconsumed input");
                expect(player.inventory.getStackInSlot(0), ingot, 0);
                for (int i = 1; i < player.inventory.mainInventory.length; i++) {
                    require(player.inventory.getStackInSlot(i) == null, "Duplicate ingot");
                }
                require(
                    PlayerStateModule.getOrCreate(player)
                        .getRawXp() == 0,
                    "First ingot required XP");
            } finally {
                player.closeContainer();
            }
        }
    }
}
