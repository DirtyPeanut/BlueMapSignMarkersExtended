package com.tpwalke2.bluemapsignmarkers.core.bluemap;

import com.tpwalke2.bluemapsignmarkers.core.bluemap.actions.ActionFactory;
import com.tpwalke2.bluemapsignmarkers.core.markers.*;
import de.bluecolored.bluemap.api.markers.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PaperMarkerTest {
    private final ActionFactory factory = new ActionFactory(new MarkerSetIdentifierCollection());
    private final Map<String, Marker> markers = new HashMap<>();

    @Test
    void pointLifecycle() {
        var group = MarkerGroup.DEFAULT_POI_GROUP;
        MarkerMutations.addMarker(factory.createAddPOIAction(1, 2, 3, "world", "A", "<img>", group), markers);
        var pin = assertInstanceOf(POIMarker.class, markers.values().iterator().next());
        assertEquals("&lt;img&gt;", pin.getDetail());
        assertTrue(pin.getStyleClasses().contains("bmsm-pin"));
        MarkerMutations.updateMarker(factory.createUpdatePOIAction(1, 2, 3, "world", "B", "Community Farm\nPlease replant", group), markers);
        assertEquals("B", pin.getLabel());
        assertEquals("Community Farm<br>Please replant", pin.getDetail());
        MarkerMutations.removeMarker(factory.createRemovePOIAction(1, 2, 3, "world", group), markers);
        assertTrue(markers.isEmpty());
    }

    @Test
    void itemPinUsesCenteredIconAnchor() {
        var group = MarkerGroup.DEFAULT_POI_GROUP.withItem("carrot");
        MarkerMutations.addMarker(factory.createAddPOIAction(1, 2, 3, "world", "A", "A", group), markers);
        var pin = assertInstanceOf(POIMarker.class, markers.values().iterator().next());
        assertTrue(pin.getStyleClasses().contains("bmsm-anchor-" + pin.getAnchor().getY()));
    }

    @Test
    void buildGeometry() {
        var points = List.of(new LinePoint(1, 65, 1), new LinePoint(10, 66, 2), new LinePoint(0, 70, 5));
        Map<MarkerGroupType, Class<? extends Marker>> types = Map.of(
                MarkerGroupType.LINE, LineMarker.class, MarkerGroupType.SHAPE, ShapeMarker.class,
                MarkerGroupType.EXTRUDE, ExtrudeMarker.class);
        types.forEach((type, expected) -> {
            markers.clear();
            var group = new MarkerGroup("[a]", MarkerGroupMatchType.STARTS_WITH, type, "Group", null,
                    0, 0, false, 0, 500, 2, "#FF0000FF", "#FF000033", 0, true, true, List.of(), false);
            var action = factory.createSetMultiPointAction("world", group, "A", "B", points,
                    group.lineColor(), group.fillColor(), true);
            MarkerMutations.setMultiPointMarker(action, markers);
            assertEquals(1, markers.size());
            assertInstanceOf(expected, markers.values().iterator().next());
        });
    }
}
