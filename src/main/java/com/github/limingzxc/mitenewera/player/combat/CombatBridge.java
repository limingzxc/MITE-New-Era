package com.github.limingzxc.mitenewera.player.combat;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.ISpecialArmor;

import com.github.limingzxc.mitenewera.item.EarlyTool;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules;
import com.github.limingzxc.mitenewera.player.PlayerStateModule;
import com.github.limingzxc.mitenewera.player.action.ActionCostRules;
import com.github.limingzxc.mitenewera.player.action.ActionCosts;
import com.github.limingzxc.mitenewera.player.metabolism.FoodStatsBridge;
import com.github.limingzxc.mitenewera.player.progression.ProgressionRules;

/** E02. Host attack gates and Forge events remain in the attack path. Only one owner applies defense. */
public final class CombatBridge {

    private CombatBridge() {}

    public interface Access {

        void mitenewera$prevented();
    }

    private static final int[] COMPONENTS = { 5, 8, 7, 4 };

    public static boolean active(EntityLivingBase entity) {
        return !entity.worldObj.isRemote && FoodStatsBridge.isEnabled();
    }

    public static void initialAttributes(EntityLivingBase target) {
        if (!FoodStatsBridge.isEnabled()) return;
        Class<?> type = target.getClass();
        if (type == EntityCow.class) {
            target.getEntityAttribute(SharedMonsterAttributes.maxHealth)
                .setBaseValue(20);
        } else if (type == EntityZombie.class) {
            target.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                .setBaseValue(5);
        } else if (type == EntitySkeleton.class) {
            target.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                .setBaseValue(4);
            target.getEntityAttribute(SharedMonsterAttributes.maxHealth)
                .setBaseValue(6);
            target.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                .setBaseValue(.3f);
        } else if (type == EntitySpider.class) {
            target.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                .setBaseValue(4);
            target.getEntityAttribute(SharedMonsterAttributes.maxHealth)
                .setBaseValue(12);
            target.getEntityAttribute(SharedMonsterAttributes.followRange)
                .setBaseValue(28);
            target.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                .setBaseValue(1);
        }
    }

    public static boolean weak(DamageSource source) {
        if (!(source.getEntity() instanceof EntityPlayer) || !"player".equals(source.damageType)) return false;
        EntityPlayer player = (EntityPlayer) source.getEntity();
        ItemStack held = player.getHeldItem();
        Item item = held == null ? null : held.getItem();
        boolean protectedHand = item == Items.stick || item == Items.bone
            || item instanceof EarlyTool
            || item instanceof ItemTool
            || item instanceof ItemSword
            || item instanceof ItemHoe
            || item instanceof ItemBow;
        return CombatRules.weak(
            protectedHand,
            player.getHealth(),
            PlayerStateModule.getOrCreate(player)
                .hasFoodEnergy(),
            player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                .getAttributeValue());
    }

    public static boolean strike(EntityPlayer player, Entity target, DamageSource source, float hostAmount) {
        if (!active(player)) return target.attackEntityFrom(source, hostAmount);
        float base = (float) player.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .getAttributeValue();
        boolean critical = player.fallDistance > 0 && !player.onGround
            && !player.isOnLadder()
            && !player.isInWater()
            && !player.isPotionActive(Potion.blindness)
            && player.ridingEntity == null
            && target instanceof EntityLivingBase;
        // Host already resolved the target enchantment. Do not evaluate it (or its RNG) twice.
        float enchantment = hostAmount - (critical ? base * 1.5f : base);
        int level = ProgressionRules.levelForRawXp(
            PlayerStateModule.getOrCreate(player)
                .getRawXp(),
            player.capabilities.isCreativeMode);
        float amount = CombatRules.melee(
            base,
            critical,
            level,
            true,
            false,
            false,
            enchantment,
            !player.onGround && (player.isInWater() || player.handleLavaMovement()));
        if (amount <= 0) return false;
        boolean affected = target.attackEntityFrom(source, amount);
        ActionCosts.charge(player, ActionCostRules.meleeCost(true, 0));
        return affected;
    }

    public static boolean apply(EntityLivingBase target, DamageSource source, float amount) {
        if (!active(target)) return false;
        if (amount < 1 || !Float.isFinite(amount) || target.isEntityInvulnerable()) return true;
        // Third-party armor with a custom Forge contract keeps that entire pipeline.
        for (int slot = 1; slot <= 4; slot++) {
            ItemStack piece = target.getEquipmentInSlot(slot);
            if (piece != null && piece.getItem() instanceof ISpecialArmor) return false;
        }
        amount = ForgeHooks.onLivingHurt(target, source, amount);
        if (amount <= 0 || !Float.isFinite(amount)) return true;
        EntityPlayer player = target instanceof EntityPlayer ? (EntityPlayer) target : null;
        boolean absolute = source == DamageSource.inWall || source == DamageSource.outOfWorld
            || (source.isDamageAbsolute() && source != DamageSource.starve);
        boolean unblockable = source == DamageSource.starve || source == DamageSource.drown || source == POISON;
        boolean bypass = unblockable || source.isUnblockable() && source != DamageSource.onFire;
        boolean blocking = player != null && !bypass && player.isBlocking();
        float armor = 0, bonus = 0;
        if (!absolute && !unblockable) {
            for (int slot = 1; slot <= 4; slot++) {
                ItemStack piece = target.getEquipmentInSlot(slot);
                if (piece == null || !(piece.getItem() instanceof ItemArmor)) continue;
                ItemArmor item = (ItemArmor) piece.getItem();
                int value;
                switch (item.getArmorMaterial()) {
                    case CLOTH:
                        value = 2;
                        break;
                    case IRON:
                        value = 8;
                        break;
                    case CHAIN:
                    case GOLD:
                        value = 6;
                        break;
                    default:
                        value = 0;
                        break;
                }
                float condition = CombatRules
                    .armorCondition(piece.getMaxDamage(), piece.getItemDamage(), player != null);
                float base = CombatRules
                    .armorPiece(COMPONENTS[item.armorType], value, fraction(piece, Enchantment.protection), condition);
                if (!bypass) armor += base;
                if (source == DamageSource.fall) bonus += 15 * fraction(piece, Enchantment.featherFalling) * condition;
                if (source.isFireDamage()) bonus += base * fraction(piece, Enchantment.fireProtection);
                if (source.isExplosion()) bonus += base * fraction(piece, Enchantment.blastProtection);
                if (source.isProjectile()) bonus += base * fraction(piece, Enchantment.projectileProtection);
            }
        }
        float total = CombatRules.armorTotal(armor + bonus);
        PotionEffect resistance = target.getActivePotionEffect(Potion.resistance);
        if (resistance != null) total += 5 * Math.max(0, Math.min(256, resistance.getAmplifier() + 1));
        CombatRules.Defense defense = new CombatRules.Defense(
            amount,
            absolute,
            blocking,
            CombatRules.armorTotal(armor),
            total,
            0,
            player != null);
        if (blocking && !absolute
            && player.getHeldItem() != null
            && player.getHeldItem()
                .getItem() instanceof EarlyTool)
            EarlyTool.wear(player, player.getHeldItem(), (int) (defense.amount * 100));
        if (!absolute && !unblockable && player != null && !player.capabilities.isCreativeMode)
            wearArmor(player, source, Math.max(1, (int) defense.armorWear));
        CombatRules.Result result = defense.resolve(target.getAbsorptionAmount(), target.getRNG());
        if (result.fullyPrevented) {
            ((Access) target).mitenewera$prevented();
            return true;
        }
        float old = target.getHealth();
        target.setAbsorptionAmount(result.remainingAbsorption);
        target.setHealth(old - result.healthDamage);
        if (target.getHealth() < old) {
            if (player != null) ActionCosts.charge(
                player,
                ActionCostRules.receivedDamageCost(source == DamageSource.onFire ? .3f : source.getHungerDamage()));
            target.func_110142_aN()
                .func_94547_a(source, old, result.healthDamage);
        }
        return true;
    }

    private static float fraction(ItemStack piece, Enchantment enchantment) {
        return Math.min(
            1,
            Math.max(0, EnchantmentHelper.getEnchantmentLevel(enchantment.effectId, piece))
                / (float) enchantment.getMaxLevel());
    }

    private static void wearArmor(EntityPlayer player, DamageSource source, int left) {
        ItemStack[] pieces = player.inventory.armorInventory;
        while (left > 0) {
            int count = 0;
            for (ItemStack piece : pieces)
                if (piece != null && piece.getItem() instanceof ItemArmor && piece.isItemStackDamageable()) count++;
            if (count == 0) return;
            int slot = player.getRNG()
                .nextInt(4);
            ItemStack selected = pieces[slot];
            boolean armor = selected != null && selected.getItem() instanceof ItemArmor
                && selected.isItemStackDamageable();
            int portion = armor && count == 1 ? left
                : 1 + player.getRNG()
                    .nextInt(left);
            left -= portion;
            if (!armor) continue;
            if (selected.stackSize != 1 || selected.getItemDamage() >= selected.getMaxDamage()) continue;
            ItemArmor item = (ItemArmor) selected.getItem();
            boolean leather = item.getArmorMaterial() == ItemArmor.ArmorMaterial.CLOTH;
            boolean metal = !leather && item.getArmorMaterial() != ItemArmor.ArmorMaterial.DIAMOND;
            boolean lava = source == DamageSource.lava;
            boolean fire = source.isFireDamage() && !lava;
            ItemDamageRules.Result wear = ItemDamageRules.evaluate(
                new ItemDamageRules.ItemState(
                    selected.getMaxDamage(),
                    selected.getItemDamage(),
                    1,
                    fraction(selected, Enchantment.unbreaking)),
                portion,
                new ItemDamageRules.SourceFacts(false, false, fire, lava),
                new ItemDamageRules.MaterialFacts(!fire || leather, leather, metal),
                new ItemDamageRules.OwnerFacts(true, player.capabilities.isCreativeMode, true, false, false),
                player.getRNG()::nextFloat);
            if (wear.isDestroyed()) {
                player.renderBrokenItemStack(selected);
                pieces[slot] = null;
            } else if (wear.lostDurability()) selected.setItemDamage(wear.getDamage());
        }
    }

    public static final DamageSource POISON = new DamageSource("poison").setDamageBypassesArmor();
}
