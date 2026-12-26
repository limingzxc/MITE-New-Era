package com.github.limingzxc.mitenewera.combat;

import java.util.function.DoubleSupplier;

/** COMBAT-004, after the hit interval check and before absorption. */
public final class DefenseRules {

    private DefenseRules() {}

    /** Source-specific protection and wear callbacks for a single hit. */
    public interface Target {

        void wearHeldTool(float blockedAmount);

        float totalProtection();

        /** Includes ordinary protection but excludes additional specialized enchantments. */
        float armorProtectionForWear();

        /** Receives the unrounded budget. The target resolves actual equipment loss. */
        void wearArmor(float budget);
    }

    public static float apply(float amount, boolean player, boolean absolute, boolean bypassesMundaneArmor,
        boolean blockingWithTool, boolean blocking, float piercingFraction, Target target, DoubleSupplier random) {
        if (amount <= 0.0F) return 0.0F;
        if (!Float.isFinite(amount)) throw new IllegalArgumentException("Invalid incoming amount");
        if (absolute) return amount;
        if (!(piercingFraction >= 0.0F && piercingFraction <= 1.0F)) {
            throw new IllegalArgumentException("Invalid piercing fraction");
        }

        if (player && blocking && !bypassesMundaneArmor) {
            amount = Math.max(amount * 0.5F, 1.0F);
            if (blockingWithTool) target.wearHeldTool(amount);
        }

        // Wear can break armor. This hit still uses the pre-wear protection.
        float total = target.totalProtection();
        float armor = target.armorProtectionForWear();
        if (!(total >= 0.0F && total < Integer.MAX_VALUE) || !Float.isFinite(armor) || armor < 0.0F) {
            throw new IllegalArgumentException("Invalid protection");
        }
        target.wearArmor(Math.min(armor, amount));

        float effective = Math.max(total - piercingFraction * 5.0F, 0.0F);
        if (player && effective >= amount) {
            for (int i = (int) (effective - amount); i >= 0; i--) {
                double draw = random.getAsDouble();
                if (!(draw >= 0 && draw < 1)) throw new IllegalArgumentException("Invalid defense draw");
                if (draw < 0.2) return 0.0F;
            }
        }
        return Math.max(amount - effective, 1.0F);
    }
}
