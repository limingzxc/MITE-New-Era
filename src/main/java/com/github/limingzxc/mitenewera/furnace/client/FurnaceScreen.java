package com.github.limingzxc.mitenewera.furnace.client;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.furnace.FurnaceMenu;
import com.github.limingzxc.mitenewera.furnace.SurvivalFurnace;

public final class FurnaceScreen extends GuiContainer {

    private static final ResourceLocation GUI = new ResourceLocation("textures/gui/container/furnace.png");
    private final String name;

    public FurnaceScreen(EntityPlayer player, SurvivalFurnace tile) {
        super(new FurnaceMenu(player.inventory, tile));
        name = tile.getInventoryName();
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float frame, int x, int y) {
        FurnaceMenu menu = (FurnaceMenu) inventorySlots;
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(GUI);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
        if (menu.burn > 0 && menu.duration > 0) {
            int h = 13 * menu.burn / menu.duration;
            drawTexturedModalRect(guiLeft + 56, guiTop + 48 - h, 176, 12 - h, 14, h + 1);
            drawTexturedModalRect(guiLeft + 79, guiTop + 34, 176, 14, 1 + 24 * menu.cook / 200, 16);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mx, int my) {
        fontRendererObj.drawString(I18n.format(name), 8, 6, 0x403e39);
        fontRendererObj.drawString(I18n.format("mne.heat", ((FurnaceMenu) inventorySlots).heat), 90, 58, 0x703615);
        fontRendererObj.drawString(I18n.format("container.inventory"), 8, 73, 0x403e39);
    }
}
