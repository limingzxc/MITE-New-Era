package com.github.limingzxc.mitenewera.player.progression;

/** SURV-026. The game thread owns one snapshot per player death and one claim per spawned orb. */
public final class DeathExperience {

    private final String owner;
    private final int deathXp;
    private boolean settled;

    public DeathExperience(String owner, int deathXp) {
        this(owner, deathXp, false);
    }

    public DeathExperience(String owner, int deathXp, boolean settled) {
        if (owner == null || owner.isEmpty()) throw new IllegalArgumentException("Death requires a username");
        this.owner = owner;
        this.deathXp = deathXp;
        this.settled = settled;
    }

    public String owner() {
        return owner;
    }

    public int deathXp() {
        return deathXp;
    }

    public boolean settled() {
        return settled;
    }

    public static int respawnXp(int xp) {
        int firstLevel = ProgressionRules.xpRequiredForLevel(1);
        return xp < firstLevel ? Math.max(ProgressionRules.MIN_RAW_XP, xp - firstLevel) : 0;
    }

    /** An absent owner is an ordinary free orb. A malformed present owner must not unlock it. */
    public static boolean canPickUp(String owner, String username, boolean server, boolean reachable, int pickupDelay,
        int xpCooldown) {
        return server && reachable
            && pickupDelay == 0
            && xpCooldown == 0
            && (owner == null || (!owner.isEmpty() && owner.equals(username)));
    }

    /** The first server decision at deathTime 20 is final, including a decision to drop nothing. */
    public Drop settle(int deathTime, boolean server, boolean doMobLoot, boolean keepInventory,
        boolean playerOrRecentlyHit, boolean child) {
        if (!server || deathTime != 20 || settled) return null;
        settled = true;
        int total = deathXp / 3;
        if (!doMobLoot || keepInventory || !playerOrRecentlyHit || child || total <= 0) return null;
        return new Drop(owner, total);
    }

    public static final class Drop {

        private final String owner;
        private int remaining;

        private Drop(String owner, int total) {
            this.owner = owner;
            remaining = total;
        }

        public int remaining() {
            return remaining;
        }

        /** The host chooses the denomination. Each allocation draws from the same finite total. */
        public Orb split(int value) {
            if (value <= 0 || value > remaining) throw new IllegalArgumentException("Invalid orb value");
            remaining -= value;
            return new Orb(owner, value);
        }
    }

    public static final class Orb {

        public static final int INITIAL_AGE = -18000;
        public final String owner;
        public final int value;
        private boolean consumed;

        private Orb(String owner, int value) {
            this.owner = owner;
            this.value = value;
        }

        /** Only player death orbs enter here. A null result leaves both the player and orb unchanged. */
        public Pickup pickup(String username, boolean server, boolean reachable, int pickupDelay, int xpCooldown) {
            if (consumed || !canPickUp(owner, username, server, reachable, pickupDelay, xpCooldown)) {
                return null;
            }
            consumed = true;
            return new Pickup(value);
        }
    }

    public static final class Pickup {

        public final int xp;
        public final int cooldown = 2;

        private Pickup(int xp) {
            this.xp = xp;
        }
    }
}
