package com.github.limingzxc.mitenewera.item.damage;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.github.limingzxc.mitenewera.item.HighDurabilityItem;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Average quality. A global Forge pickaxe level would grant harvest checks for unrelated blocks. */
public final class CopperPickaxeItem extends HighDurabilityItem {

    public static final String REGISTRY_NAME = "copper_pickaxe";

    public CopperPickaxeItem() {
        super(CopperWearPolicy.CAPACITY);
        setMaxDamage(CopperWearPolicy.CAPACITY);
        setUnlocalizedName("mitenewera.copperPickaxe");
        setTextureName("minecraft:tools/copper_pickaxe");
        setCreativeTab(CreativeTabs.tabTools);
        setFull3D();
    }

    @Override
    public float func_150893_a(ItemStack stack, Block block) {
        return getDigSpeed(stack, block, 0);
    }

    @Override
    public float getDigSpeed(ItemStack stack, Block block, int metadata) {
        return CopperMining.strength(stack, block, metadata);
    }

    @Override
    public boolean canHarvestBlock(Block block, ItemStack stack) {
        // Forge's stack-sensitive fallback has no metadata. Click, speed and completion recheck the live variant.
        return getDigSpeed(stack, block, 0) > 0;
    }

    public static boolean canChargeMining(EntityPlayerMP player, int x, int y, int z) {
        return CopperMining.canCharge(player, x, y, z);
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, int x, int y, int z, EntityPlayer player) {
        return !CopperMining.prepare(player, stack, x, y, z);
    }

    @Override
    public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        if (attacker == null || attacker.getHeldItem() != stack
            || target == null
            || attacker == target
            || attacker.worldObj != target.worldObj) return false;
        ItemDamageRules.Result applied = CopperWear.apply(stack, CopperWearPolicy.MELEE_COST, attacker);
        return applied != null && applied.getGate() == ItemDamageRules.Gate.OPEN;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        int maximum = stack.getMaxDamage();
        lines.add(
            StatCollector.translateToLocalFormatted(
                "tooltip.mitenewera.copperPickaxe.durability",
                Math.max(0, maximum - stack.getItemDamage()),
                maximum));
        lines.add(StatCollector.translateToLocal("tooltip.mitenewera.copperPickaxe.locked"));
    }
}
