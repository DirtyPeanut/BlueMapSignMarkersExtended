package com.tpwalke2.bluemapsignmarkers.journey;

import com.tpwalke2.bluemapsignmarkers.core.signs.SignEntryKey;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignManager;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JourneyMapTextTest {
    @Test void matchesBlueMapEncodingWithoutChangingWaypointText() {
        String raw = "Tom's \"A & B\" <Ruins> &lt;";
        var marker = de.bluecolored.bluemap.api.markers.POIMarker.builder()
                .label(raw).position(1.0, 64.0, 3.0).build();
        assertTrue(JourneyMapTask.matchesLabel(marker, raw));
        assertFalse(JourneyMapTask.matchesLabel(marker, marker.getLabel()));
        assertEquals(raw, point(raw, raw).name());
    }

    private WaypointStore.Point point(String label, String detail) {
        var key = new SignEntryKey(1, 64, 3, "minecraft:overworld");
        return JourneyMapTask.waypoint(new SignManager.Pin(key, "parks", "Parks", label, detail), "x1_y64_z3", null);
    }

    @Test void keepsItemIdentifierSeparateFromTheSignName() {
        var key = new SignEntryKey(1, 64, 3, "minecraft:overworld");
        var pin = new SignManager.Pin(key, "parks", "Parks", "Farm", "Farm");
        var p = JourneyMapTask.waypoint(pin, "x1_y64_z3", "minecraft:textures/item/carrot.png");
        assertEquals("minecraft:textures/item/carrot.png", p.icon());
        assertEquals("Farm", p.name());
        assertNull(point("Farm", "Farm").icon());
    }

    @Test void joinsWrappedNameWithoutRepeatingTheTitle() {
        var p = point("Town", "Town\n  Zoological\r\n\nGardens");
        assertEquals("Town Zoological Gardens", p.name());
        assertEquals("", p.description());
        assertEquals("minecraft:overworld:x1_y64_z3", p.key());
    }

    @Test void preservesDistinctDetailsAndRemovesControlCharacters() {
        var p = point("Gate", "FRONT: Gate\nBACK: Old\tRoad");
        assertEquals("Gate", p.name());
        assertEquals("FRONT: Gate BACK: Old Road", p.description());
        assertEquals("Parks", point("", "").name());
        assertEquals("", point("Gate", "Gate").description());
    }
}
