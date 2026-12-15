package com.github.limingzxc.mitenewera.player.food;

import com.github.limingzxc.mitenewera.content.ContentCatalog;
import com.github.limingzxc.mitenewera.content.ContentCatalog.FoodDefinition;
import com.github.limingzxc.mitenewera.content.ContentCatalog.ItemDefinition;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.Intake;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.IntakeResult;
import com.github.limingzxc.mitenewera.player.nutrition.LongTermNutritionRules.ResistanceTier;

/**
 * PC-008/009 ordinary-food rule transaction. This is server-owned use state and a single completion plan,
 * not an inventory, FoodStats, Potion or network adapter. The host must atomically commit the plan in place of
 * vanilla onEaten, never call both. Sessions are transient and must be cancelled on logout/death/reload.
 */
public final class FoodUseRules {

    public static final int ORDINARY_FOOD_USE_TICKS = 32;

    private FoodUseRules() {}

    public enum Reason {
        ALLOWED,
        UNDERWATER,
        CONFUSION,
        EMPTY_HAND,
        NOT_INGESTIBLE,
        INVALID_STACK,
        CAPACITY,
        ANIMAL_CURSE,
        PLANT_CURSE,
        DRINK_CURSE,
        HELD_CHANGED,
        NOT_READY,
        ENDED,
        INTERRUPTED
    }

    /**
     * Explicit ordinary-food behavior facts, not defaults for milk, potions or bowls with custom callbacks.
     * Unknown item definitions cannot be turned into usable food merely because their food profile is known.
     */
    public static final class FoodUseDefinition {

        private final String itemId;
        private final String contentVersion;
        private final int stackLimit;
        private final FoodDefinition food;
        private final boolean alwaysEdible;
        private final boolean animal;
        private final boolean plant;
        private final boolean drink;
        private final boolean seeds;
        private final String producedItemId;

        public FoodUseDefinition(ContentCatalog catalog, String itemId, boolean alwaysEdible, boolean animal,
            boolean plant, boolean drink, boolean seeds, String producedItemId) {
            if (catalog == null) throw new IllegalArgumentException("Content catalog is required");
            ItemDefinition item = catalog.requireActiveItem(itemId);
            if (item.getFoodId() == null) throw new IllegalArgumentException("Item has no food profile: " + itemId);
            this.food = catalog.requireActiveFood(item.getFoodId());
            if (producedItemId != null) catalog.requireActiveItem(producedItemId);
            this.itemId = itemId;
            this.contentVersion = catalog.getContentVersion();
            this.stackLimit = item.getKnownStackLimit()
                .getAsInt();
            this.alwaysEdible = alwaysEdible;
            this.animal = animal;
            this.plant = plant;
            this.drink = drink;
            this.seeds = seeds;
            this.producedItemId = producedItemId;
        }

        public String getItemId() {
            return itemId;
        }

        public String getContentVersion() {
            return contentVersion;
        }
    }

    /** Snapshot of the authoritative held stack; fingerprint includes aux/NBT, revision covers replacement. */
    public static final class HeldStack {

        private final String actorId;
        private final int slot;
        private final String instanceId;
        private final long revision;
        private final String itemId;
        private final String fingerprint;
        private final int count;

        public HeldStack(String actorId, int slot, String instanceId, long revision, String itemId, String fingerprint,
            int count) {
            this.actorId = text(actorId);
            this.instanceId = text(instanceId);
            this.itemId = text(itemId);
            this.fingerprint = text(fingerprint);
            if (slot < 0 || revision < 0 || count < 0) {
                throw new IllegalArgumentException("Slot, revision and count must be nonnegative");
            }
            this.slot = slot;
            this.revision = revision;
            this.count = count;
        }

        public boolean matches(HeldStack current) {
            return current != null && actorId.equals(current.actorId)
                && slot == current.slot
                && instanceId.equals(current.instanceId)
                && revision == current.revision
                && itemId.equals(current.itemId)
                && fingerprint.equals(current.fingerprint)
                && count == current.count;
        }
    }

    /** Borrowed current state. Signed satiation preserves SURV-020's lack of a lower clamp. */
    public static final class State {

        private final int satiation;
        private final int nutrition;
        private final int capacity;
        private final LongTermNutritionRules.State longTerm;

        public State(int satiation, int nutrition, int capacity, LongTermNutritionRules.State longTerm) {
            if (capacity < 1 || satiation > capacity || nutrition < 0 || nutrition > capacity || longTerm == null) {
                throw new IllegalArgumentException("Food state and its current capacity are required");
            }
            this.satiation = satiation;
            this.nutrition = nutrition;
            this.capacity = capacity;
            this.longTerm = longTerm;
        }
    }

    /** Queried afresh on each advance and completion; curse discovery side effects belong to the host. */
    public static final class Context {

        private final boolean headUnderwater;
        private final boolean canBreatheUnderwater;
        private final boolean confusion;
        private final boolean forbidAnimal;
        private final boolean forbidPlant;
        private final boolean forbidDrink;
        private final boolean creative;

        public Context(boolean headUnderwater, boolean canBreatheUnderwater, boolean confusion, boolean forbidAnimal,
            boolean forbidPlant, boolean forbidDrink, boolean creative) {
            this.headUnderwater = headUnderwater;
            this.canBreatheUnderwater = canBreatheUnderwater;
            this.confusion = confusion;
            this.forbidAnimal = forbidAnimal;
            this.forbidPlant = forbidPlant;
            this.forbidDrink = forbidDrink;
            this.creative = creative;
        }
    }

    /** SURV-009/010: body, held food, capacity, then curses. Queries never consume or update sugar resistance. */
    public static Reason query(FoodUseDefinition definition, HeldStack held, State state, Context context) {
        requireInputs(state, context);
        if (context.headUnderwater && !context.canBreatheUnderwater) return Reason.UNDERWATER;
        if (context.confusion) return Reason.CONFUSION;
        if (held == null || held.count == 0) return Reason.EMPTY_HAND;
        if (definition == null || !definition.itemId.equals(held.itemId)) return Reason.NOT_INGESTIBLE;
        if (held.count > definition.stackLimit) return Reason.INVALID_STACK;
        if (!definition.alwaysEdible && !capacityAllows(definition.food, state)) return Reason.CAPACITY;
        // B04-01-D01: deterministic rejection precedence for a food carrying multiple dietary tags.
        if (definition.animal && context.forbidAnimal) return Reason.ANIMAL_CURSE;
        if (definition.plant && context.forbidPlant) return Reason.PLANT_CURSE;
        if (definition.drink && context.forbidDrink) return Reason.DRINK_CURSE;
        return Reason.ALLOWED;
    }

    public static BeginResult begin(FoodUseDefinition definition, HeldStack held, State state, Context context) {
        Reason reason = query(definition, held, state, context);
        return new BeginResult(reason, reason == Reason.ALLOWED ? new Session(definition, held) : null);
    }

    private static boolean capacityAllows(FoodDefinition food, State state) {
        int satiation = food.getNominalSatiation();
        int nutrition = food.getNominalNutrition();
        if (satiation == 0 && nutrition == 0 && food.getSugarContentUnits() == 0) return true;
        if ((state.longTerm.getProtein() == 0 && food.hasProtein())
            || (state.longTerm.getPhytonutrients() == 0 && food.hasPhytonutrients())) return true;
        if (state.satiation < state.capacity) {
            if (satiation > 0) return true;
            if (state.nutrition >= state.capacity) return false;
        } else if (satiation > 0 && state.nutrition > 0) {
            return false;
        }
        return nutrition > 0 && state.nutrition < state.capacity;
    }

    public static final class BeginResult {

        private final Reason reason;
        private final Session session;

        private BeginResult(Reason reason, Session session) {
            this.reason = reason;
            this.session = session;
        }

        public Reason getReason() {
            return reason;
        }

        public Session getSession() {
            return session;
        }
    }

    /**
     * One server-thread use session. Calls represent authoritative ticks, never client-supplied elapsed time.
     * An interrupted/failed/completed session is terminal; repeated finish emits no second completion plan.
     */
    public static final class Session {

        private final FoodUseDefinition definition;
        private final HeldStack startedWith;
        private int ticksUsed;
        private boolean ended;

        private Session(FoodUseDefinition definition, HeldStack startedWith) {
            this.definition = definition;
            this.startedWith = startedWith;
        }

        public int getTicksUsed() {
            return ticksUsed;
        }

        public Reason advance(HeldStack current, State state, Context context) {
            Reason reason = revalidate(current, state, context);
            if (reason != Reason.ALLOWED) return reason;
            if (ticksUsed < ORDINARY_FOOD_USE_TICKS) ticksUsed++;
            return Reason.ALLOWED;
        }

        public Reason interrupt() {
            if (ended) return Reason.ENDED;
            ended = true;
            return Reason.INTERRUPTED;
        }

        /** Preflight only. The host still calls finish at the actual item callback and rechecks the live stack. */
        boolean canFinish(HeldStack current, State state, Context context) {
            return !ended && ticksUsed == ORDINARY_FOOD_USE_TICKS
                && startedWith.matches(current)
                && query(definition, current, state, context) == Reason.ALLOWED;
        }

        public FinishResult finish(HeldStack current, State state, Context context) {
            Reason reason = revalidate(current, state, context);
            if (reason != Reason.ALLOWED) return new FinishResult(reason, null);
            if (ticksUsed < ORDINARY_FOOD_USE_TICKS) return new FinishResult(Reason.NOT_READY, null);

            FoodDefinition food = definition.food;
            int satiationGain = food.getNominalSatiation();
            int sugar = food.getSugarContentUnits();
            ResistanceTier oldTier = state.longTerm.getResistanceTier();
            if (oldTier == ResistanceTier.MEDIUM || oldTier == ResistanceTier.HEAVY) {
                satiationGain -= sugar > 0 && sugar < 1000 ? 1 : sugar / 1000;
            }
            long nextSatiation = Math.min(state.capacity, (long) state.satiation + satiationGain);
            if (nextSatiation < Integer.MIN_VALUE) {
                throw new IllegalArgumentException("Resulting satiation exceeds the supported signed integer range");
            }
            int nextNutrition = (int) Math.min(state.capacity, (long) state.nutrition + food.getNominalNutrition());
            IntakeResult intake = LongTermNutritionRules.applyIntake(
                state.longTerm,
                new Intake(
                    food.getNominalNutrition(),
                    sugar,
                    food.hasProtein(),
                    food.hasEssentialFat(),
                    food.hasPhytonutrients(),
                    definition.seeds));
            Completion completion = new Completion(
                startedWith,
                definition.contentVersion,
                (int) nextSatiation,
                nextNutrition,
                satiationGain,
                intake,
                context.creative ? 0 : 1,
                context.creative ? null : definition.producedItemId);
            ended = true;
            return new FinishResult(Reason.ALLOWED, completion);
        }

        private Reason revalidate(HeldStack current, State state, Context context) {
            if (ended) return Reason.ENDED;
            requireInputs(state, context);
            if (!startedWith.matches(current)) {
                ended = true;
                return Reason.HELD_CHANGED;
            }
            Reason reason = query(definition, current, state, context);
            if (reason != Reason.ALLOWED) ended = true;
            return reason;
        }
    }

    public static final class FinishResult {

        private final Reason reason;
        private final Completion completion;

        private FinishResult(Reason reason, Completion completion) {
            this.reason = reason;
            this.completion = completion;
        }

        public Reason getReason() {
            return reason;
        }

        public Completion getCompletion() {
            return completion;
        }
    }

    /**
     * Absolute food values and long-term/effect requests to commit together with the guarded stack conversion.
     * A non-null returned item is one output request; inventory insertion/drop/full-slot policy is not assumed.
     * There is no vanilla food reward or direct healing request in this transaction.
     */
    public static final class Completion {

        private final HeldStack expectedHeld;
        private final String contentVersion;
        private final int satiation;
        private final int nutrition;
        private final int requestedSatiationGain;
        private final IntakeResult intake;
        private final int consumedCount;
        private final String returnedItemId;

        private Completion(HeldStack expectedHeld, String contentVersion, int satiation, int nutrition,
            int requestedSatiationGain, IntakeResult intake, int consumedCount, String returnedItemId) {
            this.expectedHeld = expectedHeld;
            this.contentVersion = contentVersion;
            this.satiation = satiation;
            this.nutrition = nutrition;
            this.requestedSatiationGain = requestedSatiationGain;
            this.intake = intake;
            this.consumedCount = consumedCount;
            this.returnedItemId = returnedItemId;
        }

        public HeldStack getExpectedHeld() {
            return expectedHeld;
        }

        public String getContentVersion() {
            return contentVersion;
        }

        public int getSatiation() {
            return satiation;
        }

        public int getNutrition() {
            return nutrition;
        }

        public int getRequestedSatiationGain() {
            return requestedSatiationGain;
        }

        public IntakeResult getIntake() {
            return intake;
        }

        public int getConsumedCount() {
            return consumedCount;
        }

        public String getReturnedItemId() {
            return returnedItemId;
        }
    }

    private static void requireInputs(State state, Context context) {
        if (state == null || context == null)
            throw new IllegalArgumentException("Current state and context are required");
    }

    private static String text(String value) {
        if (value == null || value.isEmpty() || !value.equals(value.trim())) {
            throw new IllegalArgumentException("Stable identity/fingerprint must be nonempty and trimmed");
        }
        return value;
    }
}
