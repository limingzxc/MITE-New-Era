package com.github.limingzxc.mitenewera;

public class ClientProxy extends CommonProxy {

    @Override
    public void init(cpw.mods.fml.common.event.FMLInitializationEvent event) {
        super.init(event);
        com.github.limingzxc.mitenewera.network.PlayerStateNetwork.registerClientHandler();
    }

    // Register client-only renderers and handlers here.

}
