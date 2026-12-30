package com.github.limingzxc.mitenewera.item;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.UseHoeEvent;

import com.github.limingzxc.mitenewera.harvest.HarvestRules;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules;
import com.google.common.collect.Multimap;

import cpw.mods.fml.common.eventhandler.Event;

/** EQUIP-001..003. Auxiliary zero, independent grade and int wear. */
public final class EarlyTool extends HighDurabilityItem {

    private static final String QUALITY = "MNEQuality";
    private static final float[] DURABILITY = { .5f, .75f, 1f, 1.5f, 2f };

    public enum Kind {

        KNIFE("plant", false, 400, 2, 1f, 2, .5f),
        HATCHET("wood", false, 400, 2, 4f / 3f, 3, 4f / 3f),
        AXE("wood", false, 1200, 4, 1f, 4, 1f),
        SHOVEL("soil", false, 400, 4, .5f, 2, 1f),
        HOE("soil", true, 3200, 2, 2f, 4, 2f),
        PICK("rock", true, 4800, 4, 1f, 5, 1f);

        private final int base;
        private final float attackDecay;
        private final HarvestRules.Tool ordinary;
        private final HarvestRules.Tool special;
        private final int attack;
        private final boolean metal;

        Kind(String material, boolean metal, int base, float efficiency, float decay, int attack, float attackDecay) {
            this.base = base;
            this.attack = attack;
            this.attackDecay = attackDecay;
            this.metal = metal;
            float multiplier = metal ? 1.75f : 1.25f;
            boolean cutsPlants = "plant".equals(material);
            boolean cutsSandstone = "wood".equals(material);
            boolean effectiveOnClay = !cutsPlants && !("soil".equals(material) && metal);
            ordinary = new HarvestRules.Tool(
                effectiveOnClay ? new HashSet<>(Arrays.asList(material, "clay")) : Collections.singleton(material),
                Collections.emptySet(),
                2,
                metal,
                efficiency,
                multiplier,
                decay,
                true);
            special = cutsSandstone
                ? new HarvestRules.Tool(
                    Collections.singleton("rock"),
                    Collections.emptySet(),
                    2,
                    false,
                    efficiency * .5f,
                    multiplier,
                    decay * 1.875f,
                    true)
                : cutsPlants
                    ? new HarvestRules.Tool(
                        Collections.singleton(material),
                        Collections.emptySet(),
                        2,
                        false,
                        efficiency,
                        multiplier,
                        .5f,
                        true)
                    : ordinary;
        }

        public HarvestRules.Tool mining(Block block) {
            Material material = block.getMaterial();
            if ((this == AXE || this == HATCHET) && block == Blocks.sandstone) return special;
            if (this == KNIFE
                && (material == Material.plants || material == Material.vine || material == Material.cloth))
                return special;
            return ordinary;
        }

        public boolean isMetal() {
            return metal;
        }

        public int maximum(int grade) {
            if (grade < 0 || grade > (isMetal() ? 4 : 3)) throw new IllegalArgumentException("Unsupported grade");
            return Math.round(base * DURABILITY[grade]);
        }
    }

    private final Kind kind;

    public EarlyTool(Kind kind, String texture) {
        super(kind.base);
        this.kind = kind;
        setCreativeTab(CreativeTabs.tabTools);
        setTextureName(texture);
        setFull3D();
        if (kind == Kind.PICK) setHarvestLevel("pickaxe", 2);
        if (kind == Kind.HATCHET || kind == Kind.AXE) setHarvestLevel("axe", 1);
        if (kind == Kind.SHOVEL) setHarvestLevel("shovel", 1);
    }

    public Kind kind() {
        return kind;
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int pass) {
        return kind.isMetal() ? 0xff9961 : super.getColorFromItemStack(stack, pass);
    }

    public ItemStack crafted(int quality) {
        kind.maximum(quality);
        ItemStack stack = createStack(1, 0);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(QUALITY, quality);
        stack.setTagCompound(tag);
        return stack;
    }

    public int quality(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        int value = tag == null || !tag.hasKey(QUALITY, 3) ? 2 : tag.getInteger(QUALITY);
        return value >= 0 && value <= (kind.isMetal() ? 4 : 3) ? value : 2;
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return kind.maximum(quality(stack));
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int face, float dx,
        float dy, float dz) {
        if (kind != Kind.HOE || face != 1
            || !world.isAirBlock(x, y + 1, z)
            || !player.canPlayerEdit(x, y, z, face, stack)
            || player.getHeldItem() != stack
            || stack.stackSize != 1
            || stack.getItemDamage() >= stack.getMaxDamage()) return false;
        Block block = world.getBlock(x, y, z);
        if (block != Blocks.grass && block != Blocks.dirt) return false;
        UseHoeEvent event = new UseHoeEvent(player, stack, world, x, y, z);
        if (MinecraftForge.EVENT_BUS.post(event) || event.getResult() == Event.Result.DENY) return false;
        if (event.getResult() == Event.Result.ALLOW || world.isRemote) return true;
        if (world.getBlock(x, y, z) != block || !world.setBlock(x, y, z, Blocks.farmland)) return false;
        world.playSoundEffect(x + .5, y + .5, z + .5, Blocks.farmland.stepSound.getStepResourcePath(), 1, .8f);
        return true;
    }

    @Override
    public boolean canHarvestBlock(Block block, ItemStack stack) {
        if (block == Blocks.sandstone && (kind == Kind.HATCHET || kind == Kind.AXE)) return true;
        if (block == Blocks.web && kind == Kind.KNIFE) return true;
        return kind == Kind.PICK && "pickaxe".equals(block.getHarvestTool(0)) && block.getHarvestLevel(0) <= 2;
    }

    @Override
    public Multimap<String, AttributeModifier> getItemAttributeModifiers() {
        Multimap<String, AttributeModifier> values = super.getItemAttributeModifiers();
        values.put(
            SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName(),
            new AttributeModifier(field_111210_e, "Early tool", kind.attack, 0));
        return values;
    }

    @Override
    public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        if (attacker instanceof EntityPlayer) wear((EntityPlayer) attacker, stack, (int) (100 * kind.attackDecay));
        return true;
    }

    /** Only the owner of the completed host action can submit one generic wear request. */
    public static void wear(EntityPlayer owner, ItemStack stack, int amount) {
        if (amount <= 0 || owner.worldObj.isRemote
            || owner.getHeldItem() != stack
            || stack == null
            || !(stack.getItem() instanceof EarlyTool)
            || stack.stackSize != 1
            || owner.capabilities.isCreativeMode) return;
        int level = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack);
        float fraction = Math.min(1f, Math.max(0, level) / (float) Enchantment.unbreaking.getMaxLevel());
        int max = stack.getMaxDamage();
        ItemDamageRules.Result result = ItemDamageRules.evaluate(
            new ItemDamageRules.ItemState(max, Math.min(stack.getItemDamage(), max - 1), 1, fraction),
            amount,
            new ItemDamageRules.SourceFacts(false, false, false, false),
            new ItemDamageRules.MaterialFacts(true, false, ((EarlyTool) stack.getItem()).kind.isMetal()),
            new ItemDamageRules.OwnerFacts(true, false, false, true, false),
            owner.getRNG()::nextFloat);
        if (result.isDestroyed()) {
            owner.renderBrokenItemStack(stack);
            stack.stackSize = 0;
            owner.destroyCurrentEquippedItem();
        } else if (result.lostDurability()) stack.setItemDamage(result.getDamage());
    }
}
