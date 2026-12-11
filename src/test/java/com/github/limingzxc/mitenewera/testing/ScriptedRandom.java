package com.github.limingzxc.mitenewera.testing;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;
import java.util.Random;

/** Supplies an exact sequence of bounded integer draws and fails on unexpected extra draws. */
final class ScriptedRandom extends Random {

    private final Queue<Integer> values;
    private int calls;

    ScriptedRandom(int... values) {
        super(0L);
        this.values = new ArrayDeque<>(
            Arrays.asList(
                Arrays.stream(values)
                    .boxed()
                    .toArray(Integer[]::new)));
    }

    @Override
    public int nextInt(int bound) {
        if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
        Integer value = values.poll();
        if (value == null) throw new AssertionError("Unexpected random draw " + (calls + 1));
        calls++;
        if (value < 0 || value >= bound) {
            throw new AssertionError("Scripted value " + value + " is outside [0," + bound + ")");
        }
        return value;
    }

    int getCalls() {
        return calls;
    }

    int getRemaining() {
        return values.size();
    }
}
