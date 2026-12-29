package com.github.limingzxc.mitenewera.crafting.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.crafting.CraftingRecipe;
import com.github.limingzxc.mitenewera.crafting.EarlyCraftingItems;
import com.github.limingzxc.mitenewera.crafting.FirstPickGuide;

/** Hover-only, rendered in screen coordinates after the vanilla container. No input or inventory hooks. */
public final class FirstPickOverlay {

    private static final int WIDTH = 312;
    private static final int HEIGHT = 214;
    private static final int INK = 0xff161a20;
    private static final int GOLD = 0xffffd398;
    private static final int TEXT = 0xfff8f2df;
    private static final int GREEN = 0xff97dcb7;
    private static final RenderItem ICON = new RenderItem();
    private static final FirstPickGuide[] STEPS = FirstPickGuide.values();

    private FirstPickOverlay() {}

    public static boolean hovered(int height, int mx, int my) {
        return mx >= 4 && mx < 68 && my >= height - 21 && my < height - 4;
    }

    public static void draw(int width, int height, int mx, int my) {
        if (width < 320 || height < 240) return;
        boolean open = hovered(height, mx, my);
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GL11.glPushMatrix();
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glTranslatef(0, 0, 310);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            Gui.drawRect(4, height - 21, 68, height - 4, INK);
            Gui.drawRect(4, height - 21, 6, height - 4, open ? GREEN : GOLD);
            centered(font, I18n.format("mne.guide.tab"), 37, height - 17, open ? GREEN : GOLD);
            if (!open) return;
            int x = (width - WIDTH) / 2;
            int y = (height - HEIGHT - 20) / 2;
            Gui.drawRect(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, 0xffb48e62);
            Gui.drawRect(x, y, x + WIDTH, y + HEIGHT, INK);
            font.drawString(I18n.format("mne.guide.title"), x + 6, y + 5, GOLD);
            String cost = I18n.format("mne.guide.cost");
            font.drawString(cost, x + WIDTH - 6 - font.getStringWidth(cost), y + 5, GREEN);
            font.drawString(I18n.format("mne.guide.gather"), x + 6, y + 18, TEXT);
            font.drawString(I18n.format("mne.guide.wood"), x + 6, y + 30, TEXT);
            for (int i = 0; i < STEPS.length; i++) {
                card(font, STEPS[i], i + 1, x + 5 + (i % 3) * 102, y + 44 + (i / 3) * 51);
            }
            centered(font, I18n.format("mne.guide.finish"), width / 2, y + 200, GREEN);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private static void centered(FontRenderer font, String line, int x, int y, int color) {
        font.drawString(line, x - font.getStringWidth(line) / 2, y, color);
    }

    private static void card(FontRenderer font, FirstPickGuide step, int number, int x, int y) {
        Gui.drawRect(x, y, x + 98, y + 48, 0xff2a3038);
        int n = step.gridSize();
        int start = (48 - 14 * n) / 2;
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            int u = x + start + 14 * i, v = y + start + 14 * j;
            Gui.drawRect(u, v, u + 13, v + 13, 0xff565960);
            CraftingRecipe.Ingredient part = step.cell(i, j);
            if (part != null) icon(EarlyCraftingItems.example(part), u, v, .8125f);
        }
        icon(EarlyCraftingItems.output(step.recipe, 2), x + 62, y + 3, 1f);
        font.drawString(Integer.toString(number), x + 49, y + 4, GOLD);
        if (step.recipe.getOutputCount() > 1) font.drawString("×" + step.recipe.getOutputCount(), x + 80, y + 9, TEXT);
        centered(font, I18n.format("mne.guide." + step.name()), x + 72, y + 22, TEXT);
        centered(font, I18n.format("mne.guide.station." + step.station.name()), x + 72, y + 35, GREEN);
    }

    private static void icon(ItemStack stack, int x, int y, float scale) {
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(x, y, 0);
            GL11.glScalef(scale, scale, 1);
            GL11.glColor4f(1, 1, 1, 1);
            RenderHelper.enableGUIStandardItemLighting();
            ICON.renderItemAndEffectIntoGUI(mc.fontRenderer, mc.getTextureManager(), stack, 0, 0);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glPopMatrix();
        }
    }
}
