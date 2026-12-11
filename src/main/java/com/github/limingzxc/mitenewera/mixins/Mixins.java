package com.github.limingzxc.mitenewera.mixins;

import javax.annotation.Nonnull;

import com.gtnewhorizon.gtnhmixins.builders.IMixins;
import com.gtnewhorizon.gtnhmixins.builders.MixinBuilder;

/**
 * Central A01 patch inventory. Each entry has an explicit phase and side so a
 * client-only target is never loaded by the dedicated server class loader.
 */
public enum Mixins implements IMixins {

    /** Removable server startup probe used to prove the early loader is active. */
    A01_SERVER_STARTUP_PROBE(new MixinBuilder("A01 removable server startup probe")
        .addServerMixins("server.MixinMinecraftServer_A01StartupProbe")
        .setPhase(Phase.EARLY)),

    /** Removable client startup probe used to prove side filtering is active. */
    A01_CLIENT_STARTUP_PROBE(
        new MixinBuilder("A01 removable client startup probe").addClientMixins("client.MixinMinecraft_A01StartupProbe")
            .setPhase(Phase.EARLY)),

    /**
     * A02 transport sample: only explicitly marked items write an NBT-backed
     * auxiliary short. All other stacks retain the vanilla getItemDamage path.
     */
    A02_MARKED_STACK_TRANSPORT_AUX(new MixinBuilder("A02 marked-stack transport auxiliary sample")
        .addCommonMixins("network.MixinPacketBuffer_MarkedStackTransportAux")
        .setPhase(Phase.EARLY));

    private final MixinBuilder builder;

    Mixins(MixinBuilder builder) {
        this.builder = builder;
    }

    @Nonnull
    @Override
    public MixinBuilder getBuilder() {
        return builder;
    }
}
