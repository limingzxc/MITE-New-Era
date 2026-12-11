package com.github.limingzxc.mitenewera.network.client;

import com.github.limingzxc.mitenewera.network.PlayerStateNetwork;

/** Must only be called from ClientProxy. */
public final class PlayerStateClientModule {

    private PlayerStateClientModule() {}

    public static void register() {
        PlayerStateNetwork.registerClientHandler();
    }
}
