package com.github.limingzxc.mitenewera.client.hud;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S1FPacketSetExperience;
import net.minecraft.profiler.Profiler;
import net.minecraft.stats.StatFileWriter;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;
import com.github.limingzxc.mitenewera.testing.client.SprintClientCheck;

import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.Unpooled;

/** Main-menu fixture. Exercise the registered listener and the client's real font without joining a server. */
@SideOnly(Side.CLIENT)
public final class FoodHudClientCheck {

    private FoodHudClientCheck() {}

    public static void verify() {
        Minecraft mc = Minecraft.getMinecraft();
        require(mc.theWorld == null && mc.thePlayer == null, "Expected an idle client");
        String previousBridge = System.getProperty(FoodStatsBridge.ENABLE_PROPERTY);
        String previousProgression = System.getProperty(ProgressionBridge.ENABLE_PROPERTY);
        String language = mc.gameSettings.language;
        boolean hidden = mc.gameSettings.hideGUI;
        FontRenderer font = mc.fontRenderer;
        GuiIngame originalGui = mc.ingameGUI;
        PlayerControllerMP originalController = mc.playerController;
        int previousLeftHeight = GuiIngameForge.left_height;
        int previousHeight = GuiIngameForge.right_height;
        NetworkManager network = new NetworkManager(true);
        NetHandlerPlayClient handler = new NetHandlerPlayClient(mc, null, network);
        WorldClient world = new WorldClient(
            handler,
            new WorldSettings(0L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
            0,
            EnumDifficulty.NORMAL,
            new Profiler());
        try {
            ScaledResolution resolution = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
            RenderGameOverlayEvent overlay = new RenderGameOverlayEvent(0, resolution, 0, 0);
            RecordingFont recording = new RecordingFont(mc, resolution);
            RecordingGui gui = new RecordingGui(mc, overlay);
            mc.ingameGUI = gui;
            mc.fontRenderer = recording;
            mc.gameSettings.hideGUI = false;
            GuiIngameForge.right_height = 39;
            System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            require(!post(overlay, ElementType.FOOD), "Menu must leave FOOD alone");

            mc.theWorld = world;
            System.clearProperty(ProgressionBridge.ENABLE_PROPERTY);
            mc.playerController = new PlayerControllerMP(mc, handler);
            mc.thePlayer = mc.playerController.func_147493_a(world, new StatFileWriter());
            PlayerState state = PlayerStateModule.get(mc.thePlayer);
            require(state != null, "Missing client player property");
            require(post(overlay, ElementType.FOOD), "Vanilla FOOD leaked before the first snapshot");
            require(recording.text.isEmpty() && GuiIngameForge.right_height == 39, "Drew provisional food");
            PlayerState initial = PlayerState.createNewPlayer();
            state.applyClientSnapshot(initial.toNBT());
            mc.gameSettings.language = "en_US";
            gui.verifyHearts(3);
            verifyRow(mc, overlay, recording, gui, "S 6/6", "N 6/6", 16, 52, 16, 52, 16, 52);
            recording.text.clear();
            GuiIngameForge.right_height = 39;
            initial.setFoodState(6, 0, 1, 2, 0, 0);
            state.applyClientSnapshot(initial.toNBT());
            NBTTagCompound before = state.toNBT();
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "false");
            require(!post(overlay, ElementType.FOOD), "Disabled bridge replaced vanilla food");
            System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, "true");
            mc.gameSettings.hideGUI = true;
            require(!post(overlay, ElementType.FOOD), "Hidden GUI drew food");
            mc.gameSettings.hideGUI = false;
            require(!post(overlay, ElementType.AIR), "HUD canceled air");
            require(recording.text.isEmpty() && GuiIngameForge.right_height == 39, "Unexpected draw or reservation");

            mc.gameSettings.language = "en_US";
            gui.verifyHearts(3);
            mc.thePlayer.setAbsorptionAmount(2);
            gui.verifyHearts(4);
            mc.thePlayer.setAbsorptionAmount(0);
            System.setProperty(ProgressionBridge.ENABLE_PROPERTY, "false");
            gui.verifyHearts(10);
            System.setProperty(ProgressionBridge.ENABLE_PROPERTY, "true");
            verifyRow(mc, overlay, recording, gui, "S 6/6", "N 0/6", 16, 52, 16, 52, 16, 52);
            require(before.equals(state.toNBT()), "English HUD changed player state");
            state.setFoodState(1, 2, 0, 0, 0, 0);
            verifyRow(mc, overlay, recording, gui, "S 1/6", "N 2/6", 16, 61, 16, 16);
            state.changeExperience(200, false, 6);
            state.setFoodState(0, 7, 0, 0, 0, 0);
            before = state.toNBT();
            mc.gameSettings.language = "zh_CN";
            recording.setUnicodeFlag(true);
            gui.verifyHearts(4);
            verifyRow(mc, overlay, recording, gui, "饱食0/8", "营养7/8", 16, 16, 16, 16);
            require(before.equals(state.toNBT()), "Chinese HUD changed player state");

            // Load the camp respawn snapshot over a stale, higher-level client projection.
            PlayerState respawn = PlayerState.createNewPlayer();
            respawn.copyForClone(PlayerState.createNewPlayer(), PlayerState.CloneKind.DEATH);
            state.readFromNBT(respawn.toNBT());
            ProgressionBridge.projectVanillaFields(mc.thePlayer, state);
            require(state.getRawXp() == -20, "Unexpected camp death debt");
            gui.verifyHearts(3);
            verifyRow(mc, overlay, recording, gui, "饱食6/6", "营养6/6", 16, 52, 16, 52, 16, 52);
            verifyExperience(mc, state, gui, recording);
            verifyExperiencePacket(mc, handler, state);
            SprintClientCheck.verify(mc);
            require(!network.isChannelOpen(), "HUD fixture opened a connection");
        } finally {
            mc.playerController = originalController;
            mc.thePlayer = null;
            mc.theWorld = null;
            mc.fontRenderer = font;
            mc.ingameGUI = originalGui;
            mc.gameSettings.hideGUI = hidden;
            mc.gameSettings.language = language;
            GuiIngameForge.right_height = previousHeight;
            GuiIngameForge.left_height = previousLeftHeight;
            if (previousBridge == null) System.clearProperty(FoodStatsBridge.ENABLE_PROPERTY);
            else System.setProperty(FoodStatsBridge.ENABLE_PROPERTY, previousBridge);
            if (previousProgression == null) System.clearProperty(ProgressionBridge.ENABLE_PROPERTY);
            else System.setProperty(ProgressionBridge.ENABLE_PROPERTY, previousProgression);
            MinecraftForge.EVENT_BUS.post(new WorldEvent.Unload(world));
            handler.cleanup();
        }
    }

    private static void verifyExperiencePacket(Minecraft mc, NetHandlerPlayClient handler, PlayerState state) {
        mc.playerController.setGameType(WorldSettings.GameType.SURVIVAL);
        for (int xp : new int[] { -21, -1, 32767, 32768, 65535, 65536, 203000 }) {
            state.changeExperience(xp - state.getRawXp(), false, 6);
            ProgressionBridge.projectVanillaFields(mc.thePlayer, state);
            float bar = mc.thePlayer.experience;
            int level = mc.thePlayer.experienceLevel;
            PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
            try {
                new S1FPacketSetExperience(bar, xp, level).writePacketData(buffer);
                S1FPacketSetExperience wire = new S1FPacketSetExperience();
                wire.readPacketData(buffer);
                require(wire.func_149396_d() == (short) xp, "Unexpected Forge XP field width");
                handler.handleSetExperience(wire);
                handler.handleSetExperience(new S1FPacketSetExperience(.25f, 5, 0));
                require(
                    mc.thePlayer.experienceTotal == xp && mc.thePlayer.experienceLevel == level
                        && mc.thePlayer.experience == bar
                        && state.getRawXp() == xp,
                    "S1F overwrote full snapshot");
                System.setProperty(ProgressionBridge.ENABLE_PROPERTY, "false");
                handler.handleSetExperience(wire);
                require(
                    mc.thePlayer.experienceTotal == (short) xp && state.getRawXp() == xp,
                    "Disabled bridge must retain vanilla XP handling");
                System.setProperty(ProgressionBridge.ENABLE_PROPERTY, "true");
            } catch (IOException failure) {
                throw new AssertionError(failure);
            } finally {
                buffer.release();
            }
        }
    }

    private static void verifyExperience(Minecraft mc, PlayerState state, RecordingGui gui, RecordingFont font) {
        ReflectionHelper.setPrivateValue(GuiIngameForge.class, gui, font, "fontrenderer");
        int[][] cases = { { -20, -1, 0 }, { -21, -2, 173 }, { -800, -40, 0 }, { -1, -1, 173 }, { 5, 0, 45 },
            { 20, 1, 0 } };
        for (int[] vector : cases) {
            state.changeExperience(vector[0] - state.getRawXp(), false, 6);
            ProgressionBridge.projectVanillaFields(mc.thePlayer, state);
            NBTTagCompound before = state.toNBT();
            require(mc.thePlayer.experienceLevel == vector[1], "E05-02 level for XP " + vector[0]);
            gui.verifyBar(font, vector[2], vector[1]);
            require(before.equals(state.toNBT()), "E05-02 rendering changed XP or food");
        }
        state.changeExperience(-21, false, 6);
        ProgressionBridge.projectVanillaFields(mc.thePlayer, state);
        System.setProperty(ProgressionBridge.ENABLE_PROPERTY, "false");
        gui.verifyBar(font, 173, 0);
        System.setProperty(ProgressionBridge.ENABLE_PROPERTY, "true");
        mc.gameSettings.hideGUI = true;
        gui.verifyBar(font, 173, 0);
        mc.gameSettings.hideGUI = false;
        mc.playerController.setGameType(WorldSettings.GameType.CREATIVE);
        ProgressionBridge.projectVanillaFields(mc.thePlayer, state);
        require(
            mc.thePlayer.experienceLevel == 0 && mc.thePlayer.experience == 0 && state.getRawXp() == -1,
            "E05-02 creative projection");
        gui.verifyBar(font, -1, 0);
    }

    private static boolean post(RenderGameOverlayEvent overlay, ElementType type) {
        return MinecraftForge.EVENT_BUS.post(new RenderGameOverlayEvent.Pre(overlay, type));
    }

    private static void verifyRow(Minecraft mc, RenderGameOverlayEvent overlay, RecordingFont font, RecordingGui gui,
        String s, String n, Integer... expectedIcons) {
        GuiIngameForge.right_height = 39;
        font.text.clear();
        gui.foodIcons.clear();
        gui.foodSlots = 0;
        require(post(overlay, ElementType.FOOD), "Vanilla food was not canceled");
        require(gui.foodIcons.equals(Arrays.asList(expectedIcons)), "Unexpected food icons " + gui.foodIcons);
        require(font.text.equals(Arrays.asList(s, n)), "Unexpected draw calls " + font.text);
        require(GuiIngameForge.right_height == 59, "Missing or duplicate food row reservation");
        int icons = mc.getTextureManager()
            .getTexture(Gui.icons)
            .getGlTextureId();
        require(GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D) == icons, "Air icons would use the font texture");
    }

    /** Run the actual Forge heart loop, including its attribute read and our client-only patch. */
    private static final class RecordingGui extends GuiIngameForge {

        private final ScaledResolution resolution;
        private final List<Integer> foodIcons = new ArrayList<>();
        private int foodSlots;
        private int heartSlots;
        private int barWidth;

        RecordingGui(Minecraft mc, RenderGameOverlayEvent overlay) {
            super(mc);
            resolution = overlay.resolution;
            ReflectionHelper.setPrivateValue(GuiIngameForge.class, this, overlay, "eventParent");
        }

        void verifyHearts(int count) {
            heartSlots = 0;
            GuiIngameForge.left_height = 39;
            renderHealth(resolution.getScaledWidth(), resolution.getScaledHeight());
            require(heartSlots == count, "Expected " + count + " heart slots but drew " + heartSlots);
        }

        void verifyBar(RecordingFont font, int filled, int label) {
            barWidth = -1;
            font.levels.clear();
            renderExperience(resolution.getScaledWidth(), resolution.getScaledHeight());
            require(barWidth == filled, "E05-02 expected bar " + filled + " but drew " + barWidth);
            require(
                label == 0 ? font.levels.isEmpty() : font.levels.equals(Arrays.asList(Integer.toString(label))),
                "E05-02 expected signed label " + label + " but drew " + font.levels);
        }

        @Override
        public void drawTexturedModalRect(int x, int y, int u, int v, int width, int height) {
            if (v == 64 && u == 0 && width == 182 && height == 5) barWidth = 0;
            if (v == 69 && u == 0 && height == 5 && barWidth == 0) barWidth = width;
            if (v == 0 && u == 16) heartSlots++;
            if (v == 27) {
                if (u == 16) foodSlots++;
                require(
                    x == resolution.getScaledWidth() / 2 + 82 - (foodSlots - 1) * 8
                        && y == resolution.getScaledHeight() - 39
                        && width == 9
                        && height == 9,
                    "Food icon bounds");
                foodIcons.add(u);
            }
            super.drawTexturedModalRect(x, y, u, v, width, height);
        }
    }

    private static final class RecordingFont extends FontRenderer {

        private final List<String> text = new ArrayList<>();
        private final List<String> levels = new ArrayList<>();
        private final ScaledResolution resolution;

        RecordingFont(Minecraft mc, ScaledResolution resolution) {
            super(mc.gameSettings, new ResourceLocation("textures/font/ascii.png"), mc.getTextureManager(), false);
            this.resolution = resolution;
            onResourceManagerReload(mc.getResourceManager());
        }

        @Override
        public int drawString(String value, int x, int y, int color) {
            if (color == 0x80FF20) {
                require(
                    x == (resolution.getScaledWidth() - getStringWidth(value)) / 2
                        && y == resolution.getScaledHeight() - 35,
                    "E05-02 level alignment");
                require(getCharWidth('-') > 0, "E05-02 missing minus glyph");
                levels.add(value);
            }
            return super.drawString(value, x, y, color);
        }

        @Override
        public int drawStringWithShadow(String value, int x, int y, int color) {
            int left = resolution.getScaledWidth() / 2 + 10 + text.size() * 41;
            require(y == resolution.getScaledHeight() - 49, "Food text overlaps the icons");
            for (int i = 0; i < value.length(); i++) {
                require(getCharWidth(value.charAt(i)) > 0, "Missing glyph in " + value);
            }
            int end = super.drawStringWithShadow(value, x, y, color);
            require(x >= left && end <= left + 40, "Text outside food column " + value);
            text.add(value);
            return end;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError("E05 HUD " + message);
    }
}
