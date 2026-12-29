package com.github.limingzxc.mitenewera.mixins.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.github.limingzxc.mitenewera.content.EarlyContent;
import com.github.limingzxc.mitenewera.world.agriculture.BowlWater;

@Mixin(Item.class)
public abstract class MixinItem_BowlWater {

    @Shadow
    protected abstract MovingObjectPosition getMovingObjectPositionFromPlayer(World world, EntityPlayer player,
        boolean liquids);

    @Inject(method = "onItemRightClick", at = @At("HEAD"), cancellable = true, require = 1)
    private void mitenewera$bowl(ItemStack stack, World world, EntityPlayer player,
        CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this == Items.bowl || (Object) this == EarlyContent.WATER_BOWL) cir.setReturnValue(
            BowlWater.use(stack, world, player, getMovingObjectPositionFromPlayer(world, player, true)));
    }
}
