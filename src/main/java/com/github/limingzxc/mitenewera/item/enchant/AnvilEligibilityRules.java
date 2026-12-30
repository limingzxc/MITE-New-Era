package com.github.limingzxc.mitenewera.item.enchant;

/** G02-07 / ADV-004. Only selects an enchantment entry, without changing either input. */
public final class AnvilEligibilityRules {

    private AnvilEligibilityRules() {}

    public enum Entry {
        NONE,
        ENCHANT_FROM_BOOK,
        DISENCHANT
    }

    public enum SecondItem {
        ENCHANTED_BOOK,
        DISENCHANTING_BOTTLE,
        OTHER
    }

    public static final class Target {

        private final boolean enchantable;
        private final boolean enchanted;

        public Target(boolean enchantable, boolean enchanted) {
            this.enchantable = enchantable;
            this.enchanted = enchanted;
        }
    }

    /** Null denotes an empty slot. The caller resolves whether the book contains any applicable enchantment. */
    public static Entry select(Target target, SecondItem second, boolean bookApplies) {
        if (target == null || second == null) return Entry.NONE;
        if (second == SecondItem.ENCHANTED_BOOK && target.enchantable && !target.enchanted && bookApplies) {
            return Entry.ENCHANT_FROM_BOOK;
        }
        if (second == SecondItem.DISENCHANTING_BOTTLE && target.enchanted) {
            return Entry.DISENCHANT;
        }
        return Entry.NONE;
    }
}
