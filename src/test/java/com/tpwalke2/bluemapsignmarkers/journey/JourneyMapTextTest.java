package com.tpwalke2.bluemapsignmarkers.journey;

import com.tpwalke2.bluemapsignmarkers.core.signs.SignEntryKey;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignManager;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JourneyMapTextTest {
    @Test void selectionMatchesOnlyConfiguredBlueMapNames() {
        var config = new org.bukkit.configuration.file.YamlConfiguration();
        String key = "journey-map.categories";
        assertTrue(JourneyMapTask.included(JourneyMapTask.categories(config),"Any"));
        config.set(key,java.util.List.of());
        assertFalse(JourneyMapTask.included(JourneyMapTask.categories(config),"Any"));
        config.set(key,java.util.List.of(" Farm ","Points of Interest"));
        var selected = JourneyMapTask.categories(config);
        assertTrue(JourneyMapTask.included(selected,"farm"));
        assertTrue(JourneyMapTask.included(selected,"Points of Interest"));
        assertFalse(JourneyMapTask.included(selected,"Farms"));
        assertFalse(JourneyMapTask.included(selected,"G-POI"));
        for (var bad : java.util.List.of("Farm",java.util.List.of(" "),java.util.List.of(4))) {
            config.set(key,bad);
            assertThrows(IllegalArgumentException.class,() -> JourneyMapTask.categories(config));
        }
    }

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

    @Test void shortensOnlyTheDefaultCategory() {
        var key = new SignEntryKey(1, 64, 3, "minecraft:overworld");
        var pin = new SignManager.Pin(key, "Points of Interest", "Points of Interest", "Museum", "");
        assertEquals("G-POI", JourneyMapTask.waypoint(pin, "x1_y64_z3", null).group());
    }

    @Test void keepsItemIdentifierSeparateFromTheSignName() {
        var key = new SignEntryKey(1, 64, 3, "minecraft:overworld");
        var pin = new SignManager.Pin(key, "parks", "Parks", "Farm", "Farm");
        var p = JourneyMapTask.waypoint(pin, "x1_y64_z3", "minecraft:textures/item/carrot.png");
        assertEquals("minecraft:textures/item/carrot.png", p.icon());
        assertEquals("Farm", p.name());
        assertEquals("G-Parks", p.group());
        assertEquals("parks", p.layer());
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
