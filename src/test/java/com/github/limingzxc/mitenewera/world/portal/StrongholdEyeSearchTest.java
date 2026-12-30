package com.github.limingzxc.mitenewera.world.portal;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class StrongholdEyeSearchTest {

    @Test
    public void nonzeroDimensionsRejectBeforeAnyRequest() {
        for (int dimension : new int[] { -1, 1, Integer.MIN_VALUE, Integer.MAX_VALUE }) {
            Attempt attempt = new Attempt(true, true);
            StrongholdEyeSearch.throwInAir(dimension, attempt);
            attempt.expect();
        }
    }

    @Test
    public void missingStrongholdStopsAfterOneSearch() {
        Attempt attempt = new Attempt(false, true);
        StrongholdEyeSearch.throwInAir(0, attempt);
        attempt.expect("find");
    }

    @Test
    public void failedSpawnDoesNotConsumeOrRetry() {
        Attempt attempt = new Attempt(true, false);
        StrongholdEyeSearch.throwInAir(0, attempt);
        attempt.expect("find", "spawn");
    }

    @Test
    public void successfulSpawnRequestsConsumptionOnceAndLast() {
        Attempt attempt = new Attempt(true, true);
        StrongholdEyeSearch.throwInAir(0, attempt);
        attempt.expect("find", "spawn", "consume");
    }

    @Test
    public void nextThrowCannotReusePreviousSpawnSuccess() {
        Attempt attempt = new Attempt(true, true);
        StrongholdEyeSearch.throwInAir(0, attempt);
        attempt.spawnSucceeds = false;
        StrongholdEyeSearch.throwInAir(0, attempt);
        attempt.expect("find", "spawn", "consume", "find", "spawn");
    }

    private static final class Attempt implements StrongholdEyeSearch.Interaction {

        private final List<String> calls = new ArrayList<>();
        private final boolean found;
        private boolean spawnSucceeds;

        private Attempt(boolean found, boolean spawnSucceeds) {
            this.found = found;
            this.spawnSucceeds = spawnSucceeds;
        }

        private void expect(String... expected) {
            assertEquals(Arrays.asList(expected), calls);
        }

        @Override
        public boolean findStronghold() {
            calls.add("find");
            return found;
        }

        @Override
        public boolean trySpawnEye() {
            calls.add("spawn");
            return spawnSucceeds;
        }

        @Override
        public void requestConsumption() {
            calls.add("consume");
        }
    }
}
