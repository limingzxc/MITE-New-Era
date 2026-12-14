package com.github.limingzxc.mitenewera.world.portal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.github.limingzxc.mitenewera.world.portal.EndPortalFrameEye.FrameCheck;

public class EndPortalFrameEyeTest {

    private static final FrameCheck COMPLETE = new FrameCheck(true, true, true, true);

    @Test
    public void clientCannotInsertConsumeCheckOrFill() {
        for (boolean creative : new boolean[] { false, true }) {
            Frame frame = new Frame(COMPLETE);
            frame.click(false, creative);
            frame.expect();
        }
    }

    @Test
    public void occupiedFrameRejectsBothModes() {
        Frame frame = new Frame(COMPLETE);
        frame.hasEye = true;
        frame.click(true, false);
        frame.click(true, true);
        frame.expect();
    }

    @Test
    public void survivalInsertsAndConsumesBeforeOneCheckAndFillRequest() {
        Frame frame = new Frame(COMPLETE);
        frame.click(true, false);
        frame.expect("insert", "consumeOne", "check", "fill3x3");
    }

    @Test
    public void creativeCanCompleteWithoutConsuming() {
        Frame frame = new Frame(COMPLETE);
        frame.click(true, true);
        frame.expect("insert", "check", "fill3x3");
    }

    @Test
    public void repeatedClickAddsNoCallsEvenAfterAnIncompleteCheck() {
        Frame frame = new Frame(new FrameCheck(true, true, true, false));
        frame.click(true, false);
        frame.click(true, false);
        frame.expect("insert", "consumeOne", "check");
    }

    @Test
    public void missingFrameOnThreeSides() {
        assertIncomplete(new FrameCheck(false, true, true, true));
    }

    @Test
    public void missingEyeOnThreeSides() {
        assertIncomplete(new FrameCheck(true, false, true, true));
    }

    @Test
    public void missingOppositeFrame() {
        assertIncomplete(new FrameCheck(true, true, false, true));
    }

    @Test
    public void missingOppositeEye() {
        assertIncomplete(new FrameCheck(true, true, true, false));
    }

    private static void assertIncomplete(FrameCheck check) {
        Frame survival = new Frame(check);
        survival.click(true, false);
        survival.expect("insert", "consumeOne", "check");
        Frame creative = new Frame(check);
        creative.click(true, true);
        creative.expect("insert", "check");
    }

    private static final class Frame implements EndPortalFrameEye.Interaction {

        private final List<String> calls = new ArrayList<>();
        private final FrameCheck check;
        private boolean hasEye;

        private Frame(FrameCheck check) {
            this.check = check;
        }

        private void click(boolean serverSide, boolean creative) {
            EndPortalFrameEye.rightClick(serverSide, creative, hasEye, this);
        }

        private void expect(String... expected) {
            assertEquals(Arrays.asList(expected), calls);
        }

        @Override
        public void insertEye() {
            hasEye = true;
            calls.add("insert");
        }

        @Override
        public void consumeOneEye() {
            calls.add("consumeOne");
        }

        @Override
        public FrameCheck checkFrame() {
            assertTrue("inspection must see the inserted eye", hasEye);
            calls.add("check");
            return check;
        }

        @Override
        public void requestPortal3x3() {
            calls.add("fill3x3");
        }
    }
}
