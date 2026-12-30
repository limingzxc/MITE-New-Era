package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.github.limingzxc.mitenewera.crafting.TimedCrafting;
import com.github.limingzxc.mitenewera.crafting.client.CraftPreview;
import com.github.limingzxc.mitenewera.crafting.client.FirstPickOverlay;

@Mixin(GuiContainer.class)
public abstract class MixinGuiContainer_CraftPreview extends GuiScreen {

    @Shadow
    public Container inventorySlots;
    @Shadow
    protected int guiLeft;
    @Shadow
    protected int guiTop;

    @Inject(method = "drawScreen", at = @At("RETURN"), require = 1)
    private void mitenewera$guide(int mouseX, int mouseY, float partial, CallbackInfo ci) {
        if (TimedCrafting.of(inventorySlots) != null && mc.thePlayer.inventory.getItemStack() == null)
            FirstPickOverlay.draw(width, height, mouseX, mouseY);
    }

    @Inject(
        method = "drawScreen",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerForegroundLayer(II)V",
            shift = At.Shift.AFTER),
        require = 1)
    private void mitenewera$preview(int mouseX, int mouseY, float partial, CallbackInfo ci) {
        TimedCrafting view = TimedCrafting.of(inventorySlots);
        if (view == null || view.recipe() == null) return;
        Slot result = inventorySlots.getSlot(0);
        CraftPreview.draw(view, result, guiLeft, guiTop, width, height, mouseX, mouseY);
    }
}
