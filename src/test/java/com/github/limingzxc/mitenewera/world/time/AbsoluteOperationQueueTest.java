package com.github.limingzxc.mitenewera.world.time;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.time.AbsoluteOperationQueue.Key;
import com.github.limingzxc.mitenewera.world.time.AbsoluteOperationQueue.Operation;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Connections;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Decision;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Dimension;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Gate;
import com.github.limingzxc.mitenewera.world.time.DimensionAgeRules.Mode;

public class AbsoluteOperationQueueTest {

    private final AbsoluteOperationQueue<String> queue = new AbsoluteOperationQueue<>(
        AbsoluteOperationQueueTest::sameKey);

    @Test
    public void wa04DedicatedEndWithoutLocalPlayersServicesEachFrozenStep() {
        Decision decision = DimensionAgeRules
            .evaluate(Mode.DEDICATED, Dimension.END, true, Connections.HAS_NON_GHOST, EnumSet.of(Dimension.OVERWORLD));
        assertFrozenService(decision);
    }

    @Test
    public void wa04SinglePlayerWithOnlyGhostsServicesEachFrozenStep() {
        Decision decision = DimensionAgeRules.evaluate(
            Mode.SINGLE_PLAYER,
            Dimension.OVERWORLD,
            true,
            Connections.GHOSTS_ONLY,
            EnumSet.noneOf(Dimension.class));
        assertFrozenService(decision);
    }

    private void assertFrozenService(Decision decision) {
        assertEquals(Gate.DENY, decision.getAgeAdvance());
        assertEquals(Gate.DENY, decision.getNormalRandomTicks());
        long age = 42;
        Operation<String> later = operation(43, false, "later");
        queue.schedule(later, false);
        for (int step = 0; step < 2; step++) {
            Operation<String> current = operation(42, false, "step " + step);
            assertTrue(queue.schedule(current, false));
            if (decision.getAgeAdvance() == Gate.ALLOW) age++;
            assertEquals(Arrays.asList(current), queue.takeCurrent(age));
            assertEquals(1, queue.size());
        }
        assertEquals(42, age);
        assertTrue(
            queue.takeCurrent(age)
                .isEmpty());
        assertEquals(Arrays.asList(later), queue.takeCurrent(43));
    }

    @Test
    public void wa05CurrentOnlyWithUnorderedPastAndFutureEntries() {
        Operation<String> future = operation(102, true, "later");
        Operation<String> now = operation(100, false, "current");
        queue.schedule(future, false);
        queue.schedule(operation(99, true, "expired"), false);
        queue.schedule(now, false);
        assertEquals(Arrays.asList(now), queue.takeCurrent(100));
        assertEquals(1, queue.size());
        assertTrue(
            queue.takeCurrent(100)
                .isEmpty());
        assertEquals(Arrays.asList(future), queue.takeCurrent(102));
        assertEquals(0, queue.size());
    }

    @Test
    public void skippedAgesNeverCatchUpEvenAtLongBoundaries() {
        Operation<String> last = operation(Long.MAX_VALUE, false, "last");
        queue.schedule(operation(0, true, "initial"), false);
        queue.schedule(operation(Long.MAX_VALUE - 1, false, "missed"), false);
        queue.schedule(last, false);
        assertEquals(Arrays.asList(last), queue.takeCurrent(Long.MAX_VALUE));
        assertEquals(0, queue.size());
    }

    @Test
    public void exitFlushSelectsFlaggedPresentAndFutureOnlyAndRetainsOtherEntries() {
        Operation<String> now = operation(10, true, "now");
        Operation<String> future = operation(11, true, "future");
        Operation<String> ordinary = operation(10, false, "ordinary");
        Operation<String> ordinaryLater = operation(12, false, "ordinary later");
        queue.schedule(operation(8, true, "expired flagged"), true);
        queue.schedule(operation(9, false, "expired ordinary"), true);
        queue.schedule(now, true);
        queue.schedule(ordinary, true);
        queue.schedule(ordinaryLater, true);
        queue.schedule(future, true);
        assertEquals(Arrays.asList(now, future), queue.flushOnExit(10));
        assertTrue(
            queue.flushOnExit(10)
                .isEmpty());
        assertEquals(4, queue.size());
        assertEquals(Arrays.asList(ordinary), queue.takeCurrent(10));
        assertEquals(1, queue.size());
        assertEquals(Arrays.asList(ordinaryLater), queue.takeCurrent(12));
    }

    @Test
    public void duplicatePolicySeesOnlyTypeCoordinatesAndTickAndRetainsOriginalPayload() {
        Operation<String> first = operation(50, false, "original");
        assertTrue(queue.schedule(first, false));
        assertFalse(queue.schedule(operation(50, true, "different payload"), false));
        assertTrue(
            queue.flushOnExit(50)
                .isEmpty());
        for (Key key : Arrays.asList(
            new Key("other", -4, 17, 2, 50),
            new Key("probe", -3, 17, 2, 50),
            new Key("probe", -4, 18, 2, 50),
            new Key("probe", -4, 17, 3, 50),
            new Key("probe", -4, 17, 2, 51))) {
            assertTrue(queue.schedule(new Operation<>(key, "variant", false), false));
        }
        List<Operation<String>> batch = queue.takeCurrent(50);
        assertEquals(5, batch.size());
        assertSame(first, batch.get(0));
        assertEquals("original", first.payload);
        assertEquals(1, queue.size());
    }

    @Test
    public void callerMayPermitEqualKeysOrBypassDuplicatePolicy() {
        Operation<String> first = operation(0, false, "first");
        Operation<String> second = operation(0, false, "second");
        AbsoluteOperationQueue<String> permissive = new AbsoluteOperationQueue<>((existing, candidate) -> false);
        assertTrue(permissive.schedule(first, false));
        assertTrue(permissive.schedule(second, false));
        assertEquals(Arrays.asList(first, second), permissive.takeCurrent(0));
        AbsoluteOperationQueue<String> bypass = new AbsoluteOperationQueue<>(
            (existing, candidate) -> {
                throw new AssertionError("Duplicate policy consulted despite allowDuplicates");
            });
        bypass.schedule(first, true);
        bypass.schedule(second, true);
        List<Operation<String>> batch = bypass.takeCurrent(0);
        assertThrows(UnsupportedOperationException.class, batch::clear);
        bypass.schedule(first, true);
        assertEquals(Arrays.asList(first, second), batch);
        assertEquals(Arrays.asList(first), bypass.takeCurrent(0));
    }

    @Test
    public void invalidArgumentsFailBeforeChangingPendingOperations() {
        Operation<String> original = operation(0, true, null);
        queue.schedule(original, false);
        assertThrows(IllegalArgumentException.class, () -> new AbsoluteOperationQueue<>(null));
        assertThrows(IllegalArgumentException.class, () -> new Key("", 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Operation<>(null, null, false));
        assertThrows(IllegalArgumentException.class, () -> queue.schedule(null, true));
        assertThrows(IllegalArgumentException.class, () -> queue.flushOnExit(-1));
        assertThrows(IllegalArgumentException.class, () -> queue.takeCurrent(-1));
        assertEquals(Arrays.asList(original), queue.takeCurrent(0));
    }

    // Fixture only. The design delegates the actual duplicate decision to each operation's policy.
    private static boolean sameKey(Key first, Key second) {
        return first.type.equals(second.type) && first.x == second.x
            && first.y == second.y
            && first.z == second.z
            && first.tick == second.tick;
    }

    private static Operation<String> operation(long tick, boolean flush, String payload) {
        return new Operation<>(new Key("probe", -4, 17, 2, tick), payload, flush);
    }
}
