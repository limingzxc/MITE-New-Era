package com.github.limingzxc.mitenewera.player.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.content.ContentCatalog.FoodDefinition;
import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.item.EarlyTool;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.food.FoodUseBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Read only. Wait for the local player's server snapshot before replacing any vanilla bar. */
public final class SurvivalHud {

    @SubscribeEvent
    public void render(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.FOOD
            && event.type != RenderGameOverlayEvent.ElementType.EXPERIENCE) return;
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (player == null || player.capabilities.isCreativeMode) return;
        PlayerState state = PlayerStateModule.get(player);
        if (state == null || !state.usesServerFoodEnergy()) return;
        boolean debt = event.type == RenderGameOverlayEvent.ElementType.EXPERIENCE;
        if (debt && state.getRawXp() >= 0) return;
        event.setCanceled(true);
        int middle = event.resolution.getScaledWidth() / 2;
        int bottom = event.resolution.getScaledHeight();
        if (debt) drawDebt(state, middle, bottom - 29);
        else {
            drawEnergy(state, middle + 10, bottom - GuiIngameForge.right_height);
            GuiIngameForge.right_height += 20;
        }
    }

    public static int filled(int value, int cap) {
        return Math.round(80 * Math.min(cap, Math.max(0, value)) / (float) cap);
    }

    public static void drawEnergy(PlayerState state, int x, int y) {
        int capacity = ProgressionRules.capacityForLevel(ProgressionRules.levelForRawXp(state.getRawXp(), false));
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            meter(x, y, state.getSatiation(), capacity, "mne.hud.food", 0xffe69e43);
            meter(
                x,
                y - 10,
                state.getNutrition(),
                capacity,
                "mne.hud.nutrition",
                state.getLongTermNutritionState()
                    .isMalnourished() ? 0xffdc6666 : 0xff67c894);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void meter(int x, int y, int value, int cap, String key, int color) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        Gui.drawRect(x - 1, y - 1, x + 81, y + 9, 0xda151820);
        Gui.drawRect(x, y + 7, x + filled(value, cap), y + 9, color);
        String number = value + "/" + cap;
        int w = font.getStringWidth(number);
        font.drawString(font.trimStringToWidth(I18n.format(key), 76 - w), x + 1, y, color);
        font.drawString(number, x + 79 - w, y, 0xfff4eddb);
    }

    public static void drawDebt(PlayerState state, int center, int y) {
        int raw = state.getRawXp();
        String text = I18n.format("mne.hud.debt", raw, ProgressionRules.levelForRawXp(raw, false));
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            Gui.drawRect(center - 91, y, center + 91, y + 5, 0xe0271321);
            Gui.drawRect(center - 90, y + 1, center - 90 + (20 - (-raw - 1) % 20 - 1) * 9, y + 4, 0xffc26b52);
            int w = font.getStringWidth(text);
            Gui.drawRect(center - w / 2 - 2, y - 2, center + (w + 1) / 2 + 2, y + 7, 0xff21141c);
            font.drawString(text, center - w / 2, y - 1, 0xffffb09a);
        } finally {
            GL11.glPopAttrib();
        }
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.itemStack;
        if (stack == null || stack.getItem() == null) return;
        Item item = stack.getItem();
        FoodDefinition food = FoodUseBridge.definition(item);
        if (food != null) event.toolTip.add(
            EnumChatFormatting.GREEN
                + I18n.format("mne.hud.meal", food.getNominalSatiation(), food.getNominalNutrition()));
        if (item instanceof EarlyTool) {
            int quality = ((EarlyTool) item).quality(stack);
            event.toolTip.add(
                EnumChatFormatting.AQUA + I18n.format(
                    "mne.hud.tool",
                    I18n.format("mne.quality." + quality),
                    Math.max(0, stack.getMaxDamage() - stack.getItemDamage()),
                    stack.getMaxDamage()));
        }
        String hint = hint(stack);
        if (hint != null) event.toolTip.add(EnumChatFormatting.GOLD + I18n.format("mne.hint." + hint));
    }

    private static String hint(ItemStack stack) {
        Item item = stack.getItem();
        if (item == EarlyContent.SINEW) return "shovel";
        if (item == Items.stick || item == Items.flint) return "hatchet";
        if (item == Items.leather) return "sinew";
        if (item == Item.getItemFromBlock(Blocks.gravel)) return "gravel";
        if (item == R196ContentItems.requireItem("flint_fragment")) return "flint";
        if (item == EarlyContent.HATCHET || item == Item.getItemFromBlock(Blocks.log)) return "bench";
        if (item == EarlyContent.KNIFE) return "knife";
        if (item == R196ContentItems.copperNugget()) return "ingot";
        if (item == R196ContentItems.copperIngot()) return "upgrade";
        if (item == Item.getItemFromBlock(EarlyContent.BENCH)) return stack.getItemDamage() == 4 ? "pick" : "upgrade";
        if (item == EarlyContent.PICK) return "mine";
        if (item == Items.wheat_seeds) return "seeds";
        if (item == Items.wheat) return "flour";
        if (item == Items.bowl || item == EarlyContent.FLOUR) return "water";
        if (item == EarlyContent.WATER_BOWL) return "bowl";
        if (item == Items.clay_ball || item == Item.getItemFromBlock(Blocks.clay)) return "clay";
        if (item == Item.getItemFromBlock(EarlyContent.CLAY_FURNACE)) return "oven";
        if (item == Item.getItemFromBlock(EarlyContent.STONE_FURNACE)) return "heat";
        if (item == Items.chicken) return "chicken";
        return null;
    }
}
