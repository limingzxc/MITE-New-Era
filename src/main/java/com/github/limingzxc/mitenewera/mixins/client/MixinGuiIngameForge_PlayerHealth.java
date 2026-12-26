package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.GuiIngameForge;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** Forge reads the maxHealth attribute directly, bypassing the player's level-based getter. */
@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class MixinGuiIngameForge_PlayerHealth {

    // The first float stored by Forge 1614 is healthMax. Leave absorption and heart effects to Forge.
    @ModifyVariable(method = "renderHealth(II)V", at = @At("STORE"), ordinal = 0, require = 1, allow = 1)
    private float mitenewera$displayPlayerCapacity(float attributeValue) {
        return ProgressionBridge.isEnabled() ? Minecraft.getMinecraft().thePlayer.getMaxHealth() : attributeValue;
    }
}
