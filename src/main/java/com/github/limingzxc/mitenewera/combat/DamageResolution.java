package com.github.limingzxc.mitenewera.combat;

import java.util.Objects;
import java.util.function.DoubleSupplier;

import com.github.limingzxc.mitenewera.combat.HitRules.Hit;
import com.github.limingzxc.mitenewera.combat.HitRules.Window;
import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules;

/** PC-013..018. One eligible hit, with ordered equipment effects and a separate vitality result. */
public final class DamageResolution {

    private DamageResolution() {}

    public enum Block {
        NONE,
        WITHOUT_TOOL,
        WITH_TOOL
    }

    /** The adapter resolves source-specific facts and applies each equipment change once. */
    public interface Equipment {

        ItemDamageRules.Result wearHeldTool(float blockedAmount);

        ArmorProtection snapshot();

        ArmorWear.Result wearArmor(float budget);
    }

    public static Result resolve(Hit hit, boolean player, float health, float absorption, boolean absolute,
        boolean bypassesMundaneArmor, Block block, float piercingFraction, Equipment equipment, DoubleSupplier random) {
        checkVitality(health, absorption);
        Objects.requireNonNull(block, "block");
        Defense defense = new Defense(equipment);
        float amount = DefenseRules.apply(
            hit.toDefense,
            player,
            absolute,
            bypassesMundaneArmor,
            block == Block.WITH_TOOL,
            block != Block.NONE,
            piercingFraction,
            defense,
            random);
        return new Result(hit, player, health, absorption, amount, defense.tool, defense.armor);
    }

    /** No blocking, equipment, natural protection or potion effects in this fixture. */
    public static Result resolveUnarmored(Hit hit, boolean player, float health, float absorption) {
        checkVitality(health, absorption);
        return new Result(hit, player, health, absorption, hit.toDefense, null, null);
    }

    private static void checkVitality(float health, float absorption) {
        if (!Float.isFinite(health) || health <= 0 || !Float.isFinite(absorption) || absorption < 0) {
            throw new IllegalArgumentException("Expected a living target with nonnegative absorption");
        }
    }

    private static final class Defense implements DefenseRules.Target {

        private final Equipment equipment;
        private ArmorProtection protection;
        private ItemDamageRules.Result tool;
        private ArmorWear.Result armor;

        Defense(Equipment equipment) {
            this.equipment = equipment;
        }

        @Override
        public void wearHeldTool(float amount) {
            tool = Objects.requireNonNull(equipment.wearHeldTool(amount));
        }

        @Override
        public float totalProtection() {
            protection = equipment.snapshot();
            return protection.totalProtection;
        }

        @Override
        public float armorProtectionForWear() {
            return protection.armorProtectionForWear;
        }

        @Override
        public void wearArmor(float budget) {
            armor = Objects.requireNonNull(equipment.wearArmor(budget));
        }
    }

    public static final class Result {

        public final Hit hit;
        public final Window window;
        public final float afterDefense;
        public final float absorption;
        public final float health;
        public final float healthLost;
        public final boolean destroyed;
        public final boolean toolWorn;
        public final boolean toolDestroyed;
        public final boolean armorWorn;
        public final boolean armorDestroyed;

        private Result(Hit hit, boolean player, float oldHealth, float oldAbsorption, float amount,
            ItemDamageRules.Result tool, ArmorWear.Result armor) {
            this.hit = hit;
            afterDefense = amount;
            toolWorn = tool != null && tool.lostDurability();
            toolDestroyed = tool != null && tool.isDestroyed();
            armorWorn = armor != null && armor.lostDurability;
            armorDestroyed = armor != null && armor.destroyed;

            // Only an actual defense roll returning zero clears the comparison baseline.
            boolean immune = hit.toDefense > 0 && amount == 0;
            window = immune ? new Window(hit.window.remaining, hit.window.maximum, 0) : hit.window;
            float absorbed = Math.min(amount, oldAbsorption);
            float damage = amount > 0 ? Math.max(1, amount - absorbed) : 0;
            absorption = Math.max(0, oldAbsorption - absorbed - (player ? 0 : damage));
            health = Math.max(0, oldHealth - damage);
            healthLost = oldHealth - health;
            destroyed = health == 0;
        }

        public boolean lostHealth() {
            return healthLost > 0;
        }

        public boolean negativelyAffected() {
            return hit.knockback || lostHealth()
                || destroyed
                || toolWorn
                || toolDestroyed
                || armorWorn
                || armorDestroyed;
        }
    }
}
