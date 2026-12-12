package com.github.limingzxc.mitenewera.testing;

import com.github.limingzxc.mitenewera.diagnostics.A01MixinDiagnostics;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.relauncher.Side;

/** Assertions on observations made by transformed, running host classes. */
public final class A01StartupHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "A01-live-startup-probe";
    }

    @Override
    public void verify(HostTestContext context) {
        boolean client = FMLCommonHandler.instance()
            .getSide() == Side.CLIENT;
        String expected = client ? "client-startGame-head" : "server-run-head";
        if (!A01MixinDiagnostics.observations()
            .contains(expected)) {
            throw new AssertionError("Transformed host did not record " + expected);
        }
        if (!client && A01MixinDiagnostics.observations()
            .contains("client-startGame-head")) {
            throw new AssertionError("Dedicated server loaded the client startup probe");
        }
    }
}
