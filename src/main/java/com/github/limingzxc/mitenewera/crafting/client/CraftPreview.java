package com.github.limingzxc.mitenewera.crafting.client;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.crafting.CraftingQuoteRules;
import com.github.limingzxc.mitenewera.crafting.EarlyCraftingItems;
import com.github.limingzxc.mitenewera.crafting.TimedCrafting;
import com.github.limingzxc.mitenewera.crafting.ToolBench;

/** The preview is drawn from window properties. There is never a stack in the output inventory. */
public final class CraftPreview {

    private static final RenderItem ICON = new RenderItem();

    private CraftPreview() {}

    public static GuiCrafting open(EntityPlayer player, World world, int x, int y, int z) {
        GuiCrafting gui = new GuiCrafting(player.inventory, world, x, y, z);
        gui.inventorySlots = new ToolBench.Menu(player.inventory, world, x, y, z);
        return gui;
    }

    public static void draw(TimedCrafting view, Slot slot, int left, int top, int width, int height, int mx, int my) {
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer font = mc.fontRenderer;
        ItemStack output = EarlyCraftingItems.output(view.recipe(), view.grade());
        int x = slot.xDisplayPosition, y = slot.yDisplayPosition;
        boolean hover = mx >= left + x && mx < left + x + 16 && my >= top + y && my < top + y + 16;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
        try {
            GL11.glColor4f(1, 1, 1, 1);
            RenderHelper.enableGUIStandardItemLighting();
            ICON.renderItemAndEffectIntoGUI(font, mc.getTextureManager(), output, x, y);
            ICON.renderItemOverlayIntoGUI(font, mc.getTextureManager(), output, x, y);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            int p = view.period();
            Gui.drawRect(x - 2, y + 19, x + 18, y + 22, 0xff413730);
            if (p > 0) Gui.drawRect(x - 2, y + 19, x - 2 + 20 * view.elapsed() / p, y + 22, 0xff79ce98);
            int status = view.message();
            String name = output.getDisplayName() + " ×" + output.stackSize;
            if (view.recipe()
                .getMaximumQuality() != null) name += " · " + I18n.format("mne.quality." + view.grade());
            String line;
            if (status == TimedCrafting.READY) line = I18n.format("mne.craft.ready", p, view.price());
            else if (status == TimedCrafting.RUNNING) line = I18n.format("mne.craft.running", view.elapsed(), p);
            else if (status == TimedCrafting.FULL) line = I18n.format("mne.craft.full");
            else if (status == TimedCrafting.PAUSED) line = I18n.format("mne.craft.paused");
            else {
                CraftingQuoteRules.Reason[] reasons = CraftingQuoteRules.Reason.values();
                String key = status >= 0 && status < reasons.length ? reasons[status].name()
                    .toLowerCase(Locale.ROOT) : "no_recipe";
                line = I18n.format("mne.craft." + key);
            }
            String help = I18n.format(
                view.recipe()
                    .getMaximumQuality() == null ? "mne.craft.help" : "mne.craft.quality");
            int w = Math.min(
                width - 12,
                Math.max(
                    Math.max(font.getStringWidth(name), font.getStringWidth(line)),
                    hover ? font.getStringWidth(help) : 0));
            int px = (width - w) / 2 - left;
            int py = Math.max(4, top - (hover ? 36 : 26)) - top;
            Gui.drawRect(px - 5, py - 3, px + w + 5, py + (hover ? 31 : 21), 0xec171720);
            font.drawString(font.trimStringToWidth(name, w), px, py, 0xfff1c0);
            font.drawString(font.trimStringToWidth(line, w), px, py + 10, status < 100 ? 0xff987b : 0x96dfc2);
            if (hover) font.drawString(font.trimStringToWidth(help, w), px, py + 20, 0xe0e0e0);
        } finally {
            GL11.glPopAttrib();
        }
    }
}
