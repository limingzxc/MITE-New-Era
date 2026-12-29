package com.github.limingzxc.mitenewera.mixins.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.GuiIngameForge;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.github.limingzxc.mitenewera.player.progression.ProgressionBridge;

/** Forge caches the vanilla attribute in its first float local, bypassing EntityPlayer.getMaxHealth(). */
@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class MixinGuiIngameForge_Health {

    @ModifyVariable(method = "renderHealth", at = @At("STORE"), ordinal = 0, require = 1, allow = 1)
    private float mitenewera$levelHealth(float attributeValue) {
        EntityPlayer p = Minecraft.getMinecraft().thePlayer;
        return p != null && ProgressionBridge.isEnabled() ? p.getMaxHealth() : attributeValue;
    }
}
