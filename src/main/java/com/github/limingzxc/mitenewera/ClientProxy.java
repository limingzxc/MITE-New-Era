package com.github.limingzxc.mitenewera;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

import com.github.limingzxc.mitenewera.client.crafting.TrialWorkbenchGui;
import com.github.limingzxc.mitenewera.client.entity.GhoulRenderer;
import com.github.limingzxc.mitenewera.client.hud.DebtLevelHud;
import com.github.limingzxc.mitenewera.client.hud.FoodHud;
import com.github.limingzxc.mitenewera.client.kiln.KilnGui;
import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.crafting.trial.TrialCrafting;
import com.github.limingzxc.mitenewera.entity.Ghoul;
import com.github.limingzxc.mitenewera.network.client.PlayerStateClientModule;
import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;
import com.github.limingzxc.mitenewera.testing.client.ClientStartupSmoke;
import com.github.limingzxc.mitenewera.testing.pair.PairClient;
import com.github.limingzxc.mitenewera.trial.client.CampLauncher;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.event.FMLInitializationEvent;

public class ClientProxy extends CommonProxy {

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == KilnContainer.GUI_ID) {
            KilnContainer kiln = KilnContainer.open(player, world, x, y, z);
            return kiln == null ? null : new KilnGui(kiln);
        }
        if (id != 1) return null;
        TrialContainer container = TrialCrafting.container(player, world, x, y, z);
        return container == null ? null : new TrialWorkbenchGui(container);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        RenderingRegistry.registerEntityRenderingHandler(Ghoul.class, new GhoulRenderer());
        PlayerStateClientModule.register();
        MinecraftForge.EVENT_BUS.register(new DebtLevelHud());
        MinecraftForge.EVENT_BUS.register(new FoodHud());
        ClientStartupSmoke.registerIfEnabled();
        PairClient.registerIfEnabled();
        CampLauncher.registerIfEnabled();
    }
}
