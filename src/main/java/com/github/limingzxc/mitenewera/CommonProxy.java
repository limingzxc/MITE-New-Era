package com.github.limingzxc.mitenewera;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.HostRuleTestCommand;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        MiteNewEra.LOG.info("{} {} initializing", MiteNewEra.NAME, Tags.VERSION);
    }

    public void init(FMLInitializationEvent event) {
        PlayerStateModule.registerCommon();
        PlayerStateNetwork.registerServerHandlers();
    }

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {
        if (Boolean.getBoolean("mitenewera.enableHostTests")) {
            event.registerServerCommand(new HostRuleTestCommand());
        }
    }
}
