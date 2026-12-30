package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.world.EnumDifficulty;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiOptions.class)
public abstract class MixinGuiOptions_Difficulty extends GuiScreen {

    @Inject(method = "initGui", at = @At("RETURN"), require = 1)
    private void mitenewera$showPreset(CallbackInfo ci) {
        for (Object option : buttonList) {
            GuiButton button = (GuiButton) option;
            if (button.id != GameSettings.Options.DIFFICULTY.returnEnumOrdinal() || !button.enabled) continue;
            button.enabled = false;
            button.displayString = I18n.format("options.difficulty") + ": "
                + I18n.format(EnumDifficulty.HARD.getDifficultyResourceKey());
        }
    }
}
