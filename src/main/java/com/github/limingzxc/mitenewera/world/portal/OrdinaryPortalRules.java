package com.github.limingzxc.mitenewera.world.portal;

/** ADV-010: one server-side player update at an ordinary portal. */
public final class OrdinaryPortalRules {

    private static final int PLAYER_COOLDOWN = 10;

    private OrdinaryPortalRules() {}

    public enum Contact {

        OUTSIDE,
        MOUNT_BLOCKED,
        ELIGIBLE;

        public static Contact collision(boolean riding, boolean ridden) {
            return riding || ridden ? MOUNT_BLOCKED : ELIGIBLE;
        }
    }

    /**
     * Supply one contact observation per update. Only explicit absence decays the counter. An eligible
     * collision refreshes a live cooldown before allowNether gates the server's dwell check.
     */
    public static Step step(int counter, int cooldown, Contact contact, boolean allowNether, boolean disableDamage) {
        if (counter < 0 || cooldown < 0 || contact == null) {
            throw new IllegalArgumentException("Nonnegative counter, cooldown and a contact observation are required");
        }
        if (contact == Contact.OUTSIDE) {
            return new Step(Math.max(0, counter - 4), cooldown, false);
        }
        if (contact == Contact.MOUNT_BLOCKED) {
            return new Step(counter, cooldown, false);
        }
        if (cooldown > 0) {
            return new Step(counter, PLAYER_COOLDOWN, false);
        }
        if (!allowNether) {
            return new Step(counter, cooldown, false);
        }
        if (counter == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Portal counter cannot be incremented");
        }
        // ADV-010 compares the old value, including when disableDamage makes the threshold zero.
        boolean trigger = counter >= (disableDamage ? 0 : 80);
        return new Step(counter + 1, trigger ? PLAYER_COOLDOWN : 0, trigger);
    }

    /** Values at the decision point, before any travel, state commit or natural cooldown countdown. */
    public static final class Step {

        private final int counter;
        private final int cooldown;
        private final boolean trigger;

        private Step(int counter, int cooldown, boolean trigger) {
            this.counter = counter;
            this.cooldown = cooldown;
            this.trigger = trigger;
        }

        public int getCounter() {
            return counter;
        }

        public int getCooldown() {
            return cooldown;
        }

        public boolean shouldTrigger() {
            return trigger;
        }
    }
}
