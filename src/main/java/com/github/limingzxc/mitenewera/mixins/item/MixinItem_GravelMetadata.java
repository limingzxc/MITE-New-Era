package com.github.limingzxc.mitenewera.mixins.item;

import net.minecraft.init.Blocks;
import net.minecraft.item.Item;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.content.GravelItemMetadata;

/** ItemBlock inherits this method from Item; restrict the placement mapping to the vanilla gravel item. */
@Mixin(Item.class)
public abstract class MixinItem_GravelMetadata {

    @Inject(method = "getMetadata", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$gravelPlacementMetadata(int metadata, CallbackInfoReturnable<Integer> callback) {
        if ((Object) this == Item.getItemFromBlock(Blocks.gravel)) {
            callback.setReturnValue(GravelItemMetadata.itemMetadata(metadata));
        }
    }
}
