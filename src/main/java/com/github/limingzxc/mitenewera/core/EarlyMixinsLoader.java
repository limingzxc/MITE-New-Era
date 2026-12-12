package com.github.limingzxc.mitenewera.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;
import com.gtnewhorizon.gtnhmixins.builders.IMixins;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/** FML core entry point for the A01 early mixin group. */
@IFMLLoadingPlugin.MCVersion("1.7.10")
public final class EarlyMixinsLoader implements IFMLLoadingPlugin, IEarlyMixinLoader {

    public static final String REQUIRED_FAILURE_PROBE = "server.MixinMinecraftServer_A01RequiredFailureProbe";

    @Override
    public String[] getASMTransformerClass() {
        return null;
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() {
        return null;
    }

    @Override
    public String getMixinConfig() {
        return "mixins.mitenewera.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        return selectMixins(
            IMixins.getEarlyMixins(Mixins.class, loadedCoreMods),
            Boolean.getBoolean("mitenewera.verifyMixinFailure"),
            FMLLaunchHandler.side()
                .isServer());
    }

    /** Explicit inputs let tests verify the opt-in without mutating global JVM properties. */
    public static List<String> selectMixins(List<String> normalMixins, boolean verifyFailure, boolean dedicatedServer) {
        List<String> selected = new ArrayList<String>(normalMixins);
        if (verifyFailure && dedicatedServer) selected.add(REQUIRED_FAILURE_PROBE);
        return selected;
    }
}
