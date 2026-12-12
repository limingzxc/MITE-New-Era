package com.github.limingzxc.mitenewera;

import com.github.limingzxc.mitenewera.item.HighDurabilityTestItems;
import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.testing.A01StartupHostCheck;
import com.github.limingzxc.mitenewera.testing.HostRuleTestCommand;
import com.github.limingzxc.mitenewera.testing.HostRuleTestRunner;
import com.github.limingzxc.mitenewera.testing.HostTestAutomation;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        MiteNewEra.LOG.info("{} {} initializing", MiteNewEra.NAME, Tags.VERSION);
        HighDurabilityTestItems.registerIfEnabled();
    }

    public void init(FMLInitializationEvent event) {
        PlayerStateModule.registerCommon();
        PlayerStateNetwork.registerServerHandlers();
        HostRuleTestRunner.register(new A01StartupHostCheck());
    }

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {
        if (Boolean.getBoolean("mitenewera.enableHostTests")) {
            event.registerServerCommand(new HostRuleTestCommand());
        }
        HighDurabilityTestItems.registerCommand(event);
    }

    public void serverStarted() {
        HostTestAutomation.runIfEnabled();
    }

    public void serverStopped() {
        PlayerStateModule.resetServerState();
    }
}
