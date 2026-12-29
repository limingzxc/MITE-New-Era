package com.github.limingzxc.mitenewera;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import com.github.limingzxc.mitenewera.crafting.ToolBench;
import com.github.limingzxc.mitenewera.crafting.client.CraftPreview;
import com.github.limingzxc.mitenewera.furnace.FurnaceBlock;
import com.github.limingzxc.mitenewera.furnace.SurvivalFurnace;
import com.github.limingzxc.mitenewera.furnace.client.FurnaceScreen;

public class ClientProxy extends CommonProxy {

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == FurnaceBlock.GUI && world.getTileEntity(x, y, z) instanceof SurvivalFurnace)
            return new FurnaceScreen(player, (SurvivalFurnace) world.getTileEntity(x, y, z));
        if (id == ToolBench.GUI) return CraftPreview.open(player, world, x, y, z);
        return null;
    }

    @Override
    public void init(cpw.mods.fml.common.event.FMLInitializationEvent event) {
        super.init(event);
        com.github.limingzxc.mitenewera.network.client.PlayerStateClientModule.register();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.github.limingzxc.mitenewera.player.client.SurvivalHud());
        com.github.limingzxc.mitenewera.testing.client.ClientStartupSmoke.registerIfEnabled();
    }

    // Register client-only renderers and handlers here.

}
