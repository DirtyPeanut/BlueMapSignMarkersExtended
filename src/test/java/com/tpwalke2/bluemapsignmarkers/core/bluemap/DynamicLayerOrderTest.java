package com.tpwalke2.bluemapsignmarkers.core.bluemap;

import com.tpwalke2.bluemapsignmarkers.config.models.BMSMConfigV2;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroup;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.markers.POIMarker;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DynamicLayerOrderTest {
    private static MarkerSet layer(String name) {
        var set = new MarkerSet(name);
        set.getMarkers().put("point", POIMarker.builder().label(name).position(1.0, 2.0, 3.0).build());
        return set;
    }

    @Test
    void ranksArePerMapAndSurviveEdits() {
        var config = new BMSMConfigV2(new MarkerGroup[0], 5, true, true, true, List.of(), 50, true);
        var order = new DynamicLayerOrder();
        var park = layer("Park");
        var art = layer("Art");
        var roofPark = layer("Park");
        order.sync("world", park, config);
        order.sync("roof", roofPark, config);
        order.sync("world", art, config);
        order.sync("world", park, config);
        assertEquals(50, roofPark.getSorting());
        assertEquals(50, art.getSorting());
        assertEquals(51, park.getSorting());
        art.getMarkers().clear();
        order.sync("world", art, config);
        assertEquals(50, park.getSorting());
    }

    @Test
    void extremeBaseDoesNotWrapToNegativePriority() {
        var config = new BMSMConfigV2(new MarkerGroup[0], 5, true, true, true, List.of(), Integer.MAX_VALUE, true);
        var order = new DynamicLayerOrder();
        var zoo = layer("Zoo");
        order.sync("world", zoo, config);
        order.sync("world", layer("Art"), config);
        assertEquals(Integer.MAX_VALUE, zoo.getSorting());
    }
}
