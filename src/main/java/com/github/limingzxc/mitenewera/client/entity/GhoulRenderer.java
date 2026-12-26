package com.github.limingzxc.mitenewera.client.entity;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.ResourceLocation;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class GhoulRenderer extends RenderBiped {

    public static final ResourceLocation TEXTURE = new ResourceLocation("minecraft", "textures/entity/ghoul.png");

    public GhoulRenderer() {
        super(new ModelBiped(), 0.5F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityLiving entity) {
        return TEXTURE;
    }
}
