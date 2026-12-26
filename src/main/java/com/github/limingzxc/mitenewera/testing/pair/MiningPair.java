package com.github.limingzxc.mitenewera.testing.pair;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;

import com.github.limingzxc.mitenewera.crafting.trial.TrialInventory;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.trial.CopperOre;

/** C03-04/06. Recover mining charges from the production snapshot independently of movement packet frequency. */
final class MiningPair {

    static final int X = 7, Y = 64, Z = 9;

    // The level-zero trial pick contributes 7 / (512 * 2.5) on the click and each subsequent update.
    static final int COPPER_UPDATES = 182;

    private MiningPair() {}

    static Block target() {
        return PairSession.copperSync() ? CopperOre.BLOCK : Blocks.gravel;
    }

    static void equip(EntityPlayerMP player) {
        ItemStack pickaxe = new ItemStack(TrialInventory.item(CopperPickaxeItem.REGISTRY_NAME));
        player.inventory.setInventorySlotContents(0, pickaxe);
        player.inventoryContainer.detectAndSendChanges();
    }

    static boolean matches(EntityPlayer player, boolean a, boolean finished) {
        if (player.worldObj.getBlock(X, Y, Z) != (finished ? Blocks.air : target())) return false;
        ItemStack held = player.getHeldItem();
        if (!PairSession.copperSync() || !a) return held == null;
        return held != null && held.getItem() instanceof CopperPickaxeItem
            && held.stackSize == 1
            && player.inventory.currentItem == 0
            && held.getItemDamage() == (finished ? 250 : 0);
    }

    static float baseline(boolean a) {
        return !a ? 1.5f : PairSession.copperSync() ? 0 : .5f;
    }

    static String describe(EntityPlayer player, boolean a) {
        String detail = "charges=" + charges(player, a);
        if (!PairSession.copperSync()) return detail;
        int damage = player.getHeldItem() == null ? -1
            : player.getHeldItem()
                .getItemDamage();
        return detail + " damage=" + damage + " air=" + player.worldObj.isAirBlock(X, Y, Z);
    }

    static int charges(EntityPlayer player, boolean a) {
        if (!JumpSyncPairServer.seeded(player, a)) throw new AssertionError(PairState.describe(player));
        PlayerState state = PlayerStateModule.get(player);
        if (PairSession.copperSync() && state.getRawXp() != 0) throw new AssertionError(PairState.describe(player));
        float extra = state.getHunger() - baseline(a) - (100000 - state.getProtein()) * .002f;
        int paid = Math.round(extra / .01f);
        int maximum = PairSession.copperSync() ? 100 + COPPER_UPDATES : 100;
        if (paid < 0 || paid > maximum || Math.abs(extra - paid * .01f) > .001f) {
            throw new AssertionError("Invalid dig cost " + extra + " " + PairState.describe(player));
        }
        return paid;
    }
}
