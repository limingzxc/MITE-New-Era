package com.github.limingzxc.mitenewera.mixins.player;

import java.util.HashMap;

import net.minecraft.entity.Entity;
import net.minecraftforge.common.IExtendedEntityProperties;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Narrow access to Forge's unobfuscated property registry on its declaring class. */
@Mixin(Entity.class)
public interface EntityExtendedPropertiesAccess {

    @Accessor(value = "extendedProperties", remap = false)
    void mitenewera$replaceExtendedProperties(HashMap<String, IExtendedEntityProperties> properties);
}
