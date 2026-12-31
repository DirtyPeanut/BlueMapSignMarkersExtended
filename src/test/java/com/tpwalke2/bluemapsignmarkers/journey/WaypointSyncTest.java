package com.tpwalke2.bluemapsignmarkers.journey;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class WaypointSyncTest implements WaypointStore {
    private final Map<String,Point> points = new LinkedHashMap<>();
    private final WaypointSync sync = new WaypointSync();
    private final Point pin = new Point("world:1", "Farm", "Replant", "minecraft:overworld", 1, 64, 3, null, "G-POI", "Points of Interest");
    private int broadcasts, created;
    private boolean offline;

    public List<Existing> owned() {
        return points.entrySet().stream().filter(e -> !e.getKey().equals("manual"))
                .map(e -> new Existing(e.getKey(), e.getValue())).toList();
    }
    public void create(Point p) { points.put("id" + ++created, p); }
    public void update(String id, Point p) { points.replace(id, p); }
    public void remove(String id) { points.remove(id); }
    public void broadcast() {
        if (offline) throw new IllegalStateException();
        broadcasts++;
    }

    @Test void restartEditAndDisableLeaveManualPointsAlone() throws Exception {
        points.put("manual", pin);
        assertTrue(sync.apply(this, List.of(pin)));
        assertFalse(new WaypointSync().apply(this, List.of(pin)));
        var renamed = new Point(pin.key(), "Wheat", "", pin.dimension(), 1, 64, 3, null, "G-POI", "Points of Interest");
        assertTrue(sync.apply(this, List.of(renamed)));
        assertEquals(renamed, points.get("id1"));
        assertEquals(1, created);
        assertTrue(sync.apply(this, List.of()));
        assertEquals(Map.of("manual", pin), points);
        assertEquals(3, broadcasts);
    }

    @Test void movingOutOfGlobalAndChangingLayersPreserveThePinId() throws Exception {
        points.put("old", new Point(pin.key(),pin.name(),pin.description(),pin.dimension(),1,64,3,null,null,null));
        for (String category : List.of("G-Farm","G-Portal")) {
            var desired = new Point(pin.key(),pin.name(),pin.description(),pin.dimension(),1,64,3,null,category,category.substring(2));
            assertTrue(sync.apply(this,List.of(desired)));
            assertEquals(Map.of("old", desired),points);
            assertFalse(new WaypointSync().apply(this,List.of(desired)));
        }
        assertEquals(0,created);
    }

    @Test void duplicateGuidForSameSignIsPrunedButOtherDimensionsStay() throws Exception {
        points.put("one", pin);
        points.put("two", pin);
        var nether = new Point("nether:1", "Farm", "", "minecraft:the_nether", 1, 64, 3, null, "G-POI", "Points of Interest");
        sync.apply(this, List.of(pin, nether));
        assertEquals(Map.of("one", pin, "id1", nether), points);
        assertEquals(1, broadcasts);
        assertThrows(IllegalArgumentException.class, () -> sync.apply(this, List.of(pin,pin)));
        assertEquals(2, points.size());
    }

    @Test void retryFirstVisibilityCheckEvenIfNothingNeedsWriting() throws Exception {
        points.put("existing",pin);
        assertThrows(IllegalStateException.class, () ->
                sync.apply(this,List.of(pin),() -> { throw new IllegalStateException(); }));
        int[] calls = {0};
        assertFalse(sync.apply(this,List.of(pin),() -> calls[0]++));
        assertFalse(sync.apply(this,List.of(pin),() -> fail("repeated initialization")));
        assertEquals(1,calls[0]);
        assertEquals(0,broadcasts);
    }

    @Test void retriesBroadcastWithoutRepeatingTheWrite() throws Exception {
        offline = true;
        assertThrows(IllegalStateException.class, () -> sync.apply(this, List.of(pin)));
        offline = false;
        assertTrue(sync.apply(this, List.of(pin)));
        assertEquals(1, broadcasts);
        assertEquals(1, created);
    }

    @Test void changingOnlyTheItemOrRemovingItKeepsTheOriginalGuid() throws Exception {
        assertTrue(sync.apply(this, List.of(pin)));
        for (var id : List.of("carrot", "diamond")) {
            var updated = new Point(pin.key(), pin.name(), pin.description(), pin.dimension(),
                    pin.x(), pin.y(), pin.z(), "minecraft:textures/item/" + id + ".png",pin.group(),pin.layer());
            assertTrue(sync.apply(this, List.of(updated)));
            assertEquals(Map.of("id1", updated), points);
            assertFalse(new WaypointSync().apply(this, List.of(updated)));
        }
        assertTrue(sync.apply(this, List.of(pin)));
        assertEquals(Map.of("id1", pin), points);
        assertEquals(1, created);
        assertEquals(4, broadcasts);
    }
}
