package com.github.limingzxc.mitenewera.combat;

/** Computes the raw player melee amount from already-resolved attack facts. */
public final class MeleeDamageRules {

    private MeleeDamageRules() {}

    public static float calculate(Inputs input) {
        float attack = input.attackAttribute;
        if (attack <= 0.0F) return 0.0F;

        if (input.critical) attack *= 1.5F;

        float levelModifier = levelModifier(input.level);
        if (levelModifier < 0.0F || !input.skillsEnabled || input.hasFighting) {
            attack *= 1.0F + levelModifier;
        }

        if (input.silverWeapon && input.undeadTarget) attack *= 1.25F;
        if (input.clubOrWarhammer && input.skeletonTarget) attack *= 2.0F;

        attack += input.targetEnchantmentDamage;

        if (input.floatingLiquid && attack > 1.0F) {
            attack = 1.0F + (attack - 1.0F) * 0.5F;
        }
        return attack;
    }

    private static float levelModifier(int level) {
        return level > 0 ? 0.005F * level : 0.02F * level;
    }

    /** Immutable snapshot supplied by a later host adapter. */
    public static final class Inputs {

        public final float attackAttribute;
        public final float targetEnchantmentDamage;
        public final int level;
        public final boolean critical;
        public final boolean skillsEnabled;
        public final boolean hasFighting;
        public final boolean silverWeapon;
        public final boolean undeadTarget;
        public final boolean clubOrWarhammer;
        public final boolean skeletonTarget;
        public final boolean floatingLiquid;

        public Inputs(float attackAttribute, float targetEnchantmentDamage, int level, boolean critical,
            boolean skillsEnabled, boolean hasFighting, boolean silverWeapon, boolean undeadTarget,
            boolean clubOrWarhammer, boolean skeletonTarget, boolean floatingLiquid) {
            this.attackAttribute = attackAttribute;
            this.targetEnchantmentDamage = targetEnchantmentDamage;
            this.level = level;
            this.critical = critical;
            this.skillsEnabled = skillsEnabled;
            this.hasFighting = hasFighting;
            this.silverWeapon = silverWeapon;
            this.undeadTarget = undeadTarget;
            this.clubOrWarhammer = clubOrWarhammer;
            this.skeletonTarget = skeletonTarget;
            this.floatingLiquid = floatingLiquid;
        }
    }
}
