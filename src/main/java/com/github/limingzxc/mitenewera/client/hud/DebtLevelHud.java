package com.github.limingzxc.mitenewera.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Forge already draws the projected bar but only labels positive levels. */
@SideOnly(Side.CLIENT)
public final class DebtLevelHud {

    @SubscribeEvent
    public void onExperience(RenderGameOverlayEvent.Post event) {
        if (event.type != ElementType.EXPERIENCE || !ProgressionBridge.isEnabled()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.thePlayer.experienceLevel >= 0
            || mc.gameSettings.hideGUI
            || !mc.playerController.gameIsSurvivalOrAdventure()) return;

        FontRenderer font = mc.fontRenderer;
        String text = Integer.toString(mc.thePlayer.experienceLevel);
        int x = (event.resolution.getScaledWidth() - font.getStringWidth(text)) / 2;
        int y = event.resolution.getScaledHeight() - 35;
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_TEXTURE_BIT);
        try {
            font.drawString(text, x + 1, y, 0);
            font.drawString(text, x - 1, y, 0);
            font.drawString(text, x, y + 1, 0);
            font.drawString(text, x, y - 1, 0);
            font.drawString(text, x, y, 0x80FF20);
        } finally {
            GL11.glPopAttrib();
        }
    }
}
