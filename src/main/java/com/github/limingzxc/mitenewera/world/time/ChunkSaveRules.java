package com.github.limingzxc.mitenewera.world.time;

/** DIFF-W-124. Caller supplies the result of per-entity persistence checks, not a broad hasEntities flag. */
public final class ChunkSaveRules {

    private ChunkSaveRules() {}

    public static boolean needsSave(boolean empty, boolean modified, boolean pendingAfterReplay, long worldAge,
        long lastReplayAge, boolean force, boolean hasWritableEntity, long lastSaveAge) {
        if (worldAge < 0 || lastReplayAge < 0 || lastSaveAge < 0) {
            throw new IllegalArgumentException("Nonnegative ages required");
        }
        if (empty) return false;
        if (modified) return true;
        // A negative difference is intentionally eligible.
        if (pendingAfterReplay && worldAge - lastReplayAge < 100) return true;
        if (!hasWritableEntity) return false;
        return force ? worldAge != lastSaveAge : worldAge - lastSaveAge >= 600;
    }
}
