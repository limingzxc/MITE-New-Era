package com.github.limingzxc.mitenewera.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SnapshotPublisherTest {

    @Test
    public void resendsCanRepeatButCannotRewindOrBypassTheTwentyTickInterval() {
        SnapshotPublisher stream = new SnapshotPublisher();
        assertFalse(stream.request(0, 0));
        assertEquals(0, stream.generation());
        assertEquals(1, stream.nextSequence());
        assertTrue(stream.request(7, 0));
        assertFalse(stream.request(8, 19));
        assertEquals(7, stream.generation());
        assertTrue(stream.request(8, 20));
        assertFalse(stream.request(7, 40));
        assertTrue(stream.request(8, 40));
        assertEquals(8, stream.generation());
        assertEquals(2, stream.nextSequence());
    }

    @Test
    public void aWorldClockRollbackDoesNotBlockTheNextGenerationOrAnotherPlayer() {
        SnapshotPublisher first = new SnapshotPublisher();
        SnapshotPublisher other = new SnapshotPublisher();
        assertTrue(first.request(6, 8000));
        assertTrue(first.request(7, 100));
        assertTrue(other.request(1, 100));
        assertEquals(7, first.generation());
        assertEquals(1, other.generation());
        assertFalse(first.request(6, 10));
    }
}
