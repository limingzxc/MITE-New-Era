package com.github.limingzxc.mitenewera.mixins.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSeeds;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;

import com.github.limingzxc.mitenewera.player.food.FoodUseRules;
import com.github.limingzxc.mitenewera.player.food.RepresentativeFoodUse;

/** B04-05. Keep ItemSeeds.onItemUse intact so a successful planting consumes only its seed. */
@Mixin(ItemSeeds.class)
public abstract class MixinItemSeeds_Use extends Item {

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!RepresentativeFoodUse.handles(this)) return super.onItemRightClick(stack, world, player);
        RepresentativeFoodUse.begin(player, stack);
        return stack;
    }

    @Override
    public ItemStack onEaten(ItemStack stack, World world, EntityPlayer player) {
        if (!RepresentativeFoodUse.handles(this)) return super.onEaten(stack, world, player);
        return RepresentativeFoodUse.finish(player, stack);
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return RepresentativeFoodUse.handles(this) ? EnumAction.eat : super.getItemUseAction(stack);
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return RepresentativeFoodUse.handles(this) ? FoodUseRules.ORDINARY_FOOD_USE_TICKS
            : super.getMaxItemUseDuration(stack);
    }
}
