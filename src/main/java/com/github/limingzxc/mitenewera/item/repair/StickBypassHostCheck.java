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

/** D05-03. No vanilla plank pair can produce instant sticks in camp. */
public final class StickBypassHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "D05-03-stick-bypass";
    }

    @Override
    public void verify(HostTestContext context) {
        WorldServer world = (WorldServer) context.getWorld();
        EntityPlayerMP player = new EntityPlayerMP(
            MinecraftServer.getServer(),
            world,
            new GameProfile(UUID.randomUUID(), "MNESticksGrid"),
            new ItemInWorldManager(world));
        player.addExperience(200);
        player.inventory.setInventorySlotContents(0, new ItemStack(Items.apple, 3));
        for (Container grid : new Container[] { new ContainerPlayer(player.inventory, false, player),
            new ContainerWorkbench(player.inventory, world, 0, 80, 0) }) {
            int slots = grid instanceof ContainerPlayer ? 4 : 9;
            int width = slots == 4 ? 2 : 3;
            for (int upper = 0; upper <= 5; upper++) {
                for (int lower = 0; lower <= 5; lower++) {
                    for (int top = 0; top < slots - width; top++) {
                        ItemStack[] inputs = new ItemStack[slots];
                        inputs[top] = new ItemStack(Blocks.planks, 3, upper);
                        inputs[top + width] = new ItemStack(Blocks.planks, 6, lower);
                        String scenario = slots + " slots: planks " + upper + "/" + lower + " at " + top;
                        CopperBypassHostCheck.reject(player, grid, scenario, inputs);
                        inputs[top].setStackDisplayName("Named plank");
                        CopperBypassHostCheck.reject(player, grid, "Named " + scenario, inputs);
                    }
                }
            }
        }
    }
}
