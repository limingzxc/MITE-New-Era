package com.github.limingzxc.mitenewera.mixins.harvest;

import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.harvest.drop.GravelMetadata;

/** ItemBlock uses the inherited Item.getMetadata when placing ordinary gravel. */
@Mixin(Item.class)
public abstract class MixinItem_GravelMetadata {

    @Inject(method = "getMetadata", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$placeGravel(int damage, CallbackInfoReturnable<Integer> callback) {
        if ((Object) this instanceof ItemBlock && ((ItemBlock) (Object) this).field_150939_a == Blocks.gravel) {
            callback.setReturnValue(GravelMetadata.portable(damage));
        }
    }
}
