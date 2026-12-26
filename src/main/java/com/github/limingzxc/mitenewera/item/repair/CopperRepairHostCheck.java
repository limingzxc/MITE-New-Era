package com.github.limingzxc.mitenewera.item.repair;

import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.common.util.FakePlayer;

import com.github.limingzxc.mitenewera.MiteNewEra;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.item.damage.CopperPickaxeItem;
import com.github.limingzxc.mitenewera.item.repair.CopperRepairSession.Station;
import com.github.limingzxc.mitenewera.item.repair.CopperRepairSession.Ticket;
import com.github.limingzxc.mitenewera.item.repair.RepairQuoteRules.Context;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.registry.GameRegistry;

/** E04-07. Two server inventories share an isolated anvil. Cost and wear ratio are fixture inputs only. */
public final class CopperRepairHostCheck implements HostRuleCheck {

    private static final int TOOL = 3, MATERIAL = 12;
    private static final Context READY = new Context(4, 2, false, false, true);

    @Override
    public String id() {
        return "E04-07-copper-repair-claim";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        checkClaims(world);
        checkStale(world);
        checkBoundaries(world);
    }

    private static void checkClaims(WorldServer world) {
        FakePlayer a = player(world, "MNERepairA", 3000, 3);
        FakePlayer b = player(world, "MNERepairB", 2200, 1);
        Station station = new Station(world, 4, 96800, 4, 1, 1);
        CopperRepairSession first = session(a, station);
        CopperRepairSession second = session(b, station);
        Ticket one = first.preview(READY);
        Ticket two = second.preview(READY);
        require(one != null && two != null, "Both players should have a preview");
        require(
            one.output()
                .getItemDamage() == 600,
            "Wrong first batch preview");
        one.output()
            .setStackDisplayName("changed preview");
        require(!second.claim(one, READY), "Foreign ticket accepted");
        verifyInventory(a, 3000, 3);
        require(
            station.state()
                .getDamage() == 96800,
            "Preview wore the station");
        require(first.claim(one, READY), "First request rejected");
        require(!first.claim(one, READY) && !second.claim(two, READY), "Duplicate or stale claim");
        verifyInventory(a, 600, 1);
        verifyInventory(b, 2200, 1);
        require(
            station.state()
                .getDamage() == 99200
                && station.state()
                    .getStage() == 1,
            "First wear");
        require(first.claim(first.preview(READY), READY), "Tail rejected");
        verifyInventory(a, 0, 0);
        require(
            station.state()
                .getDamage() == 99800,
            "Tail did not wear exactly 600");
        require(second.claim(second.preview(READY), READY), "Fresh limited claim rejected");
        verifyInventory(b, 1000, 0);
        require(
            station.state()
                .getDamage() == 101000,
            "Single nugget wear");
        NBTTagList saved = b.inventory.writeToNBT(new NBTTagList());
        FakePlayer restored = player(world, "MNERepairLoad", 50, 3);
        restored.inventory.readFromNBT(saved);
        verifyInventory(restored, 1000, 0);
        require(
            AnvilWearNbt.read(
                AnvilWearNbt.write(
                    4,
                    station.state()
                        .getDamage()),
                4)
                .getDamage() == 101000,
            "Lost station wear after claim");
    }

    private static void checkStale(WorldServer world) {
        FakePlayer player = player(world, "MNERepairSwap", 2000, 4);
        Station station = new Station(world, 4, 0, 4, 1, 1);
        CopperRepairSession session = session(player, station);
        Ticket old = session.preview(READY);
        Ticket current = session.preview(READY);
        require(!session.claim(old, READY), "Superseded preview accepted");
        session.cancel();
        require(!session.claim(current, READY), "Cancelled request accepted");
        ItemStack[] contents = player.inventory.mainInventory;
        for (int slot : new int[] { TOOL, MATERIAL }) {
            Ticket changed = session.preview(READY);
            contents[slot] = contents[slot].copy();
            require(!session.claim(changed, READY), "Replacement stack accepted");
        }
        Ticket retagged = session.preview(READY);
        contents[TOOL].setStackDisplayName("swap");
        require(!session.claim(retagged, READY), "Changed tag accepted");
        contents[TOOL] = pick(2000);
        Ticket resized = session.preview(READY);
        contents[MATERIAL].stackSize--;
        require(!session.claim(resized, READY), "Changed count accepted");
        contents[MATERIAL].stackSize++;
        require(!session.claim(resized, READY), "Rejected ticket revived");
        Ticket denied = session.preview(READY);
        require(!session.claim(denied, new Context(4, 1, false, false, true)), "Lost quality ignored");
        require(!session.claim(denied, READY), "Stale permission reused");
        require(!session.claim(session.preview(READY), new Context(4, 2, true, false, true)), "Lost skill ignored");
        Ticket creative = session.preview(READY);
        player.capabilities.isCreativeMode = true;
        require(!session.claim(creative, READY) && session.preview(READY) == null, "Creative request");
        player.capabilities.isCreativeMode = false;
        verifyInventory(player, 2000, 4);
        require(
            station.state()
                .getDamage() == 0,
            "Rejected request wore the anvil");
    }

    private static void checkBoundaries(WorldServer world) {
        FakePlayer player = player(world, "MNERepairEnd", 601, 2);
        Station station = new Station(world, 4, 198399, 4, 1, 1);
        CopperRepairSession session = session(player, station);
        require(session.preview(null) == null, "No context");
        require(session.preview(new Context(8, 2, false, false, true)) == null, "Wrong station");
        require(session(player, new Station(world, 4, 1, 0, 1, 1)).preview(READY) == null, "Unknown cost");
        require(session(player, new Station(world, 4, 1, 4, 1, 2)).preview(READY) == null, "Unresolved ratio");
        ItemStack[] contents = player.inventory.mainInventory;
        contents[MATERIAL].stackSize = contents[MATERIAL].getMaxStackSize() + 1;
        require(session.preview(READY) == null, "Overstack accepted");
        contents[MATERIAL] = nuggets(2);
        contents[MATERIAL].setStackDisplayName("tagged");
        require(session.preview(READY) == null, "Tagged material accepted");
        contents[MATERIAL] = nuggets(2);
        verifyInventory(player, 601, 2);
        require(session.claim(session.preview(READY), READY), "Final claim failed");
        require(
            station.state()
                .isDestroyed()
                && station.state()
                    .getDamage() == 198400,
            "Station not destroyed");
        verifyInventory(player, 0, 1);
        contents[TOOL] = pick(601);
        require(session.preview(READY) == null, "Destroyed station reused");
        verifyInventory(player, 601, 1);
    }

    private static CopperRepairSession session(FakePlayer player, Station station) {
        return new CopperRepairSession(player, station, TOOL, MATERIAL);
    }

    private static FakePlayer player(WorldServer world, String name, int damage, int count) {
        FakePlayer player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), name));
        player.theItemInWorldManager.setGameType(GameType.SURVIVAL);
        PlayerState state = PlayerStateModule.getOrCreate(player);
        state.changeExperience(40, false, player.getHealth());
        ProgressionBridge.projectVanillaFields(player, state);
        player.inventory.mainInventory[TOOL] = pick(damage);
        player.inventory.mainInventory[MATERIAL] = nuggets(count);
        return player;
    }

    private static void verifyInventory(FakePlayer player, int damage, int count) {
        require(
            PlayerStateModule.getOrCreate(player)
                .getRawXp() == 40 && player.experienceTotal == 40
                && player.experienceLevel == 1,
            "Raw XP or level changed");
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            ItemStack actual = player.inventory.mainInventory[i];
            if (i == TOOL) {
                require(
                    actual != null && pick(damage).writeToNBT(new NBTTagCompound())
                        .equals(actual.writeToNBT(new NBTTagCompound())),
                    "Wrong pickaxe, damage or tag");
            } else {
                ItemStack expected = i == MATERIAL && count > 0 ? nuggets(count) : null;
                require(ItemStack.areItemStacksEqual(expected, actual), "Wrong inventory slot " + i);
            }
        }
    }

    private static ItemStack pick(int damage) {
        ItemStack tool = new ItemStack(GameRegistry.findItem(MiteNewEra.MODID, CopperPickaxeItem.REGISTRY_NAME));
        tool.setItemDamage(damage);
        tool.setStackDisplayName("preserved");
        return tool;
    }

    private static ItemStack nuggets(int count) {
        return new ItemStack(R196ContentItems.requireItem(R196ContentItems.COPPER_NUGGET), count, 0);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
