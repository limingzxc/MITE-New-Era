package com.github.limingzxc.mitenewera.item.repair;

import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.item.repair.AnvilDurabilityRules.Inspection;
import com.github.limingzxc.mitenewera.item.repair.AnvilDurabilityRules.Status;

/** E04-08. Project format for a live anvil. Capacity and stage are derived from the owner's material. */
public final class AnvilWearNbt {

    private static final int VERSION = 1;
    private static final int TAG_INT = 3;

    private AnvilWearNbt() {}

    public static NBTTagCompound write(int factor, int damage) {
        requireLive(factor, damage);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Version", VERSION);
        tag.setInteger("MetalFactor", factor);
        tag.setInteger("Damage", damage);
        return tag;
    }

    /** The owner supplies the expected metal factor independently of the saved payload. */
    public static Inspection read(NBTTagCompound tag, int expectedFactor) {
        if (tag == null || !tag.hasKey("Version", TAG_INT) || tag.getInteger("Version") != VERSION) {
            throw new IllegalArgumentException("Missing or unsupported anvil wear version");
        }
        if (!tag.hasKey("MetalFactor", TAG_INT) || tag.getInteger("MetalFactor") != expectedFactor) {
            throw new IllegalArgumentException("Anvil wear material mismatch");
        }
        if (!tag.hasKey("Damage", TAG_INT)) {
            throw new IllegalArgumentException("Missing or malformed anvil wear");
        }
        return requireLive(expectedFactor, tag.getInteger("Damage"));
    }

    private static Inspection requireLive(int factor, int damage) {
        Inspection state = AnvilDurabilityRules.inspect(damage, factor);
        if (state.getStatus() != Status.READY || state.isDestroyed()) {
            throw new IllegalArgumentException("Invalid or destroyed anvil, factor=" + factor + ", damage=" + damage);
        }
        return state;
    }
}
