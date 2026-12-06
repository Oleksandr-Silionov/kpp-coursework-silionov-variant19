package ua.edu.nupp.kpp.server;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkRequestLifecycleTest {

    @Test
    void allowsCreatedToVerified() {
        assertTrue(WorkRequestLifecycle.canTransition("CREATED", "VERIFIED"));
    }

    @Test
    void allowsVerifiedToPlanned() {
        assertTrue(WorkRequestLifecycle.canTransition("VERIFIED", "PLANNED"));
    }

    @Test
    void allowsPlannedToCompleted() {
        assertTrue(WorkRequestLifecycle.canTransition("PLANNED", "COMPLETED"));
    }

    @Test
    void rejectsSkippedState() {
        assertFalse(WorkRequestLifecycle.canTransition("CREATED", "PLANNED"));
    }

    @Test
    void rejectsBackwardTransition() {
        assertFalse(WorkRequestLifecycle.canTransition("COMPLETED", "PLANNED"));
    }

    @Test
    void rejectsNullState() {
        assertFalse(WorkRequestLifecycle.canTransition(null, "VERIFIED"));
    }
}