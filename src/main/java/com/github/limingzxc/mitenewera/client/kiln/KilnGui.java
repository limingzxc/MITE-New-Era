package com.github.limingzxc.mitenewera.client.kiln;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.production.kiln.KilnContainer;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class KilnGui extends GuiContainer {

    private static final ResourceLocation FURNACE = new ResourceLocation("textures/gui/container/furnace.png");
    private final KilnContainer kiln;

    public KilnGui(KilnContainer kiln) {
        super(kiln);
        this.kiln = kiln;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(FURNACE);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
        int flame = kiln.flameHeight();
        if (flame > 0) drawTexturedModalRect(guiLeft + 56, guiTop + 49 - flame, 176, 13 - flame, 14, flame);
        int progress = kiln.arrowWidth();
        if (progress > 0) drawTexturedModalRect(guiLeft + 79, guiTop + 34, 176, 14, progress, 16);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String name = I18n.format("tile.mitenewera.copper_kiln.name");
        fontRendererObj.drawString(name, (xSize - fontRendererObj.getStringWidth(name)) / 2, 6, 0x404040);
        fontRendererObj.drawString(I18n.format("container.inventory"), 8, 72, 0x404040);
    }
}
