package com.github.limingzxc.mitenewera.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.potion.Potion;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Replace only the food row that Forge would draw for this player. */
@SideOnly(Side.CLIENT)
public final class FoodHud {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFood(RenderGameOverlayEvent.Pre event) {
        if (event.type != ElementType.FOOD || !FoodStatsBridge.isEnabled()) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld == null || minecraft.thePlayer == null || minecraft.gameSettings.hideGUI) return;

        PlayerState state = PlayerStateModule.get(minecraft.thePlayer);
        if (state != null && !state.hasClientSnapshot()) {
            // The provisional empty sprint gate is not a reading of the server's food stores.
            event.setCanceled(true);
            return;
        }
        FontRenderer font = minecraft.fontRenderer;
        FoodHudLayout row = FoodHudLayout.create(
            state,
            minecraft.gameSettings.language,
            event.resolution.getScaledWidth(),
            event.resolution.getScaledHeight(),
            GuiIngameForge.right_height,
            font.FONT_HEIGHT,
            font::getStringWidth);
        if (row == null) return;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            drawDrumsticks(minecraft, row);
            drawCell(font, row.satiation, row.top);
            drawCell(font, row.nutrition, row.top);
        } finally {
            GL11.glPopAttrib();
            // Forge draws air next without rebinding its icon sheet.
            minecraft.getTextureManager()
                .bindTexture(Gui.icons);
        }
        // A canceled FOOD event skips Forge's own row reservation.
        GuiIngameForge.right_height += FoodHudLayout.TOTAL_HEIGHT;
        event.setCanceled(true);
    }

    private static void drawDrumsticks(Minecraft minecraft, FoodHudLayout row) {
        minecraft.getTextureManager()
            .bindTexture(Gui.icons);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(1, 1, 1, 1);
        boolean hungry = minecraft.thePlayer.isPotionActive(Potion.hunger);
        int right = row.nutrition.left + FoodHudLayout.CELL_WIDTH;
        int y = row.top + FoodHudLayout.ROW_HEIGHT;
        for (int slot = 0; slot < row.drumsticks; slot++) {
            int x = right - 9 - slot * 8;
            minecraft.ingameGUI.drawTexturedModalRect(x, y, hungry ? 133 : 16, 27, 9, 9);
            int fill = row.fill(slot);
            if (fill > 0) {
                int u = (hungry ? 88 : 52) + (fill == 1 ? 9 : 0);
                minecraft.ingameGUI.drawTexturedModalRect(x, y, u, 27, 9, 9);
            }
        }
    }

    private static void drawCell(FontRenderer font, FoodHudLayout.Cell cell, int top) {
        Gui.drawRect(cell.left, top, cell.left + FoodHudLayout.CELL_WIDTH, top + font.FONT_HEIGHT, 0x990D151B);
        font.drawStringWithShadow(cell.text, cell.textX, top, cell.color);
    }
}
