package com.github.limingzxc.mitenewera.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class ServerTaskQueueTest {

    @Test
    public void fullQueueRejectsWithoutExecutingOnCallerThread() {
        ServerTaskQueue queue = new ServerTaskQueue(1);
        List<Integer> calls = new ArrayList<Integer>();
        assertTrue(queue.offer(() -> calls.add(1)));
        assertFalse(queue.offer(() -> calls.add(2)));
        assertTrue(calls.isEmpty());
        assertEquals(1, queue.drain(1, failure -> { throw failure; }));
        assertEquals(Arrays.asList(1), calls);
    }

    @Test
    public void oneTickHasAFiniteBudgetEvenWhenTasksAddWork() {
        ServerTaskQueue queue = new ServerTaskQueue(4);
        List<Integer> calls = new ArrayList<Integer>();
        queue.offer(() -> {
            calls.add(1);
            queue.offer(() -> calls.add(3));
        });
        queue.offer(() -> calls.add(2));
        assertEquals(2, queue.drain(2, failure -> { throw failure; }));
        assertEquals(Arrays.asList(1, 2), calls);
        assertEquals(1, queue.drain(2, failure -> { throw failure; }));
        assertEquals(Arrays.asList(1, 2, 3), calls);
    }

    @Test
    public void taskFailureIsReportedAndDoesNotStrandTheNextRequest() {
        ServerTaskQueue queue = new ServerTaskQueue(2);
        List<RuntimeException> failures = new ArrayList<RuntimeException>();
        List<Integer> calls = new ArrayList<Integer>();
        RuntimeException expected = new IllegalArgumentException("bad request");
        queue.offer(() -> { throw expected; });
        queue.offer(() -> calls.add(2));
        assertEquals(2, queue.drain(2, failures::add));
        assertEquals(Arrays.asList(expected), failures);
        assertEquals(Arrays.asList(2), calls);
    }

    @Test
    public void serverRestartDiscardsOldWorldWork() {
        ServerTaskQueue queue = new ServerTaskQueue(1);
        queue.offer(() -> { throw new AssertionError("old-world work ran"); });
        queue.clear();
        assertEquals(0, queue.drain(1, failure -> { throw failure; }));
        assertTrue(queue.offer(() -> {}));
    }
}
