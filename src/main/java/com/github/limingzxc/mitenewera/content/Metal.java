package com.github.limingzxc.mitenewera.content;

import java.util.Locale;

/** EQUIP-002 durability factors in the order of recipe groups 103–109 and 110–116. */
public enum Metal {

    COPPER(4),
    SILVER(4),
    GOLD(4),
    IRON(8),
    MITHRIL(64),
    ADAMANTIUM(256),
    ANCIENT_METAL(16);

    public final String key;
    public final float durability;

    Metal(float durability) {
        this.key = name().toLowerCase(Locale.ROOT);
        this.durability = durability;
    }
}
