package com.github.limingzxc.mitenewera.mixins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.core.EarlyMixinsLoader;
import com.github.limingzxc.mitenewera.core.LateMixinsLoader;
import com.github.limingzxc.mitenewera.core.Mixins;
import com.github.limingzxc.mitenewera.diagnostics.A01MixinDiagnostics;
import com.github.limingzxc.mitenewera.testing.A01StartupHostCheck;
import com.gtnewhorizon.gtnhmixins.builders.AbstractBuilder;

/** JVM checks for the loader contract; real client/server startup remains an integration check. */
public class A01MixinBootstrapTest {

    @Test
    public void diagnosticsAreDeduplicatedAndSnapshotIsSafe() {
        A01MixinDiagnostics.clearForTest();
        A01MixinDiagnostics.record("server-run-head");
        A01MixinDiagnostics.record("server-run-head");
        A01MixinDiagnostics.record("client-startGame-head");

        assertEquals(
            2,
            A01MixinDiagnostics.observations()
                .size());
        assertTrue(
            A01MixinDiagnostics.observations()
                .contains("server-run-head"));
        assertTrue(
            A01MixinDiagnostics.observations()
                .contains("client-startGame-head"));
    }

    @Test
    public void sideConfigsDeclareTheSameRefmapAndExplicitPackages() throws IOException {
        String early = resource("mixins.mitenewera.early.json");
        String late = resource("mixins.mitenewera.late.json");
        assertTrue(early.contains("\"package\": \"com.github.limingzxc.mitenewera.mixins\""));
        assertTrue(late.contains("\"package\": \"com.github.limingzxc.mitenewera.mixins\""));
        assertTrue(early.contains("mixins.mitenewera.refmap.json"));
        assertTrue(late.contains("mixins.mitenewera.refmap.json"));
    }

    @Test
    public void loadersExposeEarlyAndLateConfigNames() {
        assertEquals("mixins.mitenewera.early.json", new EarlyMixinsLoader().getMixinConfig());
        assertEquals("mixins.mitenewera.late.json", new LateMixinsLoader().getMixinConfig());
    }

    @Test
    public void ordinaryRuntimeClassesStayOutsideTheReservedMixinPackage() {
        for (Class<?> type : new Class<?>[] { EarlyMixinsLoader.class, LateMixinsLoader.class, Mixins.class,
            A01MixinDiagnostics.class, A01StartupHostCheck.class }) {
            assertTrue(
                type.getName() + " must not be in a configured Mixin package",
                !type.getName()
                    .startsWith("com.github.limingzxc.mitenewera.mixins."));
        }
    }

    @Test
    public void requiredFailureDrillIsExcludedByDefaultAndNeverSelectedForClients() {
        List<String> normal = Arrays.asList("server.MixinMinecraftServer_A01StartupProbe");
        assertEquals(normal, EarlyMixinsLoader.selectMixins(normal, false, true));
        assertEquals(normal, EarlyMixinsLoader.selectMixins(normal, true, false));
        assertEquals(1, normal.size());
    }

    @Test
    public void explicitDedicatedFailureDrillAddsOnlyItsMissingTargetProbe() {
        List<String> normal = Arrays.asList("server.MixinMinecraftServer_A01StartupProbe");
        assertEquals(
            Arrays.asList(normal.get(0), EarlyMixinsLoader.REQUIRED_FAILURE_PROBE),
            EarlyMixinsLoader.selectMixins(normal, true, true));
        assertEquals(1, normal.size());
    }

    @Test
    public void startupProbesAreExplicitlySeparatedBySideAndPhase() throws ReflectiveOperationException {
        AbstractBuilder server = Mixins.A01_SERVER_STARTUP_PROBE.getBuilder();
        AbstractBuilder client = Mixins.A01_CLIENT_STARTUP_PROBE.getBuilder();

        assertEquals("EARLY", readField(server, "phase").toString());
        assertEquals("EARLY", readField(client, "phase").toString());
        assertEquals("server.MixinMinecraftServer_A01StartupProbe", onlyEntry(readList(server, "serverClasses")));
        assertTrue(readList(server, "clientClasses").isEmpty());
        assertEquals("client.MixinMinecraft_A01StartupProbe", onlyEntry(readList(client, "clientClasses")));
        assertTrue(readList(client, "serverClasses").isEmpty());
        AbstractBuilder health = Mixins.E05_PLAYER_HEALTH_HUD.getBuilder();
        assertEquals("EARLY", readField(health, "phase").toString());
        assertEquals("client.MixinGuiIngameForge_PlayerHealth", onlyEntry(readList(health, "clientClasses")));
        assertTrue(readList(health, "serverClasses").isEmpty());
    }

    @Test
    public void a02TransactionObserverIsClientOnlyAndEarly() throws ReflectiveOperationException {
        AbstractBuilder observer = Mixins.A02_CLIENT_TRANSACTION_CONFIRMATION.getBuilder();
        assertEquals("EARLY", readField(observer, "phase").toString());
        assertEquals(
            "client.MixinNetHandlerPlayClient_A02Confirmation",
            onlyEntry(readList(observer, "clientClasses")));
        assertTrue(readList(observer, "serverClasses").isEmpty());
        org.spongepowered.asm.mixin.injection.Inject injection = com.github.limingzxc.mitenewera.mixins.client.MixinNetHandlerPlayClient_A02Confirmation.class
            .getDeclaredMethod(
                "mitenewera$recordA02Confirmation",
                net.minecraft.network.play.server.S32PacketConfirmTransaction.class,
                org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class)
            .getAnnotation(org.spongepowered.asm.mixin.injection.Inject.class);
        assertEquals(1, injection.require());
        assertEquals(
            "handleConfirmTransaction(Lnet/minecraft/network/play/server/S32PacketConfirmTransaction;)V",
            injection.method()[0]);
    }

    @Test
    public void criticalTargetMethodsArePresentInGeneratedRefmap() throws IOException {
        String refmap = resource("mixins.mitenewera.refmap.json");
        assertTrue(refmap.contains("MinecraftServer;run()V"));
        assertTrue(refmap.contains("Minecraft;func_71384_a()V"));
        assertTrue(refmap.contains("Block;func_149712_f(Lnet/minecraft/world/World;III)F"));
        assertTrue(refmap.contains("TileEntityHopper;func_145891_a(Lnet/minecraft/tileentity/IHopper;)Z"));
        assertTrue(
            refmap.contains(
                "NetHandlerPlayClient;func_147239_a(Lnet/minecraft/network/play/server/S32PacketConfirmTransaction;)V"));
    }

    @Test
    public void rowingRiderInputIsMappedForTheDedicatedServer() throws IOException {
        String refmap = resource("mixins.mitenewera.refmap.json");
        assertTrue(refmap.contains("EntityBoat;func_70071_h_()V"));
        assertTrue(refmap.contains("EntityLivingBase;field_70701_bs:F"));
    }

    @Test
    public void miningCostTargetsAreMappedForTheDedicatedServer() throws IOException {
        String refmap = resource("mixins.mitenewera.refmap.json");
        assertTrue(refmap.contains("ItemInWorldManager;func_73074_a(IIII)V"));
        assertTrue(refmap.contains("ItemInWorldManager;func_73075_a()V"));
        assertTrue(refmap.contains("ItemInWorldManager;func_73073_c(III)V"));
        assertTrue(refmap.contains("ItemInWorldManager;func_73084_b(III)Z"));
        assertTrue(
            refmap.contains(
                "Block;func_149737_a(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;III)F"));
    }

    @Test
    public void protectedAnvilAndProgressionPatchesStayCommonAndEarly() throws ReflectiveOperationException {
        for (Mixins patch : new Mixins[] { Mixins.C01_PROTECTED_ANVIL_INPUTS, Mixins.B01_PROGRESSION_BRIDGE,
            Mixins.A03_PLAYER_STATE_NBT_GUARD, Mixins.C02_FURNACE_OUTPUT_PICKUP, Mixins.C01_GRAVEL_ITEM_METADATA,
            Mixins.C03_BLOCK_HARDNESS, Mixins.C03_MINING_COSTS, Mixins.C04_GATHER_FINISH,
            Mixins.C04_GRAVEL_ORDINARY_DROP, Mixins.C04_TALL_GRASS_SEEDS, Mixins.C07_OWNED_TOOL_DAMAGE,
            Mixins.B06_MOVEMENT_COST, Mixins.B06_SERVER_JUMP_COST, Mixins.B06_ROWING_COST,
            Mixins.B04_REPRESENTATIVE_FOOD, Mixins.B05_PLAYER_EFFECT_TICKS, Mixins.D04_KILN_OUTPUT,
            Mixins.E02_COMBAT_COST }) {
            AbstractBuilder builder = patch.getBuilder();
            assertEquals("EARLY", readField(builder, "phase").toString());
            assertTrue(readList(builder, "serverClasses").isEmpty());
            assertTrue(readList(builder, "clientClasses").isEmpty());
        }
    }

    @Test
    public void protectedAnvilInjectionIsRequiredAndCancelable() throws ReflectiveOperationException {
        org.spongepowered.asm.mixin.injection.Inject injection = com.github.limingzxc.mitenewera.mixins.inventory.MixinContainerRepair_ProtectedItems.class
            .getDeclaredMethod(
                "mitenewera$rejectUnimplementedRepair",
                org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class)
            .getAnnotation(org.spongepowered.asm.mixin.injection.Inject.class);
        assertEquals(1, injection.require());
        assertTrue(injection.cancellable());
    }

    @Test
    public void requiredMixinsDeclareExactlyOneInjectionPerTarget() throws ReflectiveOperationException {
        org.spongepowered.asm.mixin.injection.Inject serverInject = com.github.limingzxc.mitenewera.mixins.server.MixinMinecraftServer_A01StartupProbe.class
            .getDeclaredMethod(
                "mitenewera$a01ServerStartup",
                org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class)
            .getAnnotation(org.spongepowered.asm.mixin.injection.Inject.class);
        org.spongepowered.asm.mixin.injection.Inject clientInject = com.github.limingzxc.mitenewera.mixins.client.MixinMinecraft_A01StartupProbe.class
            .getDeclaredMethod(
                "mitenewera$a01ClientStartup",
                org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class)
            .getAnnotation(org.spongepowered.asm.mixin.injection.Inject.class);
        org.spongepowered.asm.mixin.injection.Redirect transportRedirect = com.github.limingzxc.mitenewera.mixins.network.MixinPacketBuffer_MarkedStackTransportAux.class
            .getDeclaredMethod("mitenewera$encodeMarkedAuxiliaryData", net.minecraft.item.ItemStack.class)
            .getAnnotation(org.spongepowered.asm.mixin.injection.Redirect.class);

        assertEquals(1, serverInject.require());
        assertEquals(1, clientInject.require());
        assertEquals(1, transportRedirect.require());
    }

    private static String resource(String name) throws IOException {
        try (InputStream stream = A01MixinBootstrapTest.class.getClassLoader()
            .getResourceAsStream(name)) {
            if (stream == null) throw new AssertionError("Missing resource " + name);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[256];
            int count;
            while ((count = stream.read(buffer)) >= 0) {
                bytes.write(buffer, 0, count);
            }
            return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static Object readField(AbstractBuilder builder, String name) throws ReflectiveOperationException {
        Field field = AbstractBuilder.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(builder);
    }

    @SuppressWarnings("unchecked")
    private static List<String> readList(AbstractBuilder builder, String name) throws ReflectiveOperationException {
        Object value = readField(builder, name);
        return value == null ? java.util.Collections.<String>emptyList() : (List<String>) value;
    }

    private static String onlyEntry(List<String> entries) {
        assertEquals(1, entries.size());
        return entries.get(0);
    }
}
