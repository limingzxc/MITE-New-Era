package com.github.limingzxc.mitenewera.client.crafting;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.crafting.CraftingRecipe.Stack;
import com.github.limingzxc.mitenewera.crafting.trial.TrialContainer;
import com.github.limingzxc.mitenewera.crafting.trial.TrialInventory;
import com.github.limingzxc.mitenewera.crafting.trial.TrialRecipe;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** The extra panel is inside the container bounds. Its recipe illustrations are never live slots. */
@SideOnly(Side.CLIENT)
public final class TrialWorkbenchGui extends GuiContainer {

    private static final ResourceLocation TABLE = new ResourceLocation("textures/gui/container/crafting_table.png");
    private static final int PANEL = 180;
    private static final int CENTER = PANEL + 66;
    private static final int INK = 0x404040;
    private static final int GREEN = 0x225721;

    private final TrialContainer workbench;
    private final List<TrialRecipe> pages;
    private final ItemStack[] diagram = new ItemStack[10];
    private int page;

    public TrialWorkbenchGui(TrialContainer container) {
        super(container);
        workbench = container;
        xSize = 312;
        pages = Guide.pages(container.benchId());
        showPage(0);
    }

    @Override
    public void initGui() {
        super.initGui();
        if (pages.size() > 1) {
            buttonList.add(new GuiButton(0, guiLeft + PANEL + 8, guiTop + 137, 20, 20, "<"));
            buttonList.add(new GuiButton(1, guiLeft + PANEL + 104, guiTop + 137, 20, 20, ">"));
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0 || button.id == 1) showPage(page + (button.id == 0 ? -1 : 1));
    }

    private void showPage(int requested) {
        page = Math.floorMod(requested, pages.size());
        TrialRecipe entry = pages.get(page);
        for (int i = 0; i < 9; i++) {
            Stack part = Guide.cell(entry, i);
            diagram[i] = part == null ? null
                : new ItemStack(
                    TrialInventory.item(
                        part.getItemId()
                            .substring("item:".length())),
                    part.getCount(),
                    part.getSubtype());
        }
        diagram[9] = TrialInventory.output(entry);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int x = guiLeft + PANEL;
        int y = guiTop;
        drawRect(x + 6, y + 6, x + 126, y + 160, 0xFFC6C6C6);
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(TABLE);
        drawTexturedModalRect(guiLeft, y, 0, 0, 176, 166);
        // Preserve the bevel and the native workbench's slot spacing on the narrow guide.
        drawTexturedModalRect(x, y, 0, 0, 6, 166);
        drawTexturedModalRect(x + 126, y, 170, 0, 6, 166);
        drawTexturedModalRect(x + 6, y, 6, 0, 120, 6);
        drawTexturedModalRect(x + 6, y + 160, 6, 160, 120, 6);
        drawTexturedModalRect(x + 9, y + 22, 29, 16, 54, 54);
        drawTexturedModalRect(x + 69, y + 41, Guide.ARROW_X, Guide.ARROW_Y, Guide.ARROW_WIDTH, Guide.ARROW_HEIGHT);
        drawTexturedModalRect(x + 97, y + 36, 119, 30, 26, 26);

        int progress = Guide.progress(workbench.period(), workbench.elapsed());
        if (progress > 0) {
            drawTexturedModalRect(
                guiLeft + Guide.ARROW_X,
                y + Guide.ARROW_Y,
                Guide.FILL_U,
                Guide.FILL_V,
                progress,
                Guide.ARROW_HEIGHT);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = I18n.format("tile.mitenewera." + workbench.benchId() + ".name");
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(title, 160), 8, 6, INK);
        fontRendererObj.drawString(I18n.format("container.inventory"), 8, 73, INK);
        if (workbench.benchTooLow()) {
            center(I18n.format("mne.guide.bench"), 128, 73, 0x8E350C);
        } else if (workbench.period() > 0) {
            String key = workbench.running() ? "left" : "time";
            int seconds = Guide.seconds(workbench.period(), workbench.elapsed());
            center(I18n.format("mne.guide." + key, seconds), 128, 18, INK);
            String status = workbench.paused() ? "paused" : workbench.running() ? "working" : "ready";
            center(I18n.format("mne.guide." + status), 128, 73, workbench.paused() ? 0x8E350C : GREEN);
        }
        center(I18n.format("mne.guide.title"), CENTER, 8, INK);
        String name = diagram[9].getDisplayName();
        if (fontRendererObj.getStringWidth(name) > 116) name = fontRendererObj.trimStringToWidth(name, 106) + "...";
        center(name, CENTER, 82, GREEN);
        center(I18n.format("mne.guide.copy"), CENTER, 98, INK);
        center(I18n.format("mne.guide.start"), CENTER, 109, INK);
        center(I18n.format("mne.guide.cancel"), CENTER, 120, INK);
        center((page + 1) + " / " + pages.size(), CENTER, 143, INK);
        GL11.glEnable(GL11.GL_LIGHTING);
        for (int i = 0; i < diagram.length; i++) {
            ItemStack stack = diagram[i];
            if (stack == null) continue;
            int x = Guide.x(i), y = Guide.y(i);
            itemRender.renderItemAndEffectIntoGUI(fontRendererObj, mc.getTextureManager(), stack, x, y);
            itemRender.renderItemOverlayIntoGUI(fontRendererObj, mc.getTextureManager(), stack, x, y, null);
        }
        GL11.glDisable(GL11.GL_LIGHTING);
    }

    private void center(String text, int center, int y, int color) {
        fontRendererObj.drawString(text, center - fontRendererObj.getStringWidth(text) / 2, y, color);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        // Forge's single-item renderer disables alpha testing. The next tutorial draws
        // split text without enabling it, so transparent parts of glyphs would be opaque.
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        if (mc.thePlayer.inventory.getItemStack() != null) return;
        for (int i = 0; i < diagram.length; i++) {
            if (diagram[i] != null && Guide.contains(i, mouseX - guiLeft, mouseY - guiTop)) {
                renderToolTip(diagram[i], mouseX, mouseY);
                return;
            }
        }
    }

    /** Read-only projections of the recipe catalogue and server clock; never send a page or a local timer. */
    static final class Guide {

        // The table atlas contains the same filled arrow as the furnace, beside the background.
        static final int ARROW_X = 90, ARROW_Y = 35, ARROW_WIDTH = 22, ARROW_HEIGHT = 16;
        static final int FILL_U = 176, FILL_V = 0;

        static List<TrialRecipe> pages(String bench) {
            List<TrialRecipe> pages = new ArrayList<>();
            for (TrialRecipe recipe : TrialRecipe.ALL) {
                if (recipe.benchId()
                    .equals(bench)) pages.add(recipe);
            }
            return pages;
        }

        static Stack cell(TrialRecipe recipe, int slot) {
            int x = slot % 3, y = slot / 3;
            if (x >= recipe.grid.getWidth() || y >= recipe.grid.getHeight()) return null;
            return recipe.grid.getCells()
                .get(y * recipe.grid.getWidth() + x);
        }

        static int x(int slot) {
            return PANEL + (slot == 9 ? 102 : 10 + (slot % 3) * 18);
        }

        static int y(int slot) {
            return slot == 9 ? 41 : 23 + (slot / 3) * 18;
        }

        static boolean contains(int slot, int x, int y) {
            return x >= x(slot) && x < x(slot) + 16 && y >= y(slot) && y < y(slot) + 16;
        }

        static int progress(int period, int elapsed) {
            if (period <= 0) return 0;
            return (int) ((long) Math.min(period, Math.max(0, elapsed)) * ARROW_WIDTH / period);
        }

        static int seconds(int period, int elapsed) {
            long remaining = Math.max(0L, (long) period - Math.max(0, elapsed));
            return (int) ((remaining + 19) / 20);
        }
    }
}
