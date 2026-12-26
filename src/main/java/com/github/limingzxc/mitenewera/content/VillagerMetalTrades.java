package com.github.limingzxc.mitenewera.content;

import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Tuple;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.EntityInteractEvent;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** G01-01. Keep new villager ingot offers within the material stack cap. */
public final class VillagerMetalTrades {

    private VillagerMetalTrades() {}

    public static void register() {
        EntityVillager.villagersSellingList.put(Items.gold_ingot, new Tuple(4, 8));
        EntityVillager.villagersSellingList.put(Items.iron_ingot, new Tuple(4, 8));
        MinecraftForge.EVENT_BUS.register(new LegacyOffers());
    }

    /** Previously saved vanilla offers sometimes require nine ingots, which cannot fit in one new stack. */
    public static final class LegacyOffers {

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void beforeInteract(EntityInteractEvent event) {
            if (event.isCanceled() || !(event.entityPlayer instanceof EntityPlayerMP)
                || event.target == null
                || event.target.getClass() != EntityVillager.class) return;

            EntityPlayer player = event.entityPlayer;
            EntityVillager villager = (EntityVillager) event.target;
            ItemStack held = player.getHeldItem();
            if (player.worldObj.isRemote || player.worldObj != villager.worldObj
                || player.isSneaking()
                || villager.getLeashed() && villager.getLeashedToEntity() == player
                || held != null && held.getItem() == Items.spawn_egg
                || !villager.isEntityAlive()
                || villager.isChild()
                || villager.isTrading()) return;

            MerchantRecipeList offers = villager.getRecipes(player);
            for (int i = 0; i < offers.size(); i++) {
                MerchantRecipe offer = (MerchantRecipe) offers.get(i);
                if (offer == null || offer.getClass() != MerchantRecipe.class || offer.hasSecondItemToBuy()) continue;
                ItemStack buy = offer.getItemToBuy();
                ItemStack sell = offer.getItemToSell();
                if (buy == null || sell == null
                    || buy.stackSize != 9
                    || buy.getItemDamage() != 0
                    || buy.hasTagCompound()
                    || buy.getItem() != Items.gold_ingot && buy.getItem() != Items.iron_ingot
                    || sell.stackSize != 1
                    || sell.getItemDamage() != 0
                    || sell.hasTagCompound()
                    || sell.getItem() != Items.emerald) continue;
                // Preserve a usable price with the smallest reduction required by the new eight-item cap.
                buy.stackSize = 8;
            }
        }
    }
}
