package com.github.limingzxc.mitenewera.item.repair;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;

import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;
import com.mojang.authlib.GameProfile;

/** D05-02. Exercise the additional three timed wood variants in vanilla grids. */
public final class WoodBypassHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "D05-02-wood-bypass";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNEWood"),
            new ItemInWorldManager(world));
        player.addExperience(200);
        player.inventory.setInventorySlotContents(0, new ItemStack(Items.apple, 3));
        for (Container grid : new Container[] { new ContainerPlayer(player.inventory, false, player),
            new ContainerWorkbench(player.inventory, world, 0, 80, 0) }) {
            int slots = grid instanceof ContainerPlayer ? 4 : 9;
            for (int wood = 1; wood <= 3; wood++) {
                for (int slot = 0; slot < slots; slot++) {
                    ItemStack[] inputs = new ItemStack[slots];
                    inputs[slot] = new ItemStack(Blocks.log, 6, wood);
                    String scenario = slots + " slots: log " + wood + " in " + slot;
                    CopperBypassHostCheck.reject(player, grid, scenario, inputs);
                    inputs[slot].setStackDisplayName("Named log");
                    CopperBypassHostCheck.reject(player, grid, "Named " + scenario, inputs);
                }
            }
            for (int wood = 0; wood < 2; wood++) {
                for (int slot = 0; slot < slots; slot++) {
                    ItemStack[] inputs = new ItemStack[slots];
                    inputs[slot] = new ItemStack(Blocks.log2, 1, wood);
                    CopperBypassHostCheck.reject(player, grid, "Unmapped log2 " + wood, inputs);
                }
            }
        }
    }
}
