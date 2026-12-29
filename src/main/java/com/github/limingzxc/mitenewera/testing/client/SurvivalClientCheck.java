package com.github.limingzxc.mitenewera.testing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.lwjgl.opengl.GL11;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.content.R196ContentItems;
import com.github.limingzxc.mitenewera.crafting.EarlyRecipes;
import com.github.limingzxc.mitenewera.crafting.FirstPickGuide;
import com.github.limingzxc.mitenewera.crafting.TimedCrafting;
import com.github.limingzxc.mitenewera.crafting.client.CraftPreview;
import com.github.limingzxc.mitenewera.crafting.client.FirstPickOverlay;
import com.github.limingzxc.mitenewera.player.PlayerState;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.client.SurvivalHud;

public final class SurvivalClientCheck {

    private SurvivalClientCheck() {}

    public static void verify(EntityPlayerSP player) {
        for (Item copper : new Item[] { R196ContentItems.copperNugget(), R196ContentItems.copperIngot(),
            EarlyContent.PICK, EarlyContent.HOE, Item.getItemFromBlock(EarlyContent.COPPER_ORE) }) {
            int rgb = copper.getColorFromItemStack(new ItemStack(copper), 0);
            require((rgb >> 16 & 255) > (rgb >> 8 & 255) && (rgb >> 8 & 255) > (rgb & 255), "Copper tint " + copper);
        }
        require(
            EarlyContent.COPPER_ORE.colorMultiplier(player.worldObj, 0, 0, 0) == 0xffb58a
                && EarlyContent.HATCHET.getColorFromItemStack(EarlyContent.HATCHET.crafted(2), 0) == 0xffffff
                && R196ContentItems.requireItem("silver_nugget")
                    .getColorFromItemStack(new ItemStack(R196ContentItems.requireItem("silver_nugget")), 0) == 0xffffff,
            "Tint scope");
        for (Item item : new Item[] { EarlyContent.HATCHET, EarlyContent.AXE, EarlyContent.SHOVEL, EarlyContent.KNIFE,
            EarlyContent.PICK, EarlyContent.HOE, EarlyContent.FLOUR, EarlyContent.DOUGH, EarlyContent.LAMB,
            EarlyContent.COOKED_LAMB, EarlyContent.WATER_BOWL, EarlyContent.SINEW, EarlyContent.ORANGE,
            EarlyContent.BANANA }) {
            require(
                item.getIconFromDamage(0) != null && !new ItemStack(item).getDisplayName()
                    .endsWith(".name"),
                item.getUnlocalizedName());
        }
        for (int i = 0; i <= 4; i++) require(
            !new ItemStack(EarlyContent.BENCH, 1, i).getDisplayName()
                .endsWith(".name"),
            "Bench " + i);
        require(
            !I18n.format("mne.craft.ready", 25, 0)
                .startsWith("mne.")
                && !I18n.format("mne.hud.debt", -1, -1)
                    .startsWith("mne."),
            "Survival localization");
        require(
            Blocks.wheat.getIcon(0, 14) == Blocks.wheat.getIcon(0, 6)
                && Blocks.farmland.getIcon(1, 8) == Blocks.farmland.getIcon(1, 0),
            "Metadata bits changed crop icons");
        PlayerState state = PlayerStateModule.get(player);
        NBTTagCompound payload = state.toNBT();
        payload.setBoolean(PlayerState.MOVEMENT_BRIDGE_KEY, true);
        payload.setInteger("rawXp", -21);
        payload.setInteger("satiation", 2);
        payload.setInteger("nutrition", 3);
        state.applySnapshot(payload);
        NBTTagCompound before = state.toNBT();
        Container menu = player.inventoryContainer;
        TimedCrafting view = TimedCrafting.of(menu);
        int[] values = { 2, 3, 600, 175, TimedCrafting.RUNNING, 500 };
        for (int i = 0; i < values.length; i++) menu.updateProgressBar(210 + i, values[i]);
        require(
            view.recipe() == EarlyRecipes.INSTANCE.at(2) && view.elapsed() == 175
                && view.grade() == 3
                && view.price() == 500,
            "Window properties did not reach crafting preview");
        require(
            menu.getSlot(0)
                .getStack() == null && SurvivalHud.filled(3, 6) == 40,
            "Client minted an output or mis-scaled food");
        GL11.glPushMatrix();
        try {
            SurvivalHud.drawEnergy(state, 170, 150);
            SurvivalHud.drawDebt(state, 160, 170);
            CraftPreview.draw(view, menu.getSlot(0), 72, 50, 320, 240, 216, 80);
            require(
                FirstPickOverlay.hovered(240, 4, 219) && !FirstPickOverlay.hovered(240, 68, 219)
                    && !FirstPickOverlay.hovered(240, 4, 236),
                "Guide tab bounds");
            for (FirstPickGuide step : FirstPickGuide.values()) {
                label(step.name(), 48);
                label("station." + step.station.name(), 48);
            }
            label("tab", 59);
            label("gather", 300);
            label("wood", 300);
            label("finish", 300);
            require(label("title", 300) + label("cost", 300) <= 294, "Guide heading overlaps");
            FirstPickOverlay.draw(320, 240, 5, 220);
            FirstPickOverlay.draw(427, 240, 80, 220);
            require(
                view.elapsed() == 175 && view.grade() == 3
                    && view.price() == 500
                    && player.inventory.getItemStack() == null,
                "Guide mutated window");
        } finally {
            GL11.glPopMatrix();
        }
        require(
            before.equals(state.toNBT()) && menu.getSlot(0)
                .getStack() == null,
            "Drawing mutated server state");
        menu.onContainerClosed(player);
        require(view.recipe() == null, "Closed window retained preview");
    }

    private static int label(String key, int width) {
        String line = I18n.format("mne.guide." + key);
        int measured = Minecraft.getMinecraft().fontRenderer.getStringWidth(line);
        require(
            !line.startsWith("mne.") && measured > 0 && measured <= width,
            "Guide text " + line + " width " + measured);
        return measured;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
