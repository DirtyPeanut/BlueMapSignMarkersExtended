package com.tpwalke2.bluemapsignmarkers.journey;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class WaypointVisibilityTest {
    @TempDir Path directory;

    @Test void aPlayerCanTurnOneBackOnWithoutAffectingAnotherPlayer() throws Exception {
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var hidden = new HashSet<String>();
        var original = Set.of("park", "farm");
        WaypointVisibility.initialize(directory, first, original, false, hidden::addAll);
        assertEquals(original, hidden);
        hidden.remove("park");
        WaypointVisibility.initialize(directory, first, original, false, ignored -> fail("reset opt-in"));
        WaypointVisibility.initialize(directory, first, Set.of("park","farm","station"), false, hidden::addAll);
        assertEquals(Set.of("farm","station"), hidden);
        var other = new HashSet<String>();
        WaypointVisibility.initialize(directory, second, original, false, other::addAll);
        assertEquals(original, other);
    }

    @Test void changingDefaultsDoesNotResetPreviouslyVisibleWaypoints() throws Exception {
        var id = UUID.randomUUID();
        var hidden = new HashSet<String>();
        WaypointVisibility.initialize(directory, id, Set.of("old"), true, hidden::addAll);
        WaypointVisibility.initialize(directory, id, Set.of("old","new"), false, hidden::addAll);
        assertEquals(Set.of("new"), hidden);
    }

    @Test void failedWriteDoesNotConsumeFirstView() throws Exception {
        var id = UUID.randomUUID();
        assertThrows(IllegalStateException.class, () -> WaypointVisibility.initialize(directory, id,
                Set.of("park"), false, ids -> { throw new IllegalStateException(); }));
        var hidden = new HashSet<String>();
        WaypointVisibility.initialize(directory, id, Set.of("park"), false, hidden::addAll);
        assertEquals(Set.of("park"), hidden);
    }
}
