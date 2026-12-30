package com.github.limingzxc.mitenewera.player.combat;

import java.util.Random;

/** PC-012..018. Damage is in half hearts. A defense snapshot predates equipment wear. */
public final class CombatRules {

    private CombatRules() {}

    public static float melee(float base, boolean critical, int level, boolean fightingBonus, boolean silverOnUndead,
        boolean bluntOnSkeleton, float enchantment, boolean suspended) {
        if (base <= 0) return 0;
        float amount = critical ? base * 1.5f : base;
        if (level < 0 || fightingBonus) amount *= 1 + (level < 0 ? .02f : .005f) * level;
        if (silverOnUndead) amount *= 1.25f;
        if (bluntOnSkeleton) amount *= 2;
        amount += enchantment;
        return suspended && amount > 1 ? 1 + (amount - 1) * .5f : amount;
    }

    public static boolean weak(boolean protectsHands, float health, boolean energy, double attack) {
        return !protectsHands && (health < 2 || !energy || attack < 1);
    }

    public static float monster(float current, float base, float enchantment, boolean frenzied) {
        return current + (frenzied ? base * .5f : 0) + enchantment;
    }

    public static float armorCondition(int maxDamage, int damage, boolean player) {
        if (!player) return .5f;
        if (maxDamage <= 1) return 1;
        if (damage >= maxDamage - 1) return 0;
        return Math.min(2 - damage / (float) maxDamage * 2, 1);
    }

    public static float armorPiece(int components, int material, float protectionFraction, float condition) {
        float base = components * material / 24f;
        return (base + base * protectionFraction * .5f) * condition;
    }

    /** ItemArmor.getTotalArmorProtection fits near-integers before truncating the wear budget. */
    public static float armorTotal(float sum) {
        int whole = Math.round(sum);
        return Math.abs(sum - whole) <= .0001f ? whole : sum;
    }

    public static final class Defense {

        public final float amount, armorWear, effective;
        public final boolean player, absolute;

        public Defense(float incoming, boolean absolute, boolean blocking, float armor, float total,
            float piercingFraction, boolean player) {
            if (!Float.isFinite(incoming) || !Float.isFinite(total)
                || !Float.isFinite(armor)
                || !Float.isFinite(piercingFraction)
                || piercingFraction < 0
                || piercingFraction > 1
                || armor < 0
                || total < 0) throw new IllegalArgumentException("Invalid defense inputs");
            this.player = player;
            this.absolute = absolute;
            amount = incoming <= 0 ? 0 : !absolute && blocking ? Math.max(1, incoming * .5f) : incoming;
            armorWear = absolute ? 0 : Math.min(armor, amount);
            effective = absolute ? 0 : Math.max(total - piercingFraction * 5, 0);
        }

        /** Draw only after the caller has submitted the wear request, and stop on the first success. */
        public Result resolve(float absorption, Random random) {
            float hit = amount;
            if (!absolute && hit > 0) {
                if (player && effective >= hit) {
                    int excess = (int) (effective - hit);
                    for (int i = -1; i < excess; i++) if (random.nextFloat() < .2f) {
                        hit = 0;
                        break;
                    }
                }
                if (hit > 0) hit = Math.max(hit - effective, 1);
            }
            return new Result(hit, Math.max(absorption, 0), player);
        }
    }

    public static final class Result {

        public final float afterDefense, healthDamage, remainingAbsorption;
        public final boolean fullyPrevented;

        private Result(float hit, float absorption, boolean player) {
            afterDefense = hit;
            fullyPrevented = hit == 0;
            healthDamage = fullyPrevented ? 0 : Math.max(1, hit - absorption);
            remainingAbsorption = Math.max(0, absorption - hit - (player ? 0 : healthDamage));
        }
    }
}
