package com.github.limingzxc.mitenewera.combat;

import java.util.function.IntUnaryOperator;

import com.github.limingzxc.mitenewera.item.damage.ItemDamageRules;

/** COMBAT-006: distribute a player's pre-piercing armor budget across four slots. */
public final class ArmorWear {

    private static final int SLOT_COUNT = 4;

    private ArmorWear() {}

    public interface Equipment {

        boolean hasDamageableWearable();

        boolean isArmor(int slot);

        /** Resolve and apply one C07 allocation. Later draws must see the updated equipment. */
        ItemDamageRules.Result damage(int slot, int amount);
    }

    public static final class Result {

        public final int budget;
        /** Budget consumed by empty or non-armor slots. */
        public final int unassigned;
        public final long actualDamage;
        public final boolean lostDurability;
        public final boolean destroyed;

        private Result(int budget, int unassigned, long actualDamage, boolean destroyed) {
            this.budget = budget;
            this.unassigned = unassigned;
            this.actualDamage = actualDamage;
            this.lostDurability = actualDamage > 0;
            this.destroyed = destroyed;
        }
    }

    /** Call only once defense reaches armor wear. The minimum budget applies even to zero protection. */
    public static Result apply(float amount, boolean creative, boolean unblockable, Equipment equipment,
        IntUnaryOperator nextInt) {
        if (!Float.isFinite(amount) || amount < 0 || (double) amount > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid armor wear budget");
        }
        if (creative || unblockable || !equipment.hasDamageableWearable()) {
            return new Result(0, 0, 0, false);
        }

        int budget = Math.max(1, (int) amount);
        int remaining = budget;
        int unassigned = 0;
        long actualDamage = 0;
        boolean destroyed = false;
        while (remaining > 0) {
            int slot = draw(nextInt, SLOT_COUNT);
            boolean armor = equipment.isArmor(slot);
            // Project choice: missed slots use the same random range as a hit with multiple pieces.
            int share = armor && onlyArmor(equipment, slot) ? remaining : 1 + draw(nextInt, remaining);
            remaining -= share;
            if (armor) {
                ItemDamageRules.Result result = equipment.damage(slot, share);
                actualDamage += result.getActualDamage();
                destroyed |= result.isDestroyed();
            } else {
                unassigned += share;
            }
        }
        return new Result(budget, unassigned, actualDamage, destroyed);
    }

    private static boolean onlyArmor(Equipment equipment, int selected) {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            if (slot != selected && equipment.isArmor(slot)) return false;
        }
        return true;
    }

    private static int draw(IntUnaryOperator nextInt, int bound) {
        int draw = nextInt.applyAsInt(bound);
        if (draw < 0 || draw >= bound) throw new IllegalArgumentException("Out-of-range armor draw");
        return draw;
    }
}
