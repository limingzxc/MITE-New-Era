package com.github.limingzxc.mitenewera.item.repair;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerRepair;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.item.HighDurabilityTestItems;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** Real crafting and transformed anvil containers; no live inventory or world blocks are changed. */
public final class VanillaRepairHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "C01-02-vanilla-repair-guard";
    }

    @Override
    public void verify(HostTestContext context) {
        require(context.getWorld() instanceof WorldServer, "A real server world is required");
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNERepairFixture"),
            new ItemInWorldManager(world));
        player.capabilities.isCreativeMode = true;
        ItemStack tool = HighDurabilityTestItems.sample()
            .createStack(1, 7);
        tool.setItemDamage(65535);
        tool.getTagCompound()
            .setString("quality", "fine");
        NBTTagCompound saved = tool.writeToNBT(new NBTTagCompound());

        for (int size : new int[] { 2, 3 }) {
            InventoryCrafting grid = new InventoryCrafting(new Container() {

                @Override
                public boolean canInteractWith(net.minecraft.entity.player.EntityPlayer actor) {
                    return true;
                }
            }, size, size);
            grid.setInventorySlotContents(0, tool.copy());
            grid.setInventorySlotContents(1, tool.copy());
            require(
                CraftingManager.getInstance()
                    .findMatchingRecipe(grid, world) == null,
                "Protected tool entered " + size + "x" + size + " repair");
            require(
                saved.equals(
                    grid.getStackInSlot(0)
                        .writeToNBT(new NBTTagCompound())),
                "Crafting lookup changed input");
            require(
                saved.equals(
                    grid.getStackInSlot(1)
                        .writeToNBT(new NBTTagCompound())),
                "Crafting lookup changed second input");
        }

        ContainerRepair anvil = new ContainerRepair(player.inventory, world, 0, 80, 0, player);
        // A vanilla-only rename must still work, establishing that the guard is selective.
        anvil.getSlot(0)
            .putStack(new ItemStack(Items.iron_sword));
        anvil.updateItemName("ordinary vanilla item");
        require(
            anvil.getSlot(2)
                .getHasStack() && anvil.maximumCost > 0,
            "Vanilla control rename was blocked");
        // Replacing that valid quote with a protected input must clear stale output and costs.
        anvil.getSlot(0)
            .putStack(tool.copy());
        assertBlocked(anvil, player);
        anvil.getSlot(1)
            .putStack(tool.copy());
        assertBlocked(anvil, player);
        require(
            saved.equals(
                anvil.getSlot(0)
                    .getStack()
                    .writeToNBT(new NBTTagCompound())),
            "Anvil changed protected input NBT");
        anvil.getSlot(0)
            .putStack(new ItemStack(Items.iron_sword));
        assertBlocked(anvil, player);
        require(
            saved.equals(
                anvil.getSlot(1)
                    .getStack()
                    .writeToNBT(new NBTTagCompound())),
            "Anvil changed protected right input NBT");
        anvil.getSlot(1)
            .putStack(null);
        anvil.updateItemName("vanilla restored");
        require(
            anvil.getSlot(2)
                .getHasStack(),
            "Guard remained stuck after protected inputs were removed");
    }

    private static void assertBlocked(ContainerRepair anvil, EntityPlayerMP player) {
        require(
            !anvil.getSlot(2)
                .getHasStack(),
            "Protected anvil output was exposed");
        require(
            !anvil.getSlot(2)
                .canTakeStack(player),
            "Creative player could take protected output");
        require(anvil.maximumCost == 0 && anvil.stackSizeToBeUsedInRepair == 0, "Stale anvil quote survived");
        NBTTagCompound left = stackData(
            anvil.getSlot(0)
                .getStack());
        NBTTagCompound right = stackData(
            anvil.getSlot(1)
                .getStack());
        NBTTagList inventory = player.inventory.writeToNBT(new NBTTagList());
        int xp = player.experienceTotal;
        int level = player.experienceLevel;
        int score = player.getScore();
        for (int[] click : new int[][] { { 0, 0 }, { 0, 1 }, { 0, 2 }, { 1, 4 } }) {
            anvil.slotClick(2, click[0], click[1], player);
            require(
                left.equals(
                    stackData(
                        anvil.getSlot(0)
                            .getStack()))
                    && right.equals(
                        stackData(
                            anvil.getSlot(1)
                                .getStack())),
                "Empty output click changed anvil inputs");
            require(
                inventory.equals(player.inventory.writeToNBT(new NBTTagList()))
                    && player.inventory.getItemStack() == null,
                "Empty output click changed inventory or cursor");
            require(
                player.experienceTotal == xp && player.experienceLevel == level && player.getScore() == score,
                "Empty output click charged experience");
        }
    }

    private static NBTTagCompound stackData(ItemStack stack) {
        return stack == null ? new NBTTagCompound() : stack.writeToNBT(new NBTTagCompound());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
