package com.github.limingzxc.mitenewera.item.repair;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;

import com.github.limingzxc.mitenewera.item.repair.AnvilDurabilityRules.Inspection;
import com.github.limingzxc.mitenewera.item.repair.AnvilDurabilityRules.Status;
import com.github.limingzxc.mitenewera.testing.HostRuleCheck;
import com.github.limingzxc.mitenewera.testing.HostTestContext;

/** E04-08 / REPAIR-002. Exercise the isolated payload through compressed NBT on disk. */
public final class AnvilWearNbtHostCheck implements HostRuleCheck {

    @Override
    public String id() {
        return "E04-08-anvil-nbt";
    }

    @Override
    public void verify(HostTestContext context) throws IOException {
        roundTrip(4, 0, 198400, 0);
        roundTrip(4, 99199, 198400, 0);
        roundTrip(4, 99200, 198400, 1);
        roundTrip(4, 158719, 198400, 1);
        roundTrip(4, 158720, 198400, 2);
        roundTrip(4, 198399, 198400, 2);
        roundTrip(8, 158720, 396800, 0);
        roundTrip(43296, 2147481599, 2147481600, 2);
        checkMalformed();
        checkInvalidState();
    }

    private static void roundTrip(int factor, int damage, int capacity, int stage) throws IOException {
        Path disk = Files.createTempFile("mne-anvil-", ".dat");
        try {
            NBTTagCompound saved = AnvilWearNbt.write(factor, damage);
            require(!saved.hasKey("Stage") && !saved.hasKey("Capacity"), "Derived values must not be saved");
            try (OutputStream output = Files.newOutputStream(disk)) {
                CompressedStreamTools.writeCompressed(saved, output);
            }
            NBTTagCompound loaded;
            try (InputStream input = Files.newInputStream(disk)) {
                loaded = CompressedStreamTools.readCompressed(input);
            }
            require(saved.equals(loaded), "Compressed NBT changed during disk round trip");
            Inspection state = AnvilWearNbt.read(loaded, factor);
            require(state.getStatus() == Status.READY && !state.isDestroyed(), "Expected a live anvil");
            require(state.getDamage() == damage && state.getCapacity() == capacity, "Wrong wear or capacity");
            require(state.getStage() == stage, "Wrong stage for damage " + damage);
        } finally {
            Files.deleteIfExists(disk);
        }
    }

    private static void checkMalformed() {
        reject(() -> AnvilWearNbt.read(null, 4));
        for (String key : new String[] { "Version", "MetalFactor", "Damage" }) {
            NBTTagCompound tag = AnvilWearNbt.write(4, 17);
            int value = tag.getInteger(key);
            tag.removeTag(key);
            reject(() -> AnvilWearNbt.read(tag, 4));
            tag.setShort(key, (short) value);
            reject(() -> AnvilWearNbt.read(tag, 4));
        }
        NBTTagCompound tag = AnvilWearNbt.write(4, 17);
        reject(() -> AnvilWearNbt.read(tag, 8));
        tag.setInteger("Version", 0);
        reject(() -> AnvilWearNbt.read(tag, 4));
        tag.setInteger("Version", 2);
        reject(() -> AnvilWearNbt.read(tag, 4));
    }

    private static void checkInvalidState() {
        for (int factor : new int[] { -1, 0, 43297 }) {
            NBTTagCompound tag = AnvilWearNbt.write(4, 0);
            tag.setInteger("MetalFactor", factor);
            reject(() -> AnvilWearNbt.read(tag, factor));
            reject(() -> AnvilWearNbt.write(factor, 0));
        }
        for (int damage : new int[] { -1, 198400, 198401 }) {
            NBTTagCompound tag = AnvilWearNbt.write(4, 0);
            tag.setInteger("Damage", damage);
            reject(() -> AnvilWearNbt.read(tag, 4));
            reject(() -> AnvilWearNbt.write(4, damage));
        }
    }

    private static void reject(Runnable attempt) {
        try {
            attempt.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Invalid live anvil payload was accepted");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
