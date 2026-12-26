package com.github.limingzxc.mitenewera.combat;

import java.util.EnumSet;
import java.util.Objects;

/** COMBAT-004 to COMBAT-006. Both quantities describe the same hit before armor wear. */
public final class ArmorProtection {

    public final float totalProtection;
    public final float armorProtectionForWear;

    private ArmorProtection(float totalProtection, float armorProtectionForWear) {
        this.totalProtection = totalProtection;
        this.armorProtectionForWear = armorProtectionForWear;
    }

    public enum Source {
        ORDINARY,
        BYPASS_MUNDANE,
        UNBLOCKABLE
    }

    public enum Material {

        LEATHER(2),
        RUSTED_IRON(6),
        COPPER(7),
        SILVER(7),
        GOLD(6),
        IRON(8),
        ANCIENT_METAL(8),
        MITHRIL(9),
        ADAMANTIUM(10);

        private final int protection;

        Material(int protection) {
            this.protection = protection;
        }
    }

    public enum Slot {

        HEAD(5),
        CHEST(8),
        LEGS(7),
        FEET(4);

        private final int components;

        Slot(int components) {
            this.components = components;
        }
    }

    /** The caller resolves eligibility for this source and passes zero for absent or inapplicable enchantments. */
    public static final class Piece {

        private final Slot slot;
        private final double base;
        private final double special;
        private final double playerMultiplier;

        public Piece(Slot slot, Material material, boolean chain, int damage, int maxDamage, float protectionFraction,
            float applicableSpecialFraction, float applicableFallFraction) {
            if (damage < 0 || maxDamage <= 0) throw new IllegalArgumentException("Invalid armor durability");
            checkFraction(protectionFraction);
            checkFraction(applicableSpecialFraction);
            checkFraction(applicableFallFraction);
            this.slot = slot;
            int value = material.protection - (chain ? 2 : 0);
            base = slot.components * value / 24.0 * (1.0 + 0.5 * protectionFraction);
            special = base * applicableSpecialFraction + 15.0 * applicableFallFraction;
            playerMultiplier = maxDamage > 1 && damage >= maxDamage - 1 ? 0.0
                : Math.min(2.0 - 2.0 * damage / maxDamage, 1.0);
        }

        private static void checkFraction(float fraction) {
            if (!(fraction >= 0.0F && fraction <= 1.0F)) {
                throw new IllegalArgumentException("Expected an enchantment fraction between zero and one");
            }
        }
    }

    /**
     * Supply the occupied slots only, and -1 for absent Resistance. Absolute hits skip this stage entirely.
     * Keep fractional piece values until the sum so rounding cannot lower full-set defense below an integer threshold.
     */
    public static ArmorProtection snapshot(boolean player, Source source, float naturalProtection,
        int resistanceAmplifier, Piece... equipped) {
        Objects.requireNonNull(source, "source");
        if (!Float.isFinite(naturalProtection) || naturalProtection < 0 || resistanceAmplifier < -1) {
            throw new IllegalArgumentException("Invalid natural protection or Resistance amplifier");
        }
        double mundane = 0.0;
        double special = 0.0;
        if (source != Source.UNBLOCKABLE) {
            EnumSet<Slot> seen = EnumSet.noneOf(Slot.class);
            for (Piece piece : equipped) {
                if (!seen.add(piece.slot)) throw new IllegalArgumentException("Duplicate armor slot " + piece.slot);
                double multiplier = player ? piece.playerMultiplier : 0.5;
                if (source == Source.ORDINARY) mundane += piece.base * multiplier;
                special += piece.special * multiplier;
            }
        }
        double resistance = (resistanceAmplifier + 1.0) * 5.0;
        return new ArmorProtection((float) (naturalProtection + mundane + special + resistance), (float) mundane);
    }
}
