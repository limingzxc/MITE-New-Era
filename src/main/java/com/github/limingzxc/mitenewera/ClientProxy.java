package com.github.limingzxc.mitenewera;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

import com.github.limingzxc.mitenewera.client.crafting.TrialWorkbenchGui;
import com.github.limingzxc.mitenewera.client.entity.GhoulRenderer;
import com.github.limingzxc.mitenewera.client.hud.DebtLevelHud;
import com.github.limingzxc.mitenewera.client.hud.FoodHud;
import com.github.limingzxc.mitenewera.client.kiln.KilnGui;
import com.github.limingzxc.mitenewera.core.LaunchMode;
import com.github.limingzxc.mitenewera.crafting.ToolBench;
import com.github.limingzxc.mitenewera.crafting.client.CraftPreview;
import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCrafting;
import com.github.limingzxc.mitenewera.entity.Ghoul;
import com.github.limingzxc.mitenewera.furnace.FurnaceBlock;
import com.github.limingzxc.mitenewera.furnace.SurvivalFurnace;
import com.github.limingzxc.mitenewera.furnace.client.FurnaceScreen;
import com.github.limingzxc.mitenewera.network.client.PlayerStateClientModule;
import com.github.limingzxc.mitenewera.player.client.SurvivalHud;
import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;
import com.github.limingzxc.mitenewera.testing.client.ClientStartupSmoke;
import com.github.limingzxc.mitenewera.testing.pair.PairClient;
import com.github.limingzxc.mitenewera.trial.client.CampLauncher;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.event.FMLInitializationEvent;

public class ClientProxy extends CommonProxy {

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (LaunchMode.trial()) {
            if (id == KilnContainer.GUI_ID) {
                KilnContainer kiln = KilnContainer.open(player, world, x, y, z);
                return kiln == null ? null : new KilnGui(kiln);
            }
            if (id != 1) return null;
            TrialContainer container = TrialCrafting.container(player, world, x, y, z);
            return container == null ? null : new TrialWorkbenchGui(container);
        } else {
            if (id == FurnaceBlock.GUI && world.getTileEntity(x, y, z) instanceof SurvivalFurnace)
                return new FurnaceScreen(player, (SurvivalFurnace) world.getTileEntity(x, y, z));
            if (id == ToolBench.GUI) return CraftPreview.open(player, world, x, y, z);
            return null;
        }
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        RenderingRegistry.registerEntityRenderingHandler(Ghoul.class, new GhoulRenderer());
        PlayerStateClientModule.register();
        if (LaunchMode.trial()) {
            MinecraftForge.EVENT_BUS.register(new DebtLevelHud());
            MinecraftForge.EVENT_BUS.register(new FoodHud());
        } else {
            MinecraftForge.EVENT_BUS.register(new SurvivalHud());
        }
        ClientStartupSmoke.registerIfEnabled();
        PairClient.registerIfEnabled();
        CampLauncher.registerIfEnabled();
    }
}
