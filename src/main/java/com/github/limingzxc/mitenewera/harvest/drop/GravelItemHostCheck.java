package com.github.limingzxc.mitenewera.harvest.drop;

import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.X;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.Y;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.Z;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.expect;
import static com.github.limingzxc.mitenewera.harvest.drop.HarvestDropFixture.require;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** C01-05, verify portable gravel with real silk-touch harvesting, pickup, inventory merging and placement. */
public final class GravelItemHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C01-05-gravel-item-metadata";
    }

    @Override
    public void verify(HostTestContext context) {
        try (HarvestDropFixture fixture = new HarvestDropFixture(context)) {
            Item gravel = Item.getItemFromBlock(Blocks.gravel);
            require(gravel.getHasSubtypes(), "Gravel must distinguish portable metadata");
            require(
                Item.getItemFromBlock(Blocks.stone)
                    .getMetadata(2) == 0,
                "Stone placement was changed");
            require(Blocks.stone.damageDropped(2) == 0, "Other blocks must retain their drop metadata");
            for (int metadata : new int[] { 0, 1, 2, 15 }) {
                int expected = metadata == 2 ? 2 : 0;
                require(Blocks.gravel.damageDropped(metadata) == expected, "Wrong ordinary gravel damage");
                fixture.mine(metadata, 0, true);
                EntityItem drop = fixture.output(gravel, expected);
                fixture.player.inventory.clearInventory(null, -1);
                fixture.player.inventory.setInventorySlotContents(0, new ItemStack(gravel, 1, 2 - expected));
                drop.delayBeforeCanPickup = 0;
                drop.onCollideWithPlayer(fixture.player);
                require(drop.isDead, "Player did not collect the actual entity");
                expect(fixture.player.inventory.getStackInSlot(0), gravel, 2 - expected);
                ItemStack picked = fixture.player.inventory.getStackInSlot(1);
                expect(picked, gravel, expected);
                ItemStack loaded = ItemStack.loadItemStackFromNBT(picked.writeToNBT(new NBTTagCompound()));
                expect(loaded, gravel, expected);
                place(fixture, loaded, expected);
            }
            place(fixture, new ItemStack(gravel, 1, 1), 0);
        }
    }

    private static void place(HarvestDropFixture fixture, ItemStack stack, int expected) {
        fixture.player.inventory.currentItem = 1;
        fixture.player.inventory.setInventorySlotContents(1, stack);
        require(
            stack.tryPlaceItemIntoWorld(fixture.player, fixture.world, X, Y - 1, Z, 1, .5f, 1f, .5f),
            "Fixture could not place the gravel stack");
        require(
            stack.stackSize == 0 && fixture.world.getBlock(X, Y, Z) == Blocks.gravel
                && fixture.world.getBlockMetadata(X, Y, Z) == expected,
            "Placement lost metadata or duplicated the item");
        fixture.world.setBlockToAir(X, Y, Z);
    }
}
